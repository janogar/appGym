package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import com.entrenamiento.app_entrenamiento.dto.HistorialEjercicioPlanResponse;
import com.entrenamiento.app_entrenamiento.dto.ProgresoPlanResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoEjercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSerie;
import com.entrenamiento.app_entrenamiento.model.ResultadoCircuito;
import com.entrenamiento.app_entrenamiento.model.ResultadoSeriePlan;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoCarga;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.ComentarioDiaRepository;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.EstadoDiaRepository;
import com.entrenamiento.app_entrenamiento.repository.SensacionDiaRepository;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoCircuitoRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSeriePlanRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

// Progreso sobre el plan asignado (T31): acceso de lectura, "hoy" del Clock y
// 404, sin base. Los cálculos los cubre ProgresoPlanMapperTest.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ProgresoPlanServiceTest {

    private static final int JUGADOR_ID = 20;
    private static final int JUGADOR_INEXISTENTE_ID = 99;
    private static final int PLAN_ID = 50;
    private static final int PLAN_AJENO_ID = 60;

    // 02:00 UTC del 2 de diciembre = 23:00 del 1 en Buenos Aires.
    private static final Clock RELOJ = Clock.fixed(
            Instant.parse("2026-12-02T02:00:00Z"), ZoneId.of("America/Argentina/Buenos_Aires"));
    private static final LocalDate HOY = LocalDate.of(2026, 12, 1);

    @Mock
    private PlanAsignadoRepository planes;

    @Mock
    private RegistroRMRepository registrosRM;

    @Mock
    private ResultadoSeriePlanRepository resultados;

    @Mock
    private ResultadoCircuitoRepository resultadosCircuito;

    @Mock
    private EjercicioRepository ejercicios;

    @Mock
    private AccesoJugadorService acceso;

    private ProgresoPlanService service;

    private final UsuarioAutenticado jugador = new UsuarioAutenticado(JUGADOR_ID, Rol.JUGADOR);
    private final UsuarioAutenticado otroEntrenador = new UsuarioAutenticado(2, Rol.ENTRENADOR);
    private final UsuarioAutenticado otroJugador = new UsuarioAutenticado(21, Rol.JUGADOR);

    private Ejercicio sentadilla;
    private PlanAsignadoSerie deHoy;

    @BeforeEach
    void preparar() {
        service = new ProgresoPlanService(
                new PlanAsignadoService(planes, registrosRM, resultados, resultadosCircuito,
                        mock(ComentarioDiaRepository.class), mock(EstadoDiaRepository.class), mock(SensacionDiaRepository.class), acceso, RELOJ),
                acceso, resultados, resultadosCircuito, ejercicios, RELOJ);
        sentadilla = new Ejercicio(10, "Sentadilla", "P");
        PlanAsignado plan = plan(PLAN_ID, JUGADOR_ID);
        PlanAsignado ajeno = plan(PLAN_AJENO_ID, 21);
        deHoy = plan.getSemanas().get(0).getDias().get(0).getEjercicios().get(0).getSeries().get(0);
        ReflectionTestUtils.setField(deHoy, "id", 7);

        when(planes.findById(anyInt())).thenReturn(Optional.empty());
        when(planes.findById(PLAN_ID)).thenReturn(Optional.of(plan));
        when(planes.findById(PLAN_AJENO_ID)).thenReturn(Optional.of(ajeno));
        when(ejercicios.findById(anyInt())).thenReturn(Optional.empty());
        when(ejercicios.findById(10)).thenReturn(Optional.of(sentadilla));
        for (UsuarioAutenticado sinPermiso : List.of(otroEntrenador, otroJugador)) {
            doThrow(new AccesoDenegadoException("No tenés acceso a este jugador"))
                    .when(acceso).verificarLectura(sinPermiso, JUGADOR_ID);
        }
        doThrow(new RecursoNoEncontradoException("Jugador no encontrado"))
                .when(acceso).verificarLectura(jugador, JUGADOR_INEXISTENTE_ID);
    }

    // Un día hoy y otro mañana, con una serie de 5 repeticiones cada uno.
    private PlanAsignado plan(int id, int jugadorId) {
        Usuario delJugador = new Usuario("J", "j" + jugadorId + "@test", "hash", Rol.JUGADOR, true);
        ReflectionTestUtils.setField(delJugador, "id", jugadorId);
        PlanAsignado nuevo = new PlanAsignado();
        ReflectionTestUtils.setField(nuevo, "id", id);
        ReflectionTestUtils.setField(nuevo, "jugador", delJugador);
        var semana = nuevo.agregarSemana(1);
        for (LocalDate fecha : List.of(HOY, HOY.plusDays(1))) {
            semana.agregarDia(fecha.getDayOfWeek().getValue(), null, fecha)
                    .agregarEjercicio(sentadilla, 1, null)
                    .agregarSerie(1, TipoCarga.KILOS_FIJOS, 5, null, null, null, 50.0, null);
        }
        return nuevo;
    }

    @Test
    void elProgresoDelPlanUsaSusResultadosYElHoyDelClock() {
        ResultadoSeriePlan resultado = new ResultadoSeriePlan(deHoy, null, sentadilla, HOY, RELOJ.instant());
        resultado.cargar(50, 5, null, null, null);
        when(resultados.findByPlanId(PLAN_ID)).thenReturn(List.of(resultado));

        ProgresoPlanResponse progreso = service.delPlan(jugador, JUGADOR_ID, PLAN_ID);

        verify(acceso).verificarLectura(jugador, JUGADOR_ID);
        // A las 23:00 de Buenos Aires el día de mañana todavía no cuenta.
        assertThat(progreso.seriesPlanificadas()).isEqualTo(1);
        assertThat(progreso.seriesHechas()).isEqualTo(1);
        assertThat(progreso.semanas()).extracting(ProgresoPlanResponse.Semana::volumen).containsExactly(250.0);
    }

    @Test
    void elProgresoDelPlanIncluyeCircuitosSinSumarVolumen() {
        PlanAsignadoEjercicio ejercicioHoy = deHoy.getEjercicioDia();
        ejercicioHoy.configurarCircuito(true, 3);
        ReflectionTestUtils.setField(ejercicioHoy, "id", 88);
        ResultadoCircuito rc = new ResultadoCircuito(ejercicioHoy, null, HOY, RELOJ.instant());
        rc.cargar(3, 500, List.of(160, 170, 170));
        when(resultadosCircuito.findByPlanId(PLAN_ID)).thenReturn(List.of(rc));

        ProgresoPlanResponse progreso = service.delPlan(jugador, JUGADOR_ID, PLAN_ID);

        assertThat(progreso.seriesPlanificadas()).isEqualTo(1);
        assertThat(progreso.seriesHechas()).isEqualTo(1);
        assertThat(progreso.porcentaje()).isEqualTo(100.0);
        assertThat(progreso.semanas()).extracting(ProgresoPlanResponse.Semana::volumen).containsExactly(0.0);
    }

    @Test
    void elHistorialPideLosResultadosDelJugadorEnElEjercicio() {
        HistorialEjercicioPlanResponse historial = service.historialDeEjercicio(jugador, JUGADOR_ID, 10);

        verify(acceso).verificarLectura(jugador, JUGADOR_ID);
        verify(resultados).findByJugadorIdAndEjercicioIdOrderByFechaDescIdDesc(JUGADOR_ID, 10);
        assertThat(historial.ejercicioNombre()).isEqualTo("Sentadilla");
    }

    @Test
    void otroEntrenadorYOtroJugadorReciben403SinLeer() {
        for (UsuarioAutenticado sinPermiso : List.of(otroEntrenador, otroJugador)) {
            assertThatThrownBy(() -> service.delPlan(sinPermiso, JUGADOR_ID, PLAN_ID))
                    .isInstanceOf(AccesoDenegadoException.class);
            assertThatThrownBy(() -> service.historialDeEjercicio(sinPermiso, JUGADOR_ID, 10))
                    .isInstanceOf(AccesoDenegadoException.class);
        }
        verify(planes, never()).findById(anyInt());
        verify(resultados, never()).findByPlanId(anyInt());
        verify(resultados, never()).findByJugadorIdAndEjercicioIdOrderByFechaDescIdDesc(anyInt(), anyInt());
    }

    @Test
    void unPlanInexistenteODeOtroJugadorUnEjercicioOUnJugadorInexistenteDan404() {
        assertThatThrownBy(() -> service.delPlan(jugador, JUGADOR_ID, 999))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.delPlan(jugador, JUGADOR_ID, PLAN_AJENO_ID))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.historialDeEjercicio(jugador, JUGADOR_ID, 999))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.delPlan(jugador, JUGADOR_INEXISTENTE_ID, PLAN_ID))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.historialDeEjercicio(jugador, JUGADOR_INEXISTENTE_ID, 10))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }
}
