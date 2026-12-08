package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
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

import com.entrenamiento.app_entrenamiento.dto.PlanAsignadoListaResponse;
import com.entrenamiento.app_entrenamiento.dto.PlanAsignadoResponse;
import com.entrenamiento.app_entrenamiento.model.ComentarioDia;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.EstadoDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoEjercicio;
import com.entrenamiento.app_entrenamiento.model.RegistroRM;
import com.entrenamiento.app_entrenamiento.model.ResultadoCircuito;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.SensacionDia;
import com.entrenamiento.app_entrenamiento.model.TipoCarga;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.model.ZonaDolor;
import com.entrenamiento.app_entrenamiento.repository.ComentarioDiaRepository;
import com.entrenamiento.app_entrenamiento.repository.EstadoDiaRepository;
import com.entrenamiento.app_entrenamiento.repository.SensacionDiaRepository;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoCircuitoRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSeriePlanRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PlanAsignadoServiceTest {

    private static final int JUGADOR_ID = 20;
    private static final int OTRO_JUGADOR_ID = 21;
    private static final int PLAN_ID = 50;
    private static final int PLAN_INACTIVO_ID = 51;
    private static final int PLAN_AJENO_ID = 60;
    private static final ZoneId ZONA = ZoneId.of("America/Argentina/Buenos_Aires");
    // 15/12/2026 en Buenos Aires.
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-15T12:00:00Z"), ZONA);

    @Mock
    private PlanAsignadoRepository planes;

    @Mock
    private RegistroRMRepository registrosRM;

    @Mock
    private ResultadoSeriePlanRepository resultados;

    @Mock
    private ResultadoCircuitoRepository resultadosCircuito;

    @Mock
    private ComentarioDiaRepository comentarios;

    @Mock
    private EstadoDiaRepository estados;

    @Mock
    private SensacionDiaRepository sensaciones;

    @Mock
    private AccesoJugadorService acceso;

    private PlanAsignadoService service;

    private final UsuarioAutenticado jugador = new UsuarioAutenticado(JUGADOR_ID, Rol.JUGADOR);
    private final UsuarioAutenticado otroEntrenador = new UsuarioAutenticado(2, Rol.ENTRENADOR);

    private Ejercicio sentadilla;
    private PlanAsignado plan;
    private PlanAsignado inactivo;

    @BeforeEach
    void preparar() {
        service = new PlanAsignadoService(
                planes, registrosRM, resultados, resultadosCircuito, comentarios, estados, sensaciones, acceso, RELOJ);
        sentadilla = new Ejercicio(10, "Sentadilla", "P");
        plan = plan(PLAN_ID, JUGADOR_ID, true, "2026-12-01T10:00:00Z");
        inactivo = plan(PLAN_INACTIVO_ID, JUGADOR_ID, false, "2026-11-01T10:00:00Z");
        PlanAsignado ajeno = plan(PLAN_AJENO_ID, OTRO_JUGADOR_ID, true, "2026-12-01T10:00:00Z");

        when(planes.findByJugadorIdAndActivoTrue(JUGADOR_ID)).thenReturn(Optional.of(plan));
        when(planes.findByJugadorIdAndActivoTrue(OTRO_JUGADOR_ID)).thenReturn(Optional.empty());
        when(planes.findById(anyInt())).thenReturn(Optional.empty());
        when(planes.findById(PLAN_ID)).thenReturn(Optional.of(plan));
        when(planes.findById(PLAN_INACTIVO_ID)).thenReturn(Optional.of(inactivo));
        when(planes.findById(PLAN_AJENO_ID)).thenReturn(Optional.of(ajeno));
        when(planes.findByJugadorIdOrderByAsignadoEnDescIdDesc(JUGADOR_ID)).thenReturn(List.of(plan, inactivo));
        // RM de 100 el 1/12 y de 120 el 12/12: el día pasado (8/12) usa 100;
        // el futuro (22/12), 120.
        when(registrosRM.findByJugadorId(JUGADOR_ID)).thenReturn(List.of(
                rm(1, 100, LocalDate.of(2026, 12, 1)),
                rm(2, 120, LocalDate.of(2026, 12, 12))));
        doThrow(new AccesoDenegadoException("No tenés acceso a este jugador"))
                .when(acceso).verificarLectura(otroEntrenador, JUGADOR_ID);
    }

    // Semana 1, día 2 (8/12) y semana 3, día 2 (22/12), cada uno con una
    // serie al 75 % de la sentadilla.
    private PlanAsignado plan(int id, int jugadorId, boolean activo, String asignadoEn) {
        Usuario delJugador = new Usuario("J", "j" + jugadorId + "@test", "hash", Rol.JUGADOR, true);
        ReflectionTestUtils.setField(delJugador, "id", jugadorId);
        PlanAsignado nuevo = new PlanAsignado();
        ReflectionTestUtils.setField(nuevo, "id", id);
        ReflectionTestUtils.setField(nuevo, "jugador", delJugador);
        ReflectionTestUtils.setField(nuevo, "plantillaId", 7);
        ReflectionTestUtils.setField(nuevo, "nombre", "Plan " + id);
        ReflectionTestUtils.setField(nuevo, "fechaInicio", LocalDate.of(2026, 12, 7));
        ReflectionTestUtils.setField(nuevo, "activo", activo);
        ReflectionTestUtils.setField(nuevo, "asignadoEn", Instant.parse(asignadoEn));
        for (int semana = 1; semana <= 3; semana++) {
            LocalDate fecha = LocalDate.of(2026, 12, 7).plusDays((semana - 1) * 7L + 1);
            PlanAsignadoEjercicio delDia = nuevo.agregarSemana(semana).agregarDia(2, null, fecha)
                    .agregarEjercicio(sentadilla, 1, null);
            delDia.agregarSerie(1, TipoCarga.PORCENTAJE_RM, 5, null, null, 75.0, null, sentadilla);
        }
        return nuevo;
    }

    private RegistroRM rm(int id, double peso, LocalDate fecha) {
        RegistroRM registro = new RegistroRM(sentadilla, peso, fecha);
        ReflectionTestUtils.setField(registro, "id", id);
        return registro;
    }

    private static Double kilos(PlanAsignadoResponse respuesta, int semana) {
        return respuesta.semanas().get(semana).dias().get(0).ejercicios().get(0).series().get(0).kilos();
    }

    @Test
    void activoDevuelveElPlanConLosKilosSegunLaFechaDeCadaDia() {
        PlanAsignadoResponse respuesta = service.activo(jugador, JUGADOR_ID);

        verify(acceso).verificarLectura(jugador, JUGADOR_ID);
        assertThat(respuesta.id()).isEqualTo(PLAN_ID);
        assertThat(respuesta.activo()).isTrue();
        assertThat(respuesta.semanas().get(0).dias().get(0).fechaActual()).isEqualTo(LocalDate.of(2026, 12, 8));
        assertThat(kilos(respuesta, 0)).isEqualTo(75.0);
        assertThat(kilos(respuesta, 2)).isEqualTo(90.0);
    }

    // T32: cada día lleva su comentario; uno sin comentario, null.
    @Test
    void cadaDiaLlevaSuComentario() {
        ReflectionTestUtils.setField(plan.getSemanas().get(0).getDias().get(0), "id", 801);
        ReflectionTestUtils.setField(plan.getSemanas().get(1).getDias().get(0), "id", 802);
        ComentarioDia comentario = new ComentarioDia(
                plan.getSemanas().get(0).getDias().get(0), "Me costó la última serie",
                Instant.parse("2026-12-08T22:00:00Z"));
        ReflectionTestUtils.setField(comentario, "id", 70);
        comentario.editar("Me costó la última serie, pero salió", Instant.parse("2026-12-09T10:00:00Z"));
        when(comentarios.findByPlanId(PLAN_ID)).thenReturn(List.of(comentario));

        PlanAsignadoResponse respuesta = service.activo(jugador, JUGADOR_ID);

        PlanAsignadoResponse.Comentario leido = respuesta.semanas().get(0).dias().get(0).comentario();
        assertThat(leido.id()).isEqualTo(70);
        assertThat(leido.texto()).isEqualTo("Me costó la última serie, pero salió");
        assertThat(leido.creadoEn()).isEqualTo(Instant.parse("2026-12-08T22:00:00Z"));
        assertThat(leido.editadoEn()).isEqualTo(Instant.parse("2026-12-09T10:00:00Z"));
        assertThat(respuesta.semanas().get(1).dias().get(0).comentario()).isNull();
    }

    // T86: cada día lleva su estado previo; uno sin estado, null.
    @Test
    void cadaDiaLlevaSuEstado() {
        ReflectionTestUtils.setField(plan.getSemanas().get(0).getDias().get(0), "id", 801);
        ReflectionTestUtils.setField(plan.getSemanas().get(1).getDias().get(0), "id", 802);
        EstadoDia estado = new EstadoDia(
                plan.getSemanas().get(0).getDias().get(0), 4, 2, 1,
                Instant.parse("2026-12-08T12:00:00Z"));
        ReflectionTestUtils.setField(estado, "id", 55);
        estado.editar(5, 1, 2, Instant.parse("2026-12-08T13:00:00Z"));
        when(estados.findByPlanId(PLAN_ID)).thenReturn(List.of(estado));

        PlanAsignadoResponse respuesta = service.activo(jugador, JUGADOR_ID);

        PlanAsignadoResponse.EstadoDia leido = respuesta.semanas().get(0).dias().get(0).estado();
        assertThat(leido.id()).isEqualTo(55);
        assertThat(leido.sueno()).isEqualTo(5);
        assertThat(leido.fatiga()).isEqualTo(1);
        assertThat(leido.dolor()).isEqualTo(2);
        assertThat(leido.creadoEn()).isEqualTo(Instant.parse("2026-12-08T12:00:00Z"));
        assertThat(leido.editadoEn()).isEqualTo(Instant.parse("2026-12-08T13:00:00Z"));
        assertThat(respuesta.semanas().get(1).dias().get(0).estado()).isNull();
    }

    // T149: cada día lleva su sensación; uno sin sensación, null.
    @Test
    void cadaDiaLlevaSuSensacion() {
        ReflectionTestUtils.setField(plan.getSemanas().get(0).getDias().get(0), "id", 801);
        ReflectionTestUtils.setField(plan.getSemanas().get(1).getDias().get(0), "id", 802);
        SensacionDia sensacion = new SensacionDia(
                plan.getSemanas().get(0).getDias().get(0), 4, 4, 3, List.of(ZonaDolor.RODILLA, ZonaDolor.CODO),
                Instant.parse("2026-12-08T12:00:00Z"));
        ReflectionTestUtils.setField(sensacion, "id", 66);
        sensacion.editar(5, 5, 2, List.of(ZonaDolor.HOMBRO), Instant.parse("2026-12-08T13:00:00Z"));
        when(sensaciones.findByPlanId(PLAN_ID)).thenReturn(List.of(sensacion));

        PlanAsignadoResponse respuesta = service.activo(jugador, JUGADOR_ID);

        PlanAsignadoResponse.SensacionDia leida = respuesta.semanas().get(0).dias().get(0).sensacion();
        assertThat(leida.id()).isEqualTo(66);
        assertThat(leida.cansancio()).isEqualTo(5);
        assertThat(leida.esfuerzo()).isEqualTo(5);
        assertThat(leida.dolor()).isEqualTo(2);
        assertThat(leida.zonas()).containsExactly(ZonaDolor.HOMBRO);
        assertThat(leida.creadoEn()).isEqualTo(Instant.parse("2026-12-08T12:00:00Z"));
        assertThat(leida.editadoEn()).isEqualTo(Instant.parse("2026-12-08T13:00:00Z"));
        assertThat(leida.leidoEn()).isNull();
        assertThat(respuesta.semanas().get(1).dias().get(0).sensacion()).isNull();
    }

    // T129: el primer ejercicio del circuito lleva su resultadoCircuito.
    @Test
    void cadaCircuitoLlevaSuResultado() {
        PlanAsignadoEjercicio cabeza = plan.getSemanas().get(0).getDias().get(0).getEjercicios().get(0);
        cabeza.configurarCircuito(true, 4);
        ReflectionTestUtils.setField(cabeza, "id", 901);
        ResultadoCircuito rc = new ResultadoCircuito(
                cabeza, plan.getJugador(), LocalDate.of(2026, 12, 8), Instant.parse("2026-12-08T15:00:00Z"));
        ReflectionTestUtils.setField(rc, "id", 33);
        rc.cargar(4, 720, List.of(170, 180, 185, 185));
        when(resultadosCircuito.findByPlanId(PLAN_ID)).thenReturn(List.of(rc));

        PlanAsignadoResponse respuesta = service.activo(jugador, JUGADOR_ID);

        PlanAsignadoResponse.Ejercicio ejercicio = respuesta.semanas().get(0).dias().get(0).ejercicios().get(0);
        assertThat(ejercicio.resultadoCircuito()).isEqualTo(new PlanAsignadoResponse.ResultadoCircuito(
                33, LocalDate.of(2026, 12, 8), Instant.parse("2026-12-08T15:00:00Z"),
                4, 720, List.of(170, 180, 185, 185)));
        assertThat(ejercicio.series().get(0).hecha()).isTrue();
        assertThat(respuesta.semanas().get(1).dias().get(0).ejercicios().get(0).resultadoCircuito()).isNull();
    }

    // "Hoy" sale del Clock: a las 23:30 del 8/12 en Buenos Aires, en UTC ya es
    // el 9. El día del 8/12 es hoy y usa el RM actual (120: 90 kg); con UTC
    // sería pasado y usaría el de 100 (75 kg).
    @Test
    void hoySaleDelRelojConfigurado() {
        Clock tarde = Clock.fixed(Instant.parse("2026-12-09T02:30:00Z"), ZONA);
        service = new PlanAsignadoService(
                planes, registrosRM, resultados, resultadosCircuito, comentarios, estados, sensaciones, acceso, tarde);

        PlanAsignadoResponse respuesta = service.activo(jugador, JUGADOR_ID);

        assertThat(kilos(respuesta, 0)).isEqualTo(90.0);
    }

    @Test
    void sinPlanActivoDa404() {
        assertThatThrownBy(() -> service.activo(new UsuarioAutenticado(OTRO_JUGADOR_ID, Rol.JUGADOR), OTRO_JUGADOR_ID))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void listarDevuelveTodosSusPlanesConSuEstado() {
        List<PlanAsignadoListaResponse> lista = service.listar(jugador, JUGADOR_ID);

        verify(acceso).verificarLectura(jugador, JUGADOR_ID);
        assertThat(lista).extracting(PlanAsignadoListaResponse::id).containsExactly(PLAN_ID, PLAN_INACTIVO_ID);
        assertThat(lista).extracting(PlanAsignadoListaResponse::activo).containsExactly(true, false);
        assertThat(lista.get(0).semanas()).isEqualTo(3);
        assertThat(lista.get(0).plantillaId()).isEqualTo(7);
    }

    @Test
    void obtenerLeeUnPlanInactivoDelJugador() {
        PlanAsignadoResponse respuesta = service.obtener(jugador, JUGADOR_ID, PLAN_INACTIVO_ID);

        verify(acceso).verificarLectura(jugador, JUGADOR_ID);
        assertThat(respuesta.id()).isEqualTo(PLAN_INACTIVO_ID);
        assertThat(respuesta.activo()).isFalse();
    }

    @Test
    void unPlanDeOtroJugadorOInexistenteDa404() {
        assertThatThrownBy(() -> service.obtener(jugador, JUGADOR_ID, PLAN_AJENO_ID))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.obtener(jugador, JUGADOR_ID, 999))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void sinAccesoDa403SinLeerPlanes() {
        assertThatThrownBy(() -> service.activo(otroEntrenador, JUGADOR_ID))
                .isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> service.listar(otroEntrenador, JUGADOR_ID))
                .isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> service.obtener(otroEntrenador, JUGADOR_ID, PLAN_ID))
                .isInstanceOf(AccesoDenegadoException.class);

        verify(planes, never()).findByJugadorIdAndActivoTrue(anyInt());
        verify(planes, never()).findByJugadorIdOrderByAsignadoEnDescIdDesc(anyInt());
        verify(planes, never()).findById(anyInt());
    }
}
