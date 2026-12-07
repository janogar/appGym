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

import com.entrenamiento.app_entrenamiento.dto.PlanAsignadoResponse;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSemana;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.ComentarioDiaRepository;
import com.entrenamiento.app_entrenamiento.repository.EstadoDiaRepository;
import com.entrenamiento.app_entrenamiento.repository.SensacionDiaRepository;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoCircuitoRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSeriePlanRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MovimientoDiaServiceTest {

    private static final int ENTRENADOR_ID = 1;
    private static final int JUGADOR_ID = 20;
    private static final int JUGADOR_INEXISTENTE_ID = 99;
    private static final int PLAN_ID = 50;
    private static final int PLAN_INACTIVO_ID = 55;
    private static final int PLAN_AJENO_ID = 60;

    // 12:00 UTC = 09:00 en Buenos Aires: hoy es el 1 de diciembre.
    private static final Clock RELOJ = Clock.fixed(
            Instant.parse("2026-12-01T12:00:00Z"), ZoneId.of("America/Argentina/Buenos_Aires"));
    private static final LocalDate HOY = LocalDate.of(2026, 12, 1);
    private static final LocalDate INICIO = HOY.minusDays(1);

    // Días del plan: el de ayer (semana 1, día 1), el de hoy (semana 1, día 2)
    // y uno futuro (semana 2, día 1). Los de otros planes suman 100 o 200.
    private static final int DIA_PASADO = 201;
    private static final int DIA_HOY = 202;
    private static final int DIA_FUTURO = 203;

    @Mock
    private PlanAsignadoRepository planes;

    @Mock
    private RegistroRMRepository registrosRM;

    @Mock
    private ResultadoSeriePlanRepository resultados;

    @Mock
    private AccesoJugadorService acceso;

    private MovimientoDiaService service;

    private final UsuarioAutenticado entrenador = new UsuarioAutenticado(ENTRENADOR_ID, Rol.ENTRENADOR);
    private final UsuarioAutenticado otroEntrenador = new UsuarioAutenticado(2, Rol.ENTRENADOR);
    private final UsuarioAutenticado admin = new UsuarioAutenticado(3, Rol.ADMIN);
    private final UsuarioAutenticado jugador = new UsuarioAutenticado(JUGADOR_ID, Rol.JUGADOR);
    private final UsuarioAutenticado otroJugador = new UsuarioAutenticado(21, Rol.JUGADOR);

    private PlanAsignado plan;

    @BeforeEach
    void preparar() {
        service = new MovimientoDiaService(
                new PlanAsignadoService(planes, registrosRM, resultados, mock(ResultadoCircuitoRepository.class),
                        mock(ComentarioDiaRepository.class), mock(EstadoDiaRepository.class), mock(SensacionDiaRepository.class), acceso, RELOJ),
                acceso, resultados, RELOJ);
        plan = plan(PLAN_ID, JUGADOR_ID, true, 0);
        PlanAsignado inactivo = plan(PLAN_INACTIVO_ID, JUGADOR_ID, false, 100);
        PlanAsignado ajeno = plan(PLAN_AJENO_ID, 21, true, 200);

        when(planes.findById(anyInt())).thenReturn(Optional.empty());
        when(planes.findById(PLAN_ID)).thenReturn(Optional.of(plan));
        when(planes.findById(PLAN_INACTIVO_ID)).thenReturn(Optional.of(inactivo));
        when(planes.findById(PLAN_AJENO_ID)).thenReturn(Optional.of(ajeno));
        when(registrosRM.findByJugadorId(anyInt())).thenReturn(List.of());
        for (UsuarioAutenticado sinPermiso : List.of(otroEntrenador, admin)) {
            doThrow(new AccesoDenegadoException("No tenés acceso a este jugador"))
                    .when(acceso).verificarEscrituraPlan(sinPermiso, JUGADOR_ID);
        }
        doThrow(new AccesoDenegadoException("No tenés acceso a este jugador"))
                .when(acceso).verificarEscrituraPropia(otroJugador, JUGADOR_ID);
        doThrow(new RecursoNoEncontradoException("Jugador no encontrado"))
                .when(acceso).verificarEscrituraPlan(entrenador, JUGADOR_INEXISTENTE_ID);
    }

    private PlanAsignado plan(int id, int jugadorId, boolean activo, int desplazamiento) {
        Usuario delJugador = new Usuario("J", "j" + jugadorId + "@test", "hash", Rol.JUGADOR, true);
        ReflectionTestUtils.setField(delJugador, "id", jugadorId);
        PlanAsignado nuevo = new PlanAsignado();
        ReflectionTestUtils.setField(nuevo, "id", id);
        ReflectionTestUtils.setField(nuevo, "jugador", delJugador);
        ReflectionTestUtils.setField(nuevo, "nombre", "Pretemporada");
        ReflectionTestUtils.setField(nuevo, "fechaInicio", INICIO);
        ReflectionTestUtils.setField(nuevo, "activo", activo);
        PlanAsignadoSemana semana1 = nuevo.agregarSemana(1);
        PlanAsignadoSemana semana2 = nuevo.agregarSemana(2);
        conId(semana1.agregarDia(1, null, INICIO), DIA_PASADO + desplazamiento);
        conId(semana1.agregarDia(2, null, HOY), DIA_HOY + desplazamiento);
        conId(semana2.agregarDia(1, null, INICIO.plusDays(7)), DIA_FUTURO + desplazamiento);
        return nuevo;
    }

    private static <T> T conId(T entidad, int id) {
        ReflectionTestUtils.setField(entidad, "id", id);
        return entidad;
    }

    private PlanAsignadoDia dia(int id) {
        return plan.getSemanas().stream().flatMap(s -> s.getDias().stream())
                .filter(d -> d.getId() == id).findFirst().orElseThrow();
    }

    private static PlanAsignadoResponse.Dia enRespuesta(PlanAsignadoResponse respuesta, int id) {
        return respuesta.semanas().stream().flatMap(s -> s.dias().stream())
                .filter(d -> d.id() == id).findFirst().orElseThrow();
    }

    // Jugador

    @Test
    void elJugadorMueveUnDiaFuturoAHoy() {
        PlanAsignadoResponse respuesta = service.mover(jugador, JUGADOR_ID, PLAN_ID, DIA_FUTURO, HOY);

        verify(acceso).verificarEscrituraPropia(jugador, JUGADOR_ID);
        assertThat(dia(DIA_FUTURO).getFechaActual()).isEqualTo(HOY);
        assertThat(dia(DIA_FUTURO).getFechaOriginal()).isEqualTo(INICIO.plusDays(7));
        assertThat(dia(DIA_FUTURO).getNumero()).isEqualTo(1);
        assertThat(dia(DIA_FUTURO).isMovidoPorEntrenador()).isFalse();
        assertThat(enRespuesta(respuesta, DIA_FUTURO).fechaActual()).isEqualTo(HOY);
        assertThat(enRespuesta(respuesta, DIA_FUTURO).fechaOriginal()).isEqualTo(INICIO.plusDays(7));
    }

    @Test
    void elJugadorMueveElDiaDeHoyAUnaFechaFuturaFueraDeSuSemana() {
        service.mover(jugador, JUGADOR_ID, PLAN_ID, DIA_HOY, HOY.plusDays(20));

        assertThat(dia(DIA_HOY).getFechaActual()).isEqualTo(HOY.plusDays(20));
        assertThat(dia(DIA_HOY).getFechaOriginal()).isEqualTo(HOY);
    }

    @Test
    void elJugadorPuedeDejarDosDiasEnLaMismaFechaYVolverALaOriginal() {
        service.mover(jugador, JUGADOR_ID, PLAN_ID, DIA_FUTURO, HOY);
        assertThat(dia(DIA_FUTURO).getFechaActual()).isEqualTo(dia(DIA_HOY).getFechaActual());

        service.mover(jugador, JUGADOR_ID, PLAN_ID, DIA_FUTURO, INICIO.plusDays(7));
        assertThat(dia(DIA_FUTURO).getFechaActual()).isEqualTo(dia(DIA_FUTURO).getFechaOriginal());
    }

    @Test
    void elJugadorNoMueveAUnaFechaPasada() {
        assertThatThrownBy(() -> service.mover(jugador, JUGADOR_ID, PLAN_ID, DIA_FUTURO, HOY.minusDays(1)))
                .isInstanceOf(DatosInvalidosException.class);
        assertThat(dia(DIA_FUTURO).getFechaActual()).isEqualTo(INICIO.plusDays(7));
    }

    @Test
    void elJugadorNoMueveUnDiaPasado() {
        assertThatThrownBy(() -> service.mover(jugador, JUGADOR_ID, PLAN_ID, DIA_PASADO, HOY.plusDays(1)))
                .isInstanceOf(DatosInvalidosException.class);
        assertThat(dia(DIA_PASADO).getFechaActual()).isEqualTo(INICIO);
    }

    @Test
    void elJugadorNoMueveUnDiaConResultadosYElEntrenadorSi() {
        when(resultados.existsByDiaId(DIA_HOY)).thenReturn(true);

        assertThatThrownBy(() -> service.mover(jugador, JUGADOR_ID, PLAN_ID, DIA_HOY, HOY.plusDays(1)))
                .isInstanceOf(DatosInvalidosException.class)
                .hasMessageContaining("resultados");
        assertThat(dia(DIA_HOY).getFechaActual()).isEqualTo(HOY);

        service.mover(entrenador, JUGADOR_ID, PLAN_ID, DIA_HOY, HOY.plusDays(1));
        assertThat(dia(DIA_HOY).getFechaActual()).isEqualTo(HOY.plusDays(1));
    }

    // Entrenador y la regla de la decisión 24

    @Test
    void elEntrenadorMueveACualquierFechaYFijaElDia() {
        PlanAsignadoResponse respuesta = service.mover(entrenador, JUGADOR_ID, PLAN_ID, DIA_PASADO, HOY.minusDays(5));

        verify(acceso).verificarEscrituraPlan(entrenador, JUGADOR_ID);
        assertThat(dia(DIA_PASADO).getFechaActual()).isEqualTo(HOY.minusDays(5));
        assertThat(dia(DIA_PASADO).getFechaOriginal()).isEqualTo(INICIO);
        assertThat(dia(DIA_PASADO).isMovidoPorEntrenador()).isTrue();
        assertThat(enRespuesta(respuesta, DIA_PASADO).fechaActual()).isEqualTo(HOY.minusDays(5));
    }

    @Test
    void elJugadorNoMueveUnDiaQueMovioElEntrenador() {
        service.mover(entrenador, JUGADOR_ID, PLAN_ID, DIA_FUTURO, HOY.plusDays(10));

        assertThatThrownBy(() -> service.mover(jugador, JUGADOR_ID, PLAN_ID, DIA_FUTURO, HOY.plusDays(3)))
                .isInstanceOf(ConflictoException.class);
        assertThat(dia(DIA_FUTURO).getFechaActual()).isEqualTo(HOY.plusDays(10));
    }

    @Test
    void elEntrenadorPisaLaFechaQueEligioElJugador() {
        service.mover(jugador, JUGADOR_ID, PLAN_ID, DIA_FUTURO, HOY.plusDays(3));
        service.mover(entrenador, JUGADOR_ID, PLAN_ID, DIA_FUTURO, HOY.plusDays(10));

        assertThat(dia(DIA_FUTURO).getFechaActual()).isEqualTo(HOY.plusDays(10));
        assertThat(dia(DIA_FUTURO).isMovidoPorEntrenador()).isTrue();
    }

    // Acceso, estado y 404

    @Test
    void sinAccesoDa403SinCambios() {
        assertThatThrownBy(() -> service.mover(admin, JUGADOR_ID, PLAN_ID, DIA_FUTURO, HOY))
                .isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> service.mover(otroEntrenador, JUGADOR_ID, PLAN_ID, DIA_FUTURO, HOY))
                .isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> service.mover(otroJugador, JUGADOR_ID, PLAN_ID, DIA_FUTURO, HOY))
                .isInstanceOf(AccesoDenegadoException.class);

        verify(planes, never()).findById(anyInt());
        assertThat(dia(DIA_FUTURO).getFechaActual()).isEqualTo(INICIO.plusDays(7));
    }

    @Test
    void elAdminPasaPorLaVerificacionDelEntrenador() {
        assertThatThrownBy(() -> service.mover(admin, JUGADOR_ID, PLAN_ID, DIA_FUTURO, HOY))
                .isInstanceOf(AccesoDenegadoException.class);

        verify(acceso).verificarEscrituraPlan(admin, JUGADOR_ID);
        verify(acceso, never()).verificarEscrituraPropia(admin, JUGADOR_ID);
    }

    @Test
    void unPlanInactivoDa409() {
        assertThatThrownBy(() -> service.mover(entrenador, JUGADOR_ID, PLAN_INACTIVO_ID, DIA_FUTURO + 100, HOY))
                .isInstanceOf(ConflictoException.class);
        assertThatThrownBy(() -> service.mover(jugador, JUGADOR_ID, PLAN_INACTIVO_ID, DIA_FUTURO + 100, HOY))
                .isInstanceOf(ConflictoException.class);
    }

    @Test
    void unDiaDeOtroPlanOInexistenteDa404() {
        assertThatThrownBy(() -> service.mover(entrenador, JUGADOR_ID, PLAN_ID, DIA_FUTURO + 100, HOY))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.mover(jugador, JUGADOR_ID, PLAN_ID, 999, HOY))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void unPlanInexistenteODeOtroJugadorDa404() {
        assertThatThrownBy(() -> service.mover(entrenador, JUGADOR_ID, 999, DIA_FUTURO, HOY))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.mover(entrenador, JUGADOR_ID, PLAN_AJENO_ID, DIA_FUTURO + 200, HOY))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void unJugadorInexistenteDa404() {
        assertThatThrownBy(() -> service.mover(entrenador, JUGADOR_INEXISTENTE_ID, PLAN_ID, DIA_FUTURO, HOY))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }
}
