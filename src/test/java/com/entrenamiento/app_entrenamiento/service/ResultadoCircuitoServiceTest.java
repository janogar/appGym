package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import com.entrenamiento.app_entrenamiento.dto.ResultadoCircuitoRequest;
import com.entrenamiento.app_entrenamiento.dto.ResultadoCircuitoResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoEjercicio;
import com.entrenamiento.app_entrenamiento.model.ResultadoCircuito;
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

// Resultados de circuitos (T129, decisión 154): permisos, fechas del Clock,
// validación de cabeza de circuito y tiempos por vuelta, 409 y plazo de 7 días.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ResultadoCircuitoServiceTest {

    private static final int JUGADOR_ID = 20;
    private static final int JUGADOR_INEXISTENTE_ID = 99;
    private static final int PLAN_ID = 50;
    private static final int PLAN_INACTIVO_ID = 51;
    private static final int PLAN_AJENO_ID = 60;

    // 23:00 del 15/12 en Buenos Aires = 02:00 UTC del 16/12.
    private static final ZoneId ZONA = ZoneId.of("America/Argentina/Buenos_Aires");
    private static final Instant AHORA = Instant.parse("2026-12-16T02:00:00Z");
    private static final Clock RELOJ = Clock.fixed(AHORA, ZONA);
    private static final LocalDate HOY = LocalDate.of(2026, 12, 15);

    @Mock private PlanAsignadoRepository planes;
    @Mock private ResultadoCircuitoRepository resultados;
    @Mock private AccesoJugadorService acceso;
    @Mock private AvisoService avisos;

    private ResultadoCircuitoService service;

    private final UsuarioAutenticado jugador = new UsuarioAutenticado(JUGADOR_ID, Rol.JUGADOR);
    private final UsuarioAutenticado entrenador = new UsuarioAutenticado(1, Rol.ENTRENADOR);
    private final UsuarioAutenticado admin = new UsuarioAutenticado(3, Rol.ADMIN);
    private final UsuarioAutenticado otroJugador = new UsuarioAutenticado(21, Rol.JUGADOR);

    private PlanAsignado plan;
    private PlanAsignadoEjercicio circuitoPasado;
    private PlanAsignadoEjercicio circuitoSegundo;
    private PlanAsignadoEjercicio circuitoHoy;
    private PlanAsignadoEjercicio sueltoHoy;
    private PlanAsignadoEjercicio circuitoFuturo;
    private PlanAsignadoEjercicio circuitoInactivo;
    private PlanAsignadoEjercicio circuitoAjeno;

    @BeforeEach
    void preparar() {
        service = new ResultadoCircuitoService(
                new PlanAsignadoService(planes, mock(RegistroRMRepository.class),
                        mock(ResultadoSeriePlanRepository.class), resultados,
                        mock(ComentarioDiaRepository.class), mock(EstadoDiaRepository.class), mock(SensacionDiaRepository.class), acceso, RELOJ),
                acceso, resultados, avisos, RELOJ);

        plan = plan(PLAN_ID, JUGADOR_ID, true, 0);
        PlanAsignado inactivo = plan(PLAN_INACTIVO_ID, JUGADOR_ID, false, 100);
        PlanAsignado ajeno = plan(PLAN_AJENO_ID, 21, true, 200);

        List<PlanAsignadoEjercicio> pasado = plan.getSemanas().get(0).getDias().get(0).getEjercicios();
        circuitoPasado = pasado.get(0);
        circuitoSegundo = pasado.get(1);
        List<PlanAsignadoEjercicio> hoy = plan.getSemanas().get(0).getDias().get(1).getEjercicios();
        circuitoHoy = hoy.get(0);
        sueltoHoy = hoy.get(2);
        circuitoFuturo = plan.getSemanas().get(0).getDias().get(2).getEjercicios().get(0);
        circuitoInactivo = inactivo.getSemanas().get(0).getDias().get(0).getEjercicios().get(0);
        circuitoAjeno = ajeno.getSemanas().get(0).getDias().get(0).getEjercicios().get(0);

        when(planes.findById(anyInt())).thenReturn(Optional.empty());
        when(planes.findById(PLAN_ID)).thenReturn(Optional.of(plan));
        when(planes.findById(PLAN_INACTIVO_ID)).thenReturn(Optional.of(inactivo));
        when(planes.findById(PLAN_AJENO_ID)).thenReturn(Optional.of(ajeno));
        when(resultados.saveAndFlush(any())).thenAnswer(invocacion -> invocacion.getArgument(0));
        for (UsuarioAutenticado sinPermiso : List.of(entrenador, admin, otroJugador)) {
            doThrow(new AccesoDenegadoException("No tenés acceso a este jugador"))
                    .when(acceso).verificarEscrituraPropia(sinPermiso, JUGADOR_ID);
        }
        doThrow(new RecursoNoEncontradoException("Jugador no encontrado"))
                .when(acceso).verificarEscrituraPropia(jugador, JUGADOR_INEXISTENTE_ID);
    }

    private PlanAsignado plan(int id, int jugadorId, boolean activo, int baseId) {
        Usuario delJugador = new Usuario("J", "j" + jugadorId + "@test", "hash", Rol.JUGADOR, true);
        ReflectionTestUtils.setField(delJugador, "id", jugadorId);
        Ejercicio sentadilla = new Ejercicio(10, "Sentadilla", "P");
        PlanAsignado nuevo = new PlanAsignado();
        ReflectionTestUtils.setField(nuevo, "id", id);
        ReflectionTestUtils.setField(nuevo, "jugador", delJugador);
        ReflectionTestUtils.setField(nuevo, "activo", activo);
        var semana = nuevo.agregarSemana(1);
        int seq = baseId;

        // Día 1 (pasado): circuito de 2 ejercicios.
        PlanAsignadoDia pasado = semana.agregarDia(1, null, HOY.minusDays(5));
        PlanAsignadoEjercicio c1 = pasado.agregarEjercicio(sentadilla, 1, null);
        c1.configurarCircuito(true, 4);
        ReflectionTestUtils.setField(c1, "id", ++seq);
        PlanAsignadoEjercicio c2 = pasado.agregarEjercicio(sentadilla, 2, null);
        c2.combinarConAnterior(true);
        ReflectionTestUtils.setField(c2, "id", ++seq);

        // Día 2 (hoy): circuito de 2 ejercicios + ejercicio suelto.
        PlanAsignadoDia hoy = semana.agregarDia(2, null, HOY);
        PlanAsignadoEjercicio h1 = hoy.agregarEjercicio(sentadilla, 1, null);
        h1.configurarCircuito(true, null);
        ReflectionTestUtils.setField(h1, "id", ++seq);
        PlanAsignadoEjercicio h2 = hoy.agregarEjercicio(sentadilla, 2, null);
        h2.combinarConAnterior(true);
        ReflectionTestUtils.setField(h2, "id", ++seq);
        PlanAsignadoEjercicio suelto = hoy.agregarEjercicio(sentadilla, 3, null);
        ReflectionTestUtils.setField(suelto, "id", ++seq);

        // Día 3 (futuro): circuito.
        PlanAsignadoDia futuro = semana.agregarDia(3, null, HOY.plusDays(1));
        PlanAsignadoEjercicio f1 = futuro.agregarEjercicio(sentadilla, 1, null);
        f1.configurarCircuito(true, 3);
        ReflectionTestUtils.setField(f1, "id", ++seq);

        return nuevo;
    }

    @Test
    void registraConTiemposYSinTiemposYUsaFechaActualDelDia() {
        ResultadoCircuitoResponse respuesta = service.registrar(
                jugador, JUGADOR_ID, PLAN_ID, circuitoPasado.getId(),
                new ResultadoCircuitoRequest(4, 900, List.of(220, 225, 225, 230)));

        ArgumentCaptor<ResultadoCircuito> guardado = ArgumentCaptor.forClass(ResultadoCircuito.class);
        verify(resultados).saveAndFlush(guardado.capture());
        assertThat(guardado.getValue().getEjercicioDia()).isSameAs(circuitoPasado);
        assertThat(guardado.getValue().getFecha()).isEqualTo(HOY.minusDays(5));
        assertThat(guardado.getValue().getRegistradoEn()).isEqualTo(AHORA);
        assertThat(respuesta.vueltasCompletadas()).isEqualTo(4);
        assertThat(respuesta.duracionSegundos()).isEqualTo(900);
        assertThat(respuesta.tiemposVueltas()).containsExactly(220, 225, 225, 230);
        verify(avisos).resultadoCargado(circuitoPasado.getDia());

        ResultadoCircuitoResponse sinTiempos = service.registrar(
                jugador, JUGADOR_ID, PLAN_ID, circuitoHoy.getId(),
                new ResultadoCircuitoRequest(3, 450, null));
        assertThat(sinTiempos.tiemposVueltas()).isEmpty();
        assertThat(sinTiempos.fecha()).isEqualTo(HOY);
    }

    @Test
    void rechazaCon400DiaFuturoEjercicioNoCabezaYTiemposInconsistentes() {
        assertThatThrownBy(() -> service.registrar(
                jugador, JUGADOR_ID, PLAN_ID, circuitoFuturo.getId(),
                new ResultadoCircuitoRequest(3, 600, null)))
                .isInstanceOf(DatosInvalidosException.class);

        for (int noCabeza : List.of(circuitoSegundo.getId(), sueltoHoy.getId())) {
            assertThatThrownBy(() -> service.registrar(
                    jugador, JUGADOR_ID, PLAN_ID, noCabeza,
                    new ResultadoCircuitoRequest(3, 600, null)))
                    .isInstanceOf(DatosInvalidosException.class);
        }

        assertThatThrownBy(() -> service.registrar(
                jugador, JUGADOR_ID, PLAN_ID, circuitoHoy.getId(),
                new ResultadoCircuitoRequest(3, 600, List.of(200, 200))))
                .isInstanceOf(DatosInvalidosException.class);

        verify(resultados, never()).saveAndFlush(any());
        verify(avisos, never()).resultadoCargado(any());
    }

    @Test
    void rechazaDuplicadoCon409EnChequeoYEnUnique() {
        when(resultados.existsByEjercicioDiaId(circuitoHoy.getId())).thenReturn(true);
        assertThatThrownBy(() -> service.registrar(
                jugador, JUGADOR_ID, PLAN_ID, circuitoHoy.getId(),
                new ResultadoCircuitoRequest(3, 500, null)))
                .isInstanceOf(ConflictoException.class);

        when(resultados.existsByEjercicioDiaId(circuitoHoy.getId())).thenReturn(false);
        when(resultados.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uq"));
        assertThatThrownBy(() -> service.registrar(
                jugador, JUGADOR_ID, PLAN_ID, circuitoHoy.getId(),
                new ResultadoCircuitoRequest(3, 500, null)))
                .isInstanceOf(ConflictoException.class);
    }

    @Test
    void editaYBorraDentroDeLos7DiasYRechazaAlOctavoDia() {
        // 7 días atrás en la zona de Buenos Aires: todavía entra.
        Instant hace7Dias = LocalDate.of(2026, 12, 8).atTime(23, 30).atZone(ZONA).toInstant();
        ResultadoCircuito alLimite = new ResultadoCircuito(circuitoPasado, plan.getJugador(), HOY.minusDays(5), hace7Dias);
        alLimite.cargar(3, 600, List.of(200, 200, 200));
        when(resultados.findByEjercicioDiaId(circuitoPasado.getId())).thenReturn(Optional.of(alLimite));

        ResultadoCircuitoResponse editado = service.editar(
                jugador, JUGADOR_ID, PLAN_ID, circuitoPasado.getId(),
                new ResultadoCircuitoRequest(4, 800, List.of(190, 200, 205, 205)));
        assertThat(editado.vueltasCompletadas()).isEqualTo(4);
        assertThat(editado.duracionSegundos()).isEqualTo(800);
        assertThat(editado.tiemposVueltas()).containsExactly(190, 200, 205, 205);

        // Si tiemposVueltas llega vacío al editar, también valida tamaño al mandar no vacío.
        assertThatThrownBy(() -> service.editar(
                jugador, JUGADOR_ID, PLAN_ID, circuitoPasado.getId(),
                new ResultadoCircuitoRequest(4, 800, List.of(190))))
                .isInstanceOf(DatosInvalidosException.class);

        service.borrar(jugador, JUGADOR_ID, PLAN_ID, circuitoPasado.getId());
        verify(resultados).delete(alLimite);
        verify(avisos, never()).resultadoCargado(any());

        // 8 días atrás: fuera de plazo (400).
        Instant hace8Dias = LocalDate.of(2026, 12, 7).atTime(23, 59).atZone(ZONA).toInstant();
        ResultadoCircuito vencido = new ResultadoCircuito(circuitoPasado, plan.getJugador(), HOY.minusDays(5), hace8Dias);
        when(resultados.findByEjercicioDiaId(circuitoPasado.getId())).thenReturn(Optional.of(vencido));

        assertThatThrownBy(() -> service.editar(
                jugador, JUGADOR_ID, PLAN_ID, circuitoPasado.getId(),
                new ResultadoCircuitoRequest(4, 800, null)))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.borrar(jugador, JUGADOR_ID, PLAN_ID, circuitoPasado.getId()))
                .isInstanceOf(DatosInvalidosException.class);
    }

    @Test
    void verificaPermisosPlanInactivoYRecursosInexistentes() {
        for (UsuarioAutenticado sinPermiso : List.of(entrenador, admin, otroJugador)) {
            assertThatThrownBy(() -> service.registrar(
                    sinPermiso, JUGADOR_ID, PLAN_ID, circuitoHoy.getId(),
                    new ResultadoCircuitoRequest(3, 500, null)))
                    .isInstanceOf(AccesoDenegadoException.class);
            assertThatThrownBy(() -> service.editar(
                    sinPermiso, JUGADOR_ID, PLAN_ID, circuitoHoy.getId(),
                    new ResultadoCircuitoRequest(3, 500, null)))
                    .isInstanceOf(AccesoDenegadoException.class);
            assertThatThrownBy(() -> service.borrar(sinPermiso, JUGADOR_ID, PLAN_ID, circuitoHoy.getId()))
                    .isInstanceOf(AccesoDenegadoException.class);
        }

        assertThatThrownBy(() -> service.registrar(
                jugador, JUGADOR_ID, PLAN_INACTIVO_ID, circuitoInactivo.getId(),
                new ResultadoCircuitoRequest(3, 500, null)))
                .isInstanceOf(ConflictoException.class);

        when(resultados.findByEjercicioDiaId(circuitoHoy.getId())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.editar(
                jugador, JUGADOR_ID, PLAN_ID, circuitoHoy.getId(),
                new ResultadoCircuitoRequest(3, 500, null)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.borrar(jugador, JUGADOR_ID, PLAN_ID, circuitoHoy.getId()))
                .isInstanceOf(RecursoNoEncontradoException.class);

        assertThatThrownBy(() -> service.registrar(
                jugador, JUGADOR_ID, PLAN_ID, circuitoAjeno.getId(),
                new ResultadoCircuitoRequest(3, 500, null)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.registrar(
                jugador, JUGADOR_ID, 999, circuitoHoy.getId(),
                new ResultadoCircuitoRequest(3, 500, null)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.registrar(
                jugador, JUGADOR_INEXISTENTE_ID, PLAN_ID, circuitoHoy.getId(),
                new ResultadoCircuitoRequest(3, 500, null)))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }
}
