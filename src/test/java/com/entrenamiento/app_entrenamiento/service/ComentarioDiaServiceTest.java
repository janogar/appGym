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

import com.entrenamiento.app_entrenamiento.dto.ComentarioDiaRequest;
import com.entrenamiento.app_entrenamiento.dto.ComentarioDiaResponse;
import com.entrenamiento.app_entrenamiento.model.ComentarioDia;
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

// Comentario por día del plan asignado (T32, decisión 36), sin base.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ComentarioDiaServiceTest {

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

    // Un día de ayer, uno de hoy y uno en una semana. Los de otros planes
    // suman 100 o 200.
    private static final int DIA_PASADO = 401;
    private static final int DIA_HOY = 402;
    private static final int DIA_FUTURO = 403;

    @Mock
    private PlanAsignadoRepository planes;

    @Mock
    private ComentarioDiaRepository comentarios;

    @Mock
    private AccesoJugadorService acceso;

    @Mock
    private AvisoService avisos;

    private ComentarioDiaService service;

    private final UsuarioAutenticado jugador = new UsuarioAutenticado(JUGADOR_ID, Rol.JUGADOR);
    private final UsuarioAutenticado entrenador = new UsuarioAutenticado(ENTRENADOR_ID, Rol.ENTRENADOR);
    private final UsuarioAutenticado admin = new UsuarioAutenticado(3, Rol.ADMIN);
    private final UsuarioAutenticado otroJugador = new UsuarioAutenticado(21, Rol.JUGADOR);

    private PlanAsignado plan;

    @BeforeEach
    void preparar() {
        service = new ComentarioDiaService(
                new PlanAsignadoService(planes, mock(RegistroRMRepository.class),
                        mock(ResultadoSeriePlanRepository.class), mock(ResultadoCircuitoRepository.class),
                        comentarios, mock(EstadoDiaRepository.class), mock(SensacionDiaRepository.class), acceso, RELOJ),
                acceso, comentarios, avisos, RELOJ);
        plan = plan(PLAN_ID, JUGADOR_ID, true, 0);
        PlanAsignado inactivo = plan(PLAN_INACTIVO_ID, JUGADOR_ID, false, 100);
        PlanAsignado ajeno = plan(PLAN_AJENO_ID, 21, true, 200);

        when(planes.findById(anyInt())).thenReturn(Optional.empty());
        when(planes.findById(PLAN_ID)).thenReturn(Optional.of(plan));
        when(planes.findById(PLAN_INACTIVO_ID)).thenReturn(Optional.of(inactivo));
        when(planes.findById(PLAN_AJENO_ID)).thenReturn(Optional.of(ajeno));
        when(comentarios.findByDiaId(anyInt())).thenReturn(Optional.empty());
        when(comentarios.saveAndFlush(any())).thenAnswer(invocacion -> invocacion.getArgument(0));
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

    // Un comentario ya guardado del día, creado en ese instante.
    private ComentarioDia guardado(int diaId) {
        ComentarioDia comentario = new ComentarioDia(diaDelPlan(diaId), "Bien", Instant.parse("2026-11-20T12:00:00Z"));
        ReflectionTestUtils.setField(comentario, "id", 900);
        when(comentarios.findByDiaId(diaId)).thenReturn(Optional.of(comentario));
        return comentario;
    }

    private static ComentarioDiaRequest pedido(String texto) {
        return new ComentarioDiaRequest(texto);
    }

    // Alta

    @Test
    void elJugadorComentaUnDiaDeHoy() {
        ComentarioDiaResponse respuesta = service.crear(jugador, JUGADOR_ID, PLAN_ID, DIA_HOY, pedido("Bien"));

        verify(acceso).verificarEscrituraPropia(jugador, JUGADOR_ID);
        ArgumentCaptor<ComentarioDia> guardado = ArgumentCaptor.forClass(ComentarioDia.class);
        verify(comentarios).saveAndFlush(guardado.capture());
        assertThat(guardado.getValue().getDia().getId()).isEqualTo(DIA_HOY);
        verify(avisos).comentarioDia(guardado.getValue());
        assertThat(respuesta.diaId()).isEqualTo(DIA_HOY);
        assertThat(respuesta.texto()).isEqualTo("Bien");
        assertThat(respuesta.creadoEn()).isEqualTo(RELOJ.instant());
        assertThat(respuesta.editadoEn()).isNull();
        assertThat(respuesta.leidoEn()).isNull();
    }

    @Test
    void tambienUnDiaPasado() {
        assertThat(service.crear(jugador, JUGADOR_ID, PLAN_ID, DIA_PASADO, pedido("Bien")).diaId())
                .isEqualTo(DIA_PASADO);
    }

    @Test
    void unDiaFuturoDa400SinGuardar() {
        assertThatThrownBy(() -> service.crear(jugador, JUGADOR_ID, PLAN_ID, DIA_FUTURO, pedido("Bien")))
                .isInstanceOf(DatosInvalidosException.class);

        verify(comentarios, never()).saveAndFlush(any());
    }

    @Test
    void laFechaQueCuentaEsLaActualDelDia() {
        diaDelPlan(DIA_FUTURO).mover(HOY, false);

        assertThat(service.crear(jugador, JUGADOR_ID, PLAN_ID, DIA_FUTURO, pedido("Bien")).diaId())
                .isEqualTo(DIA_FUTURO);
    }

    @Test
    void unDiaYaComentadoDa409() {
        when(comentarios.existsByDiaId(DIA_HOY)).thenReturn(true);

        assertThatThrownBy(() -> service.crear(jugador, JUGADOR_ID, PLAN_ID, DIA_HOY, pedido("Otro")))
                .isInstanceOf(ConflictoException.class);
        verify(comentarios, never()).saveAndFlush(any());
    }

    @Test
    void siLoFrenaElUniqueDeLaBaseTambienDa409() {
        when(comentarios.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uq_comentario_dia_dia"));

        assertThatThrownBy(() -> service.crear(jugador, JUGADOR_ID, PLAN_ID, DIA_HOY, pedido("Bien")))
                .isInstanceOf(ConflictoException.class);
    }

    // Edición y borrado: sin plazo

    @Test
    void elJugadorEditaYQuedaLaFechaDeEdicion() {
        ComentarioDia comentario = guardado(DIA_PASADO);

        ComentarioDiaResponse respuesta = service.editar(jugador, JUGADOR_ID, PLAN_ID, DIA_PASADO,
                pedido("Mejor de lo que pensaba"));

        assertThat(comentario.getTexto()).isEqualTo("Mejor de lo que pensaba");
        assertThat(comentario.getEditadoEn()).isEqualTo(RELOJ.instant());
        verify(avisos).comentarioDia(comentario);
        assertThat(respuesta.id()).isEqualTo(900);
        assertThat(respuesta.texto()).isEqualTo("Mejor de lo que pensaba");
        assertThat(respuesta.creadoEn()).isEqualTo(Instant.parse("2026-11-20T12:00:00Z"));
        assertThat(respuesta.editadoEn()).isEqualTo(RELOJ.instant());
    }

    @Test
    void editarUnComentarioLeidoLoVuelveASinLeer() {
        ComentarioDia comentario = guardado(DIA_PASADO);
        comentario.marcarLeido(Instant.parse("2026-11-21T10:00:00Z"));

        ComentarioDiaResponse respuesta = service.editar(jugador, JUGADOR_ID, PLAN_ID, DIA_PASADO,
                pedido("Editado"));

        assertThat(comentario.getLeidoEn()).isNull();
        assertThat(respuesta.leidoEn()).isNull();
    }

    @Test
    void elEntrenadorMarcaLeidoDeFormaIdempotenteTambienEnPlanInactivo() {
        ComentarioDia comentario = guardado(DIA_HOY);

        ComentarioDiaResponse primera = service.marcarLeido(entrenador, JUGADOR_ID, PLAN_ID, DIA_HOY);
        assertThat(primera.leidoEn()).isEqualTo(RELOJ.instant());
        verify(avisos, never()).comentarioDia(any());
        assertThat(comentario.getLeidoEn()).isEqualTo(RELOJ.instant());

        Instant previo = Instant.parse("2026-11-22T15:00:00Z");
        ReflectionTestUtils.setField(comentario, "leidoEn", previo);
        ComentarioDiaResponse segunda = service.marcarLeido(entrenador, JUGADOR_ID, PLAN_ID, DIA_HOY);
        assertThat(segunda.leidoEn()).isEqualTo(previo);
        assertThat(comentario.getLeidoEn()).isEqualTo(previo);

        ComentarioDia comentarioInactivo = new ComentarioDia(
                plan(PLAN_INACTIVO_ID, JUGADOR_ID, false, 100).getSemanas().get(0).getDias().get(0),
                "Viejo", Instant.parse("2026-11-10T10:00:00Z"));
        when(comentarios.findByDiaId(DIA_PASADO + 100)).thenReturn(Optional.of(comentarioInactivo));
        assertThat(service.marcarLeido(entrenador, JUGADOR_ID, PLAN_INACTIVO_ID, DIA_PASADO + 100).leidoEn())
                .isEqualTo(RELOJ.instant());
    }

    @Test
    void marcarLeidoRechazaAQuienNoEsSuEntrenadorYDa404SinComentario() {
        for (UsuarioAutenticado sinPermiso : List.of(jugador, admin, otroJugador, new UsuarioAutenticado(999, Rol.ENTRENADOR))) {
            doThrow(new AccesoDenegadoException("No tenés acceso a este jugador"))
                    .when(acceso).verificarEscrituraPlan(sinPermiso, JUGADOR_ID);
            assertThatThrownBy(() -> service.marcarLeido(sinPermiso, JUGADOR_ID, PLAN_ID, DIA_HOY))
                    .isInstanceOf(AccesoDenegadoException.class);
        }
        assertThatThrownBy(() -> service.marcarLeido(entrenador, JUGADOR_ID, PLAN_ID, DIA_HOY))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void elJugadorBorraSuComentario() {
        ComentarioDia comentario = guardado(DIA_PASADO);

        service.borrar(jugador, JUGADOR_ID, PLAN_ID, DIA_PASADO);

        verify(comentarios).delete(comentario);
        verify(avisos, never()).comentarioDia(any());
    }

    @Test
    void editarOBorrarUnDiaSinComentarioDa404() {
        assertThatThrownBy(() -> service.editar(jugador, JUGADOR_ID, PLAN_ID, DIA_HOY, pedido("Bien")))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.borrar(jugador, JUGADOR_ID, PLAN_ID, DIA_HOY))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    // Acceso, estado y 404

    @Test
    void elEntrenadorElAdminYOtroJugadorReciben403() {
        ComentarioDia comentario = guardado(DIA_HOY);
        for (UsuarioAutenticado sinPermiso : List.of(entrenador, admin, otroJugador)) {
            assertThatThrownBy(() -> service.crear(sinPermiso, JUGADOR_ID, PLAN_ID, DIA_PASADO, pedido("Bien")))
                    .isInstanceOf(AccesoDenegadoException.class);
            assertThatThrownBy(() -> service.editar(sinPermiso, JUGADOR_ID, PLAN_ID, DIA_HOY, pedido("Otro")))
                    .isInstanceOf(AccesoDenegadoException.class);
            assertThatThrownBy(() -> service.borrar(sinPermiso, JUGADOR_ID, PLAN_ID, DIA_HOY))
                    .isInstanceOf(AccesoDenegadoException.class);
        }
        assertThat(comentario.getTexto()).isEqualTo("Bien");
        verify(planes, never()).findById(anyInt());
        verify(comentarios, never()).saveAndFlush(any());
        verify(comentarios, never()).delete(any());
    }

    @Test
    void unPlanInactivoDa409() {
        assertThatThrownBy(() -> service.crear(jugador, JUGADOR_ID, PLAN_INACTIVO_ID, DIA_HOY + 100, pedido("Bien")))
                .isInstanceOf(ConflictoException.class);
        assertThatThrownBy(() -> service.editar(jugador, JUGADOR_ID, PLAN_INACTIVO_ID, DIA_HOY + 100,
                pedido("Bien")))
                .isInstanceOf(ConflictoException.class);
        assertThatThrownBy(() -> service.borrar(jugador, JUGADOR_ID, PLAN_INACTIVO_ID, DIA_HOY + 100))
                .isInstanceOf(ConflictoException.class);
    }

    @Test
    void unDiaDeOtroPlanUnPlanAjenoOUnJugadorInexistenteDan404() {
        assertThatThrownBy(() -> service.crear(jugador, JUGADOR_ID, PLAN_ID, DIA_HOY + 200, pedido("Bien")))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.crear(jugador, JUGADOR_ID, PLAN_ID, 999, pedido("Bien")))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.crear(jugador, JUGADOR_ID, PLAN_AJENO_ID, DIA_HOY + 200, pedido("Bien")))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.crear(jugador, JUGADOR_ID, 999, DIA_HOY, pedido("Bien")))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.crear(jugador, JUGADOR_INEXISTENTE_ID, PLAN_ID, DIA_HOY, pedido("Bien")))
                .isInstanceOf(RecursoNoEncontradoException.class);
        verify(comentarios, never()).saveAndFlush(any());
    }
}
