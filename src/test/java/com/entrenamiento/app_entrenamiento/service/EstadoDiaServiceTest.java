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

import com.entrenamiento.app_entrenamiento.dto.EstadoDiaRequest;
import com.entrenamiento.app_entrenamiento.dto.EstadoDiaResponse;
import com.entrenamiento.app_entrenamiento.model.EstadoDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSemana;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.ComentarioDiaRepository;
import com.entrenamiento.app_entrenamiento.repository.EstadoDiaRepository;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoCircuitoRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSeriePlanRepository;
import com.entrenamiento.app_entrenamiento.repository.SensacionDiaRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

// Estado previo por día del plan asignado (T86, decisión 128), sin base.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EstadoDiaServiceTest {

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

    private static final int DIA_PASADO = 401;
    private static final int DIA_HOY = 402;
    private static final int DIA_FUTURO = 403;

    @Mock
    private PlanAsignadoRepository planes;

    @Mock
    private EstadoDiaRepository estados;

    @Mock
    private AccesoJugadorService acceso;

    private EstadoDiaService service;

    private final UsuarioAutenticado jugador = new UsuarioAutenticado(JUGADOR_ID, Rol.JUGADOR);
    private final UsuarioAutenticado entrenador = new UsuarioAutenticado(ENTRENADOR_ID, Rol.ENTRENADOR);
    private final UsuarioAutenticado admin = new UsuarioAutenticado(3, Rol.ADMIN);
    private final UsuarioAutenticado otroJugador = new UsuarioAutenticado(21, Rol.JUGADOR);

    private PlanAsignado plan;

    @BeforeEach
    void preparar() {
        service = new EstadoDiaService(
                new PlanAsignadoService(planes, mock(RegistroRMRepository.class),
                        mock(ResultadoSeriePlanRepository.class), mock(ResultadoCircuitoRepository.class),
                        mock(ComentarioDiaRepository.class), estados, mock(SensacionDiaRepository.class),
                        acceso, RELOJ),
                acceso, estados, RELOJ);
        plan = plan(PLAN_ID, JUGADOR_ID, true, true, 0);
        PlanAsignado inactivo = plan(PLAN_INACTIVO_ID, JUGADOR_ID, false, true, 100);
        PlanAsignado ajeno = plan(PLAN_AJENO_ID, 21, true, true, 200);

        when(planes.findById(anyInt())).thenReturn(Optional.empty());
        when(planes.findById(PLAN_ID)).thenReturn(Optional.of(plan));
        when(planes.findById(PLAN_INACTIVO_ID)).thenReturn(Optional.of(inactivo));
        when(planes.findById(PLAN_AJENO_ID)).thenReturn(Optional.of(ajeno));
        when(estados.findByDiaId(anyInt())).thenReturn(Optional.empty());
        when(estados.saveAndFlush(any())).thenAnswer(invocacion -> invocacion.getArgument(0));
        for (UsuarioAutenticado sinPermiso : List.of(entrenador, admin, otroJugador)) {
            doThrow(new AccesoDenegadoException("No tenés acceso a este jugador"))
                    .when(acceso).verificarEscrituraPropia(sinPermiso, JUGADOR_ID);
        }
        doThrow(new RecursoNoEncontradoException("Jugador no encontrado"))
                .when(acceso).verificarEscrituraPropia(jugador, JUGADOR_INEXISTENTE_ID);
    }

    private PlanAsignado plan(int id, int jugadorId, boolean activo, boolean usaRpe, int desplazamiento) {
        Usuario delJugador = new Usuario("J", "j" + jugadorId + "@test", "hash", Rol.JUGADOR, true);
        ReflectionTestUtils.setField(delJugador, "id", jugadorId);
        delJugador.setUsaRpe(usaRpe);
        PlanAsignado nuevo = new PlanAsignado();
        ReflectionTestUtils.setField(nuevo, "id", id);
        ReflectionTestUtils.setField(nuevo, "jugador", delJugador);
        ReflectionTestUtils.setField(nuevo, "nombre", "Pretemporada");
        ReflectionTestUtils.setField(nuevo, "fechaInicio", HOY.minusDays(1));
        ReflectionTestUtils.setField(nuevo, "activo", activo);
        PlanAsignadoSemana semana1 = nuevo.agregarSemana(1);
        PlanAsignadoSemana semana2 = nuevo.agregarSemana(2);
        dia(semana1, 1, HOY.minusDays(1), DIA_PASADO + desplazamiento);
        dia(semana1, 2, HOY, DIA_HOY + desplazamiento);
        dia(semana2, 1, HOY.plusDays(6), DIA_FUTURO + desplazamiento);
        return nuevo;
    }

    private static void dia(PlanAsignadoSemana semana, int numero, LocalDate fecha, int id) {
        ReflectionTestUtils.setField(semana.agregarDia(numero, null, fecha), "id", id);
    }

    private PlanAsignadoDia diaDelPlan(int id) {
        return plan.getSemanas().stream()
                .flatMap(s -> s.getDias().stream())
                .filter(d -> d.getId() == id)
                .findFirst().orElseThrow();
    }

    private EstadoDia guardado(int diaId) {
        EstadoDia estado = new EstadoDia(diaDelPlan(diaId), 4, 2, 1, Instant.parse("2026-11-20T12:00:00Z"));
        ReflectionTestUtils.setField(estado, "id", 900);
        when(estados.findByDiaId(diaId)).thenReturn(Optional.of(estado));
        return estado;
    }

    private static EstadoDiaRequest pedido(int sueno, int fatiga, int dolor) {
        return new EstadoDiaRequest(sueno, fatiga, dolor);
    }

    @Test
    void elJugadorRegistraUnDiaDeHoy() {
        EstadoDiaResponse respuesta = service.crear(jugador, JUGADOR_ID, PLAN_ID, DIA_HOY, pedido(4, 2, 1));

        verify(acceso).verificarEscrituraPropia(jugador, JUGADOR_ID);
        ArgumentCaptor<EstadoDia> captor = ArgumentCaptor.forClass(EstadoDia.class);
        verify(estados).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getDia().getId()).isEqualTo(DIA_HOY);
        assertThat(captor.getValue().getSueno()).isEqualTo(4);
        assertThat(captor.getValue().getFatiga()).isEqualTo(2);
        assertThat(captor.getValue().getDolor()).isEqualTo(1);
        assertThat(respuesta.diaId()).isEqualTo(DIA_HOY);
        assertThat(respuesta.sueno()).isEqualTo(4);
        assertThat(respuesta.fatiga()).isEqualTo(2);
        assertThat(respuesta.dolor()).isEqualTo(1);
        assertThat(respuesta.creadoEn()).isEqualTo(RELOJ.instant());
        assertThat(respuesta.editadoEn()).isNull();
    }

    @Test
    void unDiaFuturoDa400SinGuardar() {
        assertThatThrownBy(() -> service.crear(jugador, JUGADOR_ID, PLAN_ID, DIA_FUTURO, pedido(4, 2, 1)))
                .isInstanceOf(DatosInvalidosException.class);

        verify(estados, never()).saveAndFlush(any());
    }

    @Test
    void laFechaQueCuentaEsLaActualDelDia() {
        diaDelPlan(DIA_FUTURO).mover(HOY, false);

        EstadoDiaResponse respuesta = service.crear(jugador, JUGADOR_ID, PLAN_ID, DIA_FUTURO, pedido(3, 3, 2));

        assertThat(respuesta.diaId()).isEqualTo(DIA_FUTURO);
    }

    @Test
    void unDiaYaCargadoDa409TambienSiLoFrenaElUnique() {
        when(estados.existsByDiaId(DIA_HOY)).thenReturn(true);
        assertThatThrownBy(() -> service.crear(jugador, JUGADOR_ID, PLAN_ID, DIA_HOY, pedido(4, 2, 1)))
                .isInstanceOf(ConflictoException.class);
        verify(estados, never()).saveAndFlush(any());

        when(estados.existsByDiaId(DIA_PASADO)).thenReturn(false);
        when(estados.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uq_estado_dia_dia"));
        assertThatThrownBy(() -> service.crear(jugador, JUGADOR_ID, PLAN_ID, DIA_PASADO, pedido(4, 2, 1)))
                .isInstanceOf(ConflictoException.class);
    }

    @Test
    void elJugadorEditaYBorraSinPlazo() {
        EstadoDia estado = guardado(DIA_PASADO);

        EstadoDiaResponse editado = service.editar(jugador, JUGADOR_ID, PLAN_ID, DIA_PASADO, pedido(5, 1, 2));

        assertThat(editado.id()).isEqualTo(900);
        assertThat(editado.sueno()).isEqualTo(5);
        assertThat(editado.fatiga()).isEqualTo(1);
        assertThat(editado.dolor()).isEqualTo(2);
        assertThat(editado.creadoEn()).isEqualTo(Instant.parse("2026-11-20T12:00:00Z"));
        assertThat(editado.editadoEn()).isEqualTo(RELOJ.instant());

        service.borrar(jugador, JUGADOR_ID, PLAN_ID, DIA_PASADO);
        verify(estados).delete(estado);
    }

    @Test
    void editarOBorrarUnDiaSinEstadoDa404() {
        assertThatThrownBy(() -> service.editar(jugador, JUGADOR_ID, PLAN_ID, DIA_HOY, pedido(4, 2, 1)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.borrar(jugador, JUGADOR_ID, PLAN_ID, DIA_HOY))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void elEntrenadorElAdminYOtroJugadorReciben403() {
        guardado(DIA_HOY);
        for (UsuarioAutenticado sinPermiso : List.of(entrenador, admin, otroJugador)) {
            assertThatThrownBy(() -> service.crear(sinPermiso, JUGADOR_ID, PLAN_ID, DIA_PASADO, pedido(4, 2, 1)))
                    .isInstanceOf(AccesoDenegadoException.class);
            assertThatThrownBy(() -> service.editar(sinPermiso, JUGADOR_ID, PLAN_ID, DIA_HOY, pedido(4, 2, 1)))
                    .isInstanceOf(AccesoDenegadoException.class);
            assertThatThrownBy(() -> service.borrar(sinPermiso, JUGADOR_ID, PLAN_ID, DIA_HOY))
                    .isInstanceOf(AccesoDenegadoException.class);
        }
        verify(estados, never()).saveAndFlush(any());
        verify(estados, never()).delete(any());
    }

    @Test
    void unPlanInactivoOFuncionApagadaDan409() {
        assertThatThrownBy(() -> service.crear(jugador, JUGADOR_ID, PLAN_INACTIVO_ID, DIA_HOY + 100, pedido(4, 2, 1)))
                .isInstanceOf(ConflictoException.class);
        assertThatThrownBy(() -> service.borrar(jugador, JUGADOR_ID, PLAN_INACTIVO_ID, DIA_HOY + 100))
                .isInstanceOf(ConflictoException.class);

        guardado(DIA_HOY);
        plan.getJugador().setUsaRpe(false);
        assertThatThrownBy(() -> service.crear(jugador, JUGADOR_ID, PLAN_ID, DIA_PASADO, pedido(4, 2, 1)))
                .isInstanceOf(ConflictoException.class);
        assertThatThrownBy(() -> service.editar(jugador, JUGADOR_ID, PLAN_ID, DIA_HOY, pedido(3, 3, 3)))
                .isInstanceOf(ConflictoException.class);
        assertThatThrownBy(() -> service.borrar(jugador, JUGADOR_ID, PLAN_ID, DIA_HOY))
                .isInstanceOf(ConflictoException.class);
        verify(estados, never()).saveAndFlush(any());
        verify(estados, never()).delete(any());
    }

    @Test
    void unDiaDeOtroPlanUnPlanAjenoOUnJugadorInexistenteDan404() {
        assertThatThrownBy(() -> service.crear(jugador, JUGADOR_ID, PLAN_ID, DIA_HOY + 200, pedido(4, 2, 1)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.crear(jugador, JUGADOR_ID, PLAN_ID, 999, pedido(4, 2, 1)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.crear(jugador, JUGADOR_ID, PLAN_AJENO_ID, DIA_HOY + 200, pedido(4, 2, 1)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.crear(jugador, JUGADOR_ID, 999, DIA_HOY, pedido(4, 2, 1)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.crear(jugador, JUGADOR_INEXISTENTE_ID, PLAN_ID, DIA_HOY, pedido(4, 2, 1)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        verify(estados, never()).saveAndFlush(any());
    }
}
