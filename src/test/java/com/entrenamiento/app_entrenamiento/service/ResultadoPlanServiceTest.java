package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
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

import com.entrenamiento.app_entrenamiento.dto.ResultadoPlanRequest;
import com.entrenamiento.app_entrenamiento.dto.ResultadoPlanResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoEjercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSemana;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSerie;
import com.entrenamiento.app_entrenamiento.model.RegistroRM;
import com.entrenamiento.app_entrenamiento.model.ResultadoSeriePlan;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoCarga;
import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;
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

// Resultados sobre el plan asignado (T30, decisión 75), sin base.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ResultadoPlanServiceTest {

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

    // Una serie de la sentadilla en cada día: ayer, hoy y en una semana. Las
    // de otros planes suman 100 o 200.
    private static final int SERIE_PASADA = 301;
    private static final int SERIE_HOY = 302;
    private static final int SERIE_FUTURA = 303;

    @Mock
    private PlanAsignadoRepository planes;

    @Mock
    private RegistroRMRepository registrosRM;

    @Mock
    private ResultadoSeriePlanRepository resultados;

    @Mock
    private AccesoJugadorService acceso;

    @Mock
    private AuditoriaService auditoria;

    @Mock
    private AvisoService avisos;

    private ResultadoPlanService service;

    private final UsuarioAutenticado jugador = new UsuarioAutenticado(JUGADOR_ID, Rol.JUGADOR);
    private final UsuarioAutenticado entrenador = new UsuarioAutenticado(ENTRENADOR_ID, Rol.ENTRENADOR);
    private final UsuarioAutenticado admin = new UsuarioAutenticado(3, Rol.ADMIN);
    private final UsuarioAutenticado otroJugador = new UsuarioAutenticado(21, Rol.JUGADOR);

    private Ejercicio sentadilla;
    private PlanAsignado plan;

    @BeforeEach
    void preparar() {
        service = new ResultadoPlanService(
                new PlanAsignadoService(planes, registrosRM, resultados, mock(ResultadoCircuitoRepository.class),
                        mock(ComentarioDiaRepository.class), mock(EstadoDiaRepository.class), mock(SensacionDiaRepository.class), acceso, RELOJ),
                acceso, resultados, registrosRM, auditoria, avisos, RELOJ);
        sentadilla = new Ejercicio(10, "Sentadilla", "P");
        plan = plan(PLAN_ID, JUGADOR_ID, true, 0);
        PlanAsignado inactivo = plan(PLAN_INACTIVO_ID, JUGADOR_ID, false, 100);
        PlanAsignado ajeno = plan(PLAN_AJENO_ID, 21, true, 200);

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

    private PlanAsignado plan(int id, int jugadorId, boolean activo, int desplazamiento) {
        Usuario delJugador = new Usuario("J", "j" + jugadorId + "@test", "hash", Rol.JUGADOR, true);
        ReflectionTestUtils.setField(delJugador, "id", jugadorId);
        PlanAsignado nuevo = new PlanAsignado();
        ReflectionTestUtils.setField(nuevo, "id", id);
        ReflectionTestUtils.setField(nuevo, "jugador", delJugador);
        ReflectionTestUtils.setField(nuevo, "nombre", "Pretemporada");
        ReflectionTestUtils.setField(nuevo, "fechaInicio", HOY.minusDays(1));
        ReflectionTestUtils.setField(nuevo, "activo", activo);
        PlanAsignadoSemana semana1 = nuevo.agregarSemana(1);
        PlanAsignadoSemana semana2 = nuevo.agregarSemana(2);
        serie(semana1, 1, HOY.minusDays(1), SERIE_PASADA + desplazamiento);
        serie(semana1, 2, HOY, SERIE_HOY + desplazamiento);
        serie(semana2, 1, HOY.plusDays(6), SERIE_FUTURA + desplazamiento);
        return nuevo;
    }

    private void serie(PlanAsignadoSemana semana, int numero, LocalDate fecha, int id) {
        PlanAsignadoEjercicio delDia = semana.agregarDia(numero, null, fecha).agregarEjercicio(sentadilla, 1, null);
        PlanAsignadoSerie serie = delDia.agregarSerie(1, TipoCarga.PORCENTAJE_RM, 5, null, null, 75.0, null, sentadilla);
        ReflectionTestUtils.setField(serie, "id", id);
    }

    private PlanAsignadoSerie serieDelPlan(int id) {
        return plan.getSemanas().stream()
                .flatMap(s -> s.getDias().stream())
                .flatMap(d -> d.getEjercicios().stream())
                .flatMap(e -> e.getSeries().stream())
                .filter(s -> s.getId() == id)
                .findFirst().orElseThrow();
    }

    // Un resultado ya guardado de la serie, cargado en ese instante.
    private ResultadoSeriePlan guardado(int serieId, String registradoEn) {
        PlanAsignadoSerie serie = serieDelPlan(serieId);
        ResultadoSeriePlan resultado = new ResultadoSeriePlan(serie, plan.getJugador(), sentadilla,
                serie.getEjercicioDia().getDia().getFechaActual(), Instant.parse(registradoEn));
        ReflectionTestUtils.setField(resultado, "id", 900);
        resultado.cargar(80, 5, null, null, null);
        when(resultados.findBySerieId(serieId)).thenReturn(Optional.of(resultado));
        return resultado;
    }

    private void rm(int id, double peso, LocalDate fecha) {
        RegistroRM registro = new RegistroRM(sentadilla, peso, fecha);
        ReflectionTestUtils.setField(registro, "id", id);
        when(registrosRM.findByJugadorIdAndEjercicioId(JUGADOR_ID, sentadilla.getId()))
                .thenReturn(List.of(registro));
    }

    private static ResultadoPlanRequest pedido(double peso, int repeticiones) {
        return new ResultadoPlanRequest(peso, repeticiones, null, null, null, null);
    }

    // Alta

    @Test
    void elJugadorRegistraUnaSerieDeHoy() {
        ResultadoPlanResponse respuesta = service.registrar(jugador, JUGADOR_ID, PLAN_ID, SERIE_HOY,
                new ResultadoPlanRequest(80.0, 5, null, 40, 35.5, null));

        verify(acceso).verificarEscrituraPropia(jugador, JUGADOR_ID);
        ArgumentCaptor<ResultadoSeriePlan> guardado = ArgumentCaptor.forClass(ResultadoSeriePlan.class);
        verify(resultados).saveAndFlush(guardado.capture());
        assertThat(guardado.getValue().getSerie().getId()).isEqualTo(SERIE_HOY);
        assertThat(guardado.getValue().getJugador().getId()).isEqualTo(JUGADOR_ID);
        assertThat(guardado.getValue().getEjercicio()).isEqualTo(sentadilla);
        assertThat(respuesta.serieId()).isEqualTo(SERIE_HOY);
        assertThat(respuesta.ejercicioId()).isEqualTo(10);
        assertThat(respuesta.fecha()).isEqualTo(HOY);
        assertThat(respuesta.registradoEn()).isEqualTo(RELOJ.instant());
        assertThat(respuesta.peso()).isEqualTo(80.0);
        assertThat(respuesta.repeticiones()).isEqualTo(5);
        assertThat(respuesta.repeticionesParte2()).isNull();
        assertThat(respuesta.duracionSegundos()).isEqualTo(40);
        assertThat(respuesta.alturaSaltoCm()).isEqualTo(35.5);
        assertThat(respuesta.rmActualizado()).isFalse();
        verify(avisos).resultadoCargado(guardado.getValue().getSerie().getEjercicioDia().getDia());
        verify(avisos, never()).rmNuevo(any(), any());
    }

    @Test
    void enUnDiaPasadoLaFechaEsLaDelDia() {
        ResultadoPlanResponse respuesta = service.registrar(jugador, JUGADOR_ID, PLAN_ID, SERIE_PASADA, pedido(80, 5));

        assertThat(respuesta.fecha()).isEqualTo(HOY.minusDays(1));
        assertThat(respuesta.registradoEn()).isEqualTo(RELOJ.instant());
    }

    @Test
    void unDiaFuturoDa400SinGuardar() {
        assertThatThrownBy(() -> service.registrar(jugador, JUGADOR_ID, PLAN_ID, SERIE_FUTURA, pedido(80, 5)))
                .isInstanceOf(DatosInvalidosException.class);

        verify(resultados, never()).saveAndFlush(any());
    }

    @Test
    void laFechaQueCuentaEsLaActualDelDia() {
        serieDelPlan(SERIE_FUTURA).getEjercicioDia().getDia().mover(HOY, false);

        ResultadoPlanResponse respuesta = service.registrar(jugador, JUGADOR_ID, PLAN_ID, SERIE_FUTURA, pedido(80, 5));

        assertThat(respuesta.fecha()).isEqualTo(HOY);
    }

    @Test
    void unaSerieYaRegistradaDa409() {
        when(resultados.existsBySerieId(SERIE_HOY)).thenReturn(true);

        assertThatThrownBy(() -> service.registrar(jugador, JUGADOR_ID, PLAN_ID, SERIE_HOY, pedido(80, 5)))
                .isInstanceOf(ConflictoException.class);
        verify(resultados, never()).saveAndFlush(any());
    }

    @Test
    void siLaFrenaElUniqueDeLaBaseTambienDa409() {
        when(resultados.saveAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("uq_resultado_serie_plan_serie"));

        assertThatThrownBy(() -> service.registrar(jugador, JUGADOR_ID, PLAN_ID, SERIE_HOY, pedido(80, 1)))
                .isInstanceOf(ConflictoException.class);
        verify(registrosRM, never()).save(any());
    }

    // RM automático (decisión 68)

    @Test
    void unaRepeticionQueSuperaElRmVigenteLoSubeYQuedaEnLaAuditoria() {
        rm(1, 100, HOY.minusDays(30));

        ResultadoPlanResponse respuesta = service.registrar(jugador, JUGADOR_ID, PLAN_ID, SERIE_HOY, pedido(105, 1));

        assertThat(respuesta.rmActualizado()).isTrue();
        ArgumentCaptor<RegistroRM> nuevo = ArgumentCaptor.forClass(RegistroRM.class);
        verify(registrosRM).save(nuevo.capture());
        assertThat(nuevo.getValue().getPeso()).isEqualTo(105.0);
        assertThat(nuevo.getValue().getFecha()).isEqualTo(HOY);
        assertThat(nuevo.getValue().getEjercicio()).isEqualTo(sentadilla);
        assertThat(nuevo.getValue().getJugador().getId()).isEqualTo(JUGADOR_ID);
        verify(auditoria).registrar(eq(TipoEventoAuditoria.ALTA_RM), eq(JUGADOR_ID), eq(JUGADOR_ID),
                contains("105.0 kg (resultado)"));
        verify(avisos).rmNuevo(nuevo.getValue().getJugador(), sentadilla);
    }

    @Test
    void sinRmPrevioUnaRepeticionCreaElPrimero() {
        ResultadoPlanResponse respuesta = service.registrar(jugador, JUGADOR_ID, PLAN_ID, SERIE_HOY, pedido(60, 1));

        assertThat(respuesta.rmActualizado()).isTrue();
        verify(registrosRM).save(any());
    }

    @Test
    void masRepeticionesUnaCombinadaOUnPesoQueNoSuperaNoTocanElRm() {
        rm(1, 100, HOY.minusDays(30));

        for (ResultadoPlanRequest request : List.of(
                pedido(200, 2),
                new ResultadoPlanRequest(200.0, 1, 1, null, null, null),
                pedido(100, 1),
                pedido(0, 1))) {
            assertThat(service.registrar(jugador, JUGADOR_ID, PLAN_ID, SERIE_HOY, request).rmActualizado())
                    .isFalse();
        }
        verify(registrosRM, never()).save(any());
        verify(auditoria, never()).registrar(any(), any(), anyInt(), anyString());
    }

    @Test
    void unaRepeticionEnEjercicioConRmBaseNoCreaNiSubeRm() {
        sentadilla.setRmBase(new Ejercicio(1, "Sentadilla principal", "P"));

        assertThat(service.registrar(jugador, JUGADOR_ID, PLAN_ID, SERIE_HOY, pedido(150, 1)).rmActualizado())
                .isFalse();

        guardado(SERIE_PASADA, "2026-12-01T11:00:00Z");
        assertThat(service.editar(jugador, JUGADOR_ID, PLAN_ID, SERIE_PASADA, pedido(160, 1)).rmActualizado())
                .isFalse();

        verify(registrosRM, never()).save(any());
        verify(auditoria, never()).registrar(any(), any(), anyInt(), anyString());
    }

    // Edición y borrado: hasta 7 días después de la carga (decisión 32)

    @Test
    void elJugadorEditaDentroDeLos7Dias() {
        // 24/11 a las 09:00 en Buenos Aires: hoy es el último día.
        ResultadoSeriePlan resultado = guardado(SERIE_PASADA, "2026-11-24T12:00:00Z");

        ResultadoPlanResponse respuesta = service.editar(jugador, JUGADOR_ID, PLAN_ID, SERIE_PASADA,
                new ResultadoPlanRequest(85.0, 4, null, null, 30.0, null));

        assertThat(resultado.getPeso()).isEqualTo(85.0);
        assertThat(resultado.getRepeticiones()).isEqualTo(4);
        assertThat(resultado.getAlturaSaltoCm()).isEqualTo(30.0);
        assertThat(respuesta.id()).isEqualTo(900);
        assertThat(respuesta.registradoEn()).isEqualTo(Instant.parse("2026-11-24T12:00:00Z"));
        assertThat(respuesta.rmActualizado()).isFalse();
        verify(avisos, never()).resultadoCargado(any());
        verify(avisos, never()).rmNuevo(any(), any());
    }

    @Test
    void editarAUnaRepeticionQueSuperaElRmLoSube() {
        rm(1, 100, HOY.minusDays(30));
        guardado(SERIE_HOY, "2026-12-01T11:00:00Z");

        assertThat(service.editar(jugador, JUGADOR_ID, PLAN_ID, SERIE_HOY, pedido(110, 1)).rmActualizado()).isTrue();
        verify(auditoria).registrar(eq(TipoEventoAuditoria.ALTA_RM), eq(JUGADOR_ID), eq(JUGADOR_ID), anyString());
        verify(avisos).rmNuevo(any(), eq(sentadilla));
        verify(avisos, never()).resultadoCargado(any());
    }

    @Test
    void elJugadorBorraDentroDeLos7DiasYElRmNoCambia() {
        ResultadoSeriePlan resultado = guardado(SERIE_PASADA, "2026-11-24T12:00:00Z");

        service.borrar(jugador, JUGADOR_ID, PLAN_ID, SERIE_PASADA);

        verify(resultados).delete(resultado);
        verify(registrosRM, never()).save(any());
        verify(registrosRM, never()).delete(any());
    }

    @Test
    void despuesDe7DiasEditarYBorrarDan400() {
        // 23/11 a las 23:00 en Buenos Aires (24/11 en UTC): ya pasaron 8 días.
        ResultadoSeriePlan resultado = guardado(SERIE_PASADA, "2026-11-24T02:00:00Z");

        assertThatThrownBy(() -> service.editar(jugador, JUGADOR_ID, PLAN_ID, SERIE_PASADA, pedido(85, 4)))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.borrar(jugador, JUGADOR_ID, PLAN_ID, SERIE_PASADA))
                .isInstanceOf(DatosInvalidosException.class);
        assertThat(resultado.getPeso()).isEqualTo(80.0);
        verify(resultados, never()).delete(any());
    }

    @Test
    void editarOBorrarUnaSerieSinResultadoDa404() {
        assertThatThrownBy(() -> service.editar(jugador, JUGADOR_ID, PLAN_ID, SERIE_HOY, pedido(85, 4)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.borrar(jugador, JUGADOR_ID, PLAN_ID, SERIE_HOY))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    // Acceso, estado y 404

    @Test
    void elEntrenadorElAdminYOtroJugadorReciben403() {
        guardado(SERIE_HOY, "2026-12-01T11:00:00Z");
        for (UsuarioAutenticado sinPermiso : List.of(entrenador, admin, otroJugador)) {
            assertThatThrownBy(() -> service.registrar(sinPermiso, JUGADOR_ID, PLAN_ID, SERIE_PASADA, pedido(80, 5)))
                    .isInstanceOf(AccesoDenegadoException.class);
            assertThatThrownBy(() -> service.editar(sinPermiso, JUGADOR_ID, PLAN_ID, SERIE_HOY, pedido(80, 5)))
                    .isInstanceOf(AccesoDenegadoException.class);
            assertThatThrownBy(() -> service.borrar(sinPermiso, JUGADOR_ID, PLAN_ID, SERIE_HOY))
                    .isInstanceOf(AccesoDenegadoException.class);
        }
        verify(planes, never()).findById(anyInt());
        verify(resultados, never()).saveAndFlush(any());
        verify(resultados, never()).delete(any());
    }

    @Test
    void unPlanInactivoDa409() {
        assertThatThrownBy(() -> service.registrar(jugador, JUGADOR_ID, PLAN_INACTIVO_ID, SERIE_HOY + 100,
                pedido(80, 5)))
                .isInstanceOf(ConflictoException.class);
        assertThatThrownBy(() -> service.borrar(jugador, JUGADOR_ID, PLAN_INACTIVO_ID, SERIE_HOY + 100))
                .isInstanceOf(ConflictoException.class);
    }

    @Test
    void unaSerieDeOtroPlanUnPlanAjenoOUnJugadorInexistenteDan404() {
        assertThatThrownBy(() -> service.registrar(jugador, JUGADOR_ID, PLAN_ID, SERIE_HOY + 200, pedido(80, 5)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.registrar(jugador, JUGADOR_ID, PLAN_ID, 999, pedido(80, 5)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.registrar(jugador, JUGADOR_ID, PLAN_AJENO_ID, SERIE_HOY + 200,
                pedido(80, 5)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.registrar(jugador, JUGADOR_ID, 999, SERIE_HOY, pedido(80, 5)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.registrar(jugador, JUGADOR_INEXISTENTE_ID, PLAN_ID, SERIE_HOY,
                pedido(80, 5)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        verify(resultados, never()).saveAndFlush(any());
    }

    // RPE opcional (T86, decisión 128)

    @Test
    void rpeConFuncionActivaSeGuardaEditaYSeLimpia() {
        plan.getJugador().setUsaRpe(true);

        ResultadoPlanResponse creado = service.registrar(jugador, JUGADOR_ID, PLAN_ID, SERIE_HOY,
                new ResultadoPlanRequest(80.0, 5, null, null, null, 8));
        assertThat(creado.rpe()).isEqualTo(8);

        ResultadoSeriePlan guardado = guardado(SERIE_HOY, "2026-12-01T11:00:00Z");
        ResultadoPlanResponse editado = service.editar(jugador, JUGADOR_ID, PLAN_ID, SERIE_HOY,
                new ResultadoPlanRequest(82.5, 5, null, null, null, 9));
        assertThat(editado.rpe()).isEqualTo(9);
        assertThat(guardado.getRpe()).isEqualTo(9);

        ResultadoPlanResponse limpiado = service.editar(jugador, JUGADOR_ID, PLAN_ID, SERIE_HOY,
                new ResultadoPlanRequest(82.5, 5, null, null, null, null));
        assertThat(limpiado.rpe()).isNull();
        assertThat(guardado.getRpe()).isNull();
    }

    @Test
    void enviarRpeConFuncionApagadaDa409YEditarSinRpeConservaElPrevio() {
        assertThatThrownBy(() -> service.registrar(jugador, JUGADOR_ID, PLAN_ID, SERIE_HOY,
                new ResultadoPlanRequest(80.0, 5, null, null, null, 8)))
                .isInstanceOf(ConflictoException.class);
        verify(resultados, never()).saveAndFlush(any());

        ResultadoSeriePlan guardado = guardado(SERIE_HOY, "2026-12-01T11:00:00Z");
        guardado.cargar(80, 5, null, null, null, 7);

        assertThatThrownBy(() -> service.editar(jugador, JUGADOR_ID, PLAN_ID, SERIE_HOY,
                new ResultadoPlanRequest(85.0, 5, null, null, null, 9)))
                .isInstanceOf(ConflictoException.class);
        assertThat(guardado.getPeso()).isEqualTo(80.0);
        assertThat(guardado.getRpe()).isEqualTo(7);

        ResultadoPlanResponse editado = service.editar(jugador, JUGADOR_ID, PLAN_ID, SERIE_HOY,
                new ResultadoPlanRequest(85.0, 5, null, null, null, null));
        assertThat(editado.peso()).isEqualTo(85.0);
        assertThat(editado.rpe()).isEqualTo(7);
        assertThat(guardado.getRpe()).isEqualTo(7);
    }
}
