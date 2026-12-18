package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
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
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import com.entrenamiento.app_entrenamiento.dto.AvisoResponse;
import com.entrenamiento.app_entrenamiento.model.Aviso;
import com.entrenamiento.app_entrenamiento.model.ClipTecnica;
import com.entrenamiento.app_entrenamiento.model.ComentarioDia;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSerie;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.SensacionDia;
import com.entrenamiento.app_entrenamiento.model.TipoAviso;
import com.entrenamiento.app_entrenamiento.model.TipoCarga;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.model.ZonaDolor;
import com.entrenamiento.app_entrenamiento.repository.AvisoRepository;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository.ResumenDiaSemana;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AvisoServiceTest {

    private static final int ENTRENADOR_ID = 1;
    private static final int JUGADOR_ID = 20;
    private static final int PLAN_ID = 50;
    private static final int DIA_ID = 401;
    private static final int CLIP_ID = 700;

    private static final Instant AHORA = Instant.parse("2026-12-01T12:00:00Z");
    private static final Clock RELOJ = Clock.fixed(AHORA, ZoneId.of("America/Argentina/Buenos_Aires"));
    private static final LocalDate HOY = LocalDate.of(2026, 12, 1);

    @Mock
    private AvisoRepository avisos;

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private PlanAsignadoRepository planes;

    @Mock
    private ApplicationEventPublisher publicador;

    private AvisoService service;

    private Usuario entrenador;
    private Usuario jugador;
    private Ejercicio sentadilla;
    private PlanAsignado plan;
    private PlanAsignadoDia dia;
    private PlanAsignadoSerie serie;

    @BeforeEach
    void preparar() {
        service = new AvisoService(avisos, usuarios, planes, RELOJ, publicador);
        entrenador = usuario(ENTRENADOR_ID, Rol.ENTRENADOR);
        jugador = usuario(JUGADOR_ID, Rol.JUGADOR);
        jugador.setEntrenador(entrenador);
        sentadilla = new Ejercicio(10, "Sentadilla", "P");
        plan = new PlanAsignado();
        ReflectionTestUtils.setField(plan, "id", PLAN_ID);
        ReflectionTestUtils.setField(plan, "jugador", jugador);
        ReflectionTestUtils.setField(plan, "fechaInicio", HOY);
        dia = plan.agregarSemana(1).agregarDia(1, null, HOY);
        ReflectionTestUtils.setField(dia, "id", DIA_ID);
        serie = dia.agregarEjercicio(sentadilla, 1, null)
                .agregarSerie(1, TipoCarga.PORCENTAJE_RM, 5, null, null, 75.0, null, sentadilla);
        when(usuarios.findById(JUGADOR_ID)).thenReturn(Optional.of(jugador));
        when(avisos.save(any(Aviso.class))).thenAnswer(i -> i.getArgument(0));
    }

    private static Usuario usuario(int id, Rol rol) {
        Usuario usuario = new Usuario("U" + id, "u" + id + "@test", "hash", rol, true);
        ReflectionTestUtils.setField(usuario, "apellido", "A" + id);
        ReflectionTestUtils.setField(usuario, "id", id);
        return usuario;
    }

    private Aviso guardado() {
        ArgumentCaptor<Aviso> captor = ArgumentCaptor.forClass(Aviso.class);
        verify(avisos).save(captor.capture());
        return captor.getValue();
    }

    private ClipTecnica clip(PlanAsignadoSerie deLaSerie) {
        ClipTecnica clip = new ClipTecnica(deLaSerie, sentadilla, HOY, "5 reps", jugador, "abc", 20, 1000L, AHORA);
        ReflectionTestUtils.setField(clip, "id", CLIP_ID);
        return clip;
    }

    private void resumen(long planificadas, long hechas) {
        when(planes.resumenDiasSemana(List.of(JUGADOR_ID), HOY, HOY)).thenReturn(List.of(
                new ResumenDiaSemana(JUGADOR_ID, DIA_ID + 1, HOY, 9, 9),
                new ResumenDiaSemana(JUGADOR_ID, DIA_ID, HOY, planificadas, hechas)));
    }

    // ---------- Eventos para el push (T144) ----------

    @Test
    void cadaAvisoGuardadoPublicaUnEventoConLosDatosDelAviso() {
        ReflectionTestUtils.setField(sentadilla, "id", 10);
        when(avisos.save(any(Aviso.class))).thenAnswer(i -> {
            Aviso aviso = i.getArgument(0);
            ReflectionTestUtils.setField(aviso, "id", 77);
            return aviso;
        });

        service.rmNuevo(jugador, sentadilla);

        ArgumentCaptor<AvisoGuardado> captor = ArgumentCaptor.forClass(AvisoGuardado.class);
        verify(publicador).publishEvent(captor.capture());
        AvisoGuardado evento = captor.getValue();
        assertThat(evento.avisoId()).isEqualTo(77);
        assertThat(evento.destinatarioId()).isEqualTo(ENTRENADOR_ID);
        assertThat(evento.tipo()).isEqualTo(TipoAviso.RM_NUEVO);
        assertThat(evento.jugadorId()).isEqualTo(JUGADOR_ID);
        assertThat(evento.jugadorNombre()).isEqualTo("U20 A20");
        assertThat(evento.ejercicioId()).isEqualTo(10);
        assertThat(evento.ejercicioNombre()).isEqualTo("Sentadilla");
    }

    @Test
    void planAsignadoPublicaUnEventoParaElJugador() {
        service.planAsignado(plan);

        ArgumentCaptor<AvisoGuardado> captor = ArgumentCaptor.forClass(AvisoGuardado.class);
        verify(publicador).publishEvent(captor.capture());
        assertThat(captor.getValue().tipo()).isEqualTo(TipoAviso.PLAN_ASIGNADO);
        assertThat(captor.getValue().destinatarioId()).isEqualTo(JUGADOR_ID);
        assertThat(captor.getValue().planId()).isEqualTo(PLAN_ID);
    }

    @Test
    void unaVezPorDiaPublicaSoloSiElInsertDevuelve1() {
        when(avisos.insertarUnaVezPorDia(ENTRENADOR_ID, JUGADOR_ID, "DIA_TERMINADO", PLAN_ID, DIA_ID, AHORA))
                .thenReturn(1);
        when(avisos.idPorTipoYDia(TipoAviso.DIA_TERMINADO, DIA_ID)).thenReturn(Optional.of(88));

        service.diaTerminado(dia);

        ArgumentCaptor<AvisoGuardado> captor = ArgumentCaptor.forClass(AvisoGuardado.class);
        verify(publicador).publishEvent(captor.capture());
        assertThat(captor.getValue().avisoId()).isEqualTo(88);
        assertThat(captor.getValue().tipo()).isEqualTo(TipoAviso.DIA_TERMINADO);
        assertThat(captor.getValue().destinatarioId()).isEqualTo(ENTRENADOR_ID);
        assertThat(captor.getValue().diaId()).isEqualTo(DIA_ID);
    }

    @Test
    void unaVezPorDiaNoPublicaSiElDiaYaTeniaElAviso() {
        when(avisos.insertarUnaVezPorDia(anyInt(), anyInt(), anyString(), anyInt(), anyInt(), any()))
                .thenReturn(0);

        service.diaTerminado(dia);

        verify(publicador, never()).publishEvent(any(Object.class));
    }

    @Test
    void dolorAltoInsertaUnaVezPorDiaYPublicaElDetalleConLasZonas() {
        when(avisos.insertarUnaVezPorDia(ENTRENADOR_ID, JUGADOR_ID, "DOLOR_ALTO", PLAN_ID, DIA_ID, AHORA))
                .thenReturn(1);
        when(avisos.idPorTipoYDia(TipoAviso.DOLOR_ALTO, DIA_ID)).thenReturn(Optional.of(89));

        service.dolorAlto(new SensacionDia(dia, 3, 8, 4, List.of(ZonaDolor.RODILLA, ZonaDolor.ESPALDA_ALTA), AHORA));

        ArgumentCaptor<AvisoGuardado> captor = ArgumentCaptor.forClass(AvisoGuardado.class);
        verify(publicador).publishEvent(captor.capture());
        assertThat(captor.getValue().avisoId()).isEqualTo(89);
        assertThat(captor.getValue().tipo()).isEqualTo(TipoAviso.DOLOR_ALTO);
        assertThat(captor.getValue().destinatarioId()).isEqualTo(ENTRENADOR_ID);
        assertThat(captor.getValue().detalle()).isEqualTo("dolor 4 (espalda alta, rodilla)");
    }

    @Test
    void dolorAltoSinZonasSoloLlevaElDolorYSiElDiaYaTeniaElAvisoNoPublica() {
        when(avisos.insertarUnaVezPorDia(ENTRENADOR_ID, JUGADOR_ID, "DOLOR_ALTO", PLAN_ID, DIA_ID, AHORA))
                .thenReturn(1);
        when(avisos.idPorTipoYDia(TipoAviso.DOLOR_ALTO, DIA_ID)).thenReturn(Optional.of(89));

        service.dolorAlto(new SensacionDia(dia, 3, 8, 5, List.of(), AHORA));

        ArgumentCaptor<AvisoGuardado> captor = ArgumentCaptor.forClass(AvisoGuardado.class);
        verify(publicador).publishEvent(captor.capture());
        assertThat(captor.getValue().detalle()).isEqualTo("dolor 5");

        when(avisos.insertarUnaVezPorDia(ENTRENADOR_ID, JUGADOR_ID, "DOLOR_ALTO", PLAN_ID, DIA_ID, AHORA))
                .thenReturn(0);
        service.dolorAlto(new SensacionDia(dia, 3, 8, 5, List.of(), AHORA));
        verify(publicador, times(1)).publishEvent(any(Object.class));
    }

    // ---------- Tipos ----------

    @Test
    void rmNuevoVaAlEntrenadorConElEjercicio() {
        service.rmNuevo(jugador, sentadilla);

        Aviso aviso = guardado();
        assertThat(aviso.getTipo()).isEqualTo(TipoAviso.RM_NUEVO);
        assertThat(aviso.getDestinatarioId()).isEqualTo(ENTRENADOR_ID);
        assertThat(aviso.getJugador()).isSameAs(jugador);
        assertThat(aviso.getEjercicio()).isSameAs(sentadilla);
        assertThat(aviso.getCreadoEn()).isEqualTo(AHORA);
        assertThat(aviso.getLeidoEn()).isNull();
    }

    @Test
    void clipSubidoVaAlEntrenadorConClipEjercicioDiaYPlan() {
        service.clipSubido(clip(serie));

        Aviso aviso = guardado();
        assertThat(aviso.getTipo()).isEqualTo(TipoAviso.CLIP_SUBIDO);
        assertThat(aviso.getDestinatarioId()).isEqualTo(ENTRENADOR_ID);
        assertThat(aviso.getJugador()).isSameAs(jugador);
        assertThat(aviso.getClipId()).isEqualTo(CLIP_ID);
        assertThat(aviso.getEjercicio()).isSameAs(sentadilla);
        assertThat(aviso.getDiaId()).isEqualTo(DIA_ID);
        assertThat(aviso.getPlanId()).isEqualTo(PLAN_ID);
    }

    @Test
    void clipSinSerieNoLlevaDiaNiPlan() {
        service.clipSubido(clip(null));

        Aviso aviso = guardado();
        assertThat(aviso.getClipId()).isEqualTo(CLIP_ID);
        assertThat(aviso.getDiaId()).isNull();
        assertThat(aviso.getPlanId()).isNull();
    }

    @Test
    void comentarioDelDiaVaAlEntrenadorConPlanYDia() {
        service.comentarioDia(new ComentarioDia(dia, "Bien", AHORA));

        Aviso aviso = guardado();
        assertThat(aviso.getTipo()).isEqualTo(TipoAviso.COMENTARIO);
        assertThat(aviso.getDestinatarioId()).isEqualTo(ENTRENADOR_ID);
        assertThat(aviso.getJugador()).isSameAs(jugador);
        assertThat(aviso.getPlanId()).isEqualTo(PLAN_ID);
        assertThat(aviso.getDiaId()).isEqualTo(DIA_ID);
    }

    @Test
    void clipComentadoVaAlJugador() {
        service.clipComentado(clip(serie));

        Aviso aviso = guardado();
        assertThat(aviso.getTipo()).isEqualTo(TipoAviso.CLIP_COMENTADO);
        assertThat(aviso.getDestinatarioId()).isEqualTo(JUGADOR_ID);
        assertThat(aviso.getJugador()).isSameAs(jugador);
        assertThat(aviso.getClipId()).isEqualTo(CLIP_ID);
        assertThat(aviso.getEjercicio()).isSameAs(sentadilla);
        assertThat(aviso.getDiaId()).isEqualTo(DIA_ID);
        assertThat(aviso.getPlanId()).isEqualTo(PLAN_ID);
    }

    @Test
    void clipComentadoLlegaAlJugadorAunqueNoTengaEntrenador() {
        jugador.setEntrenador(null);

        service.clipComentado(clip(serie));

        assertThat(guardado().getDestinatarioId()).isEqualTo(JUGADOR_ID);
    }

    @Test
    void planAsignadoVaAlJugadorConElPlan() {
        service.planAsignado(plan);

        Aviso aviso = guardado();
        assertThat(aviso.getTipo()).isEqualTo(TipoAviso.PLAN_ASIGNADO);
        assertThat(aviso.getDestinatarioId()).isEqualTo(JUGADOR_ID);
        assertThat(aviso.getJugador()).isSameAs(jugador);
        assertThat(aviso.getPlanId()).isEqualTo(PLAN_ID);
        assertThat(aviso.getDiaId()).isNull();
    }

    @Test
    void diaTerminadoInsertaUnaVezPorDiaParaElEntrenador() {
        service.diaTerminado(dia);

        verify(avisos).insertarUnaVezPorDia(ENTRENADOR_ID, JUGADOR_ID, "DIA_TERMINADO", PLAN_ID, DIA_ID, AHORA);
        verify(avisos, never()).save(any());
    }

    // ---------- Resultado cargado ----------

    @Test
    void resultadoCargadoInsertaEmpezadoYSoloAgregaTerminadoConElDiaCompleto() {
        resumen(3, 2);

        service.resultadoCargado(dia);

        verify(avisos).insertarUnaVezPorDia(ENTRENADOR_ID, JUGADOR_ID, "ENTRENAMIENTO_EMPEZADO", PLAN_ID,
                DIA_ID, AHORA);
        verify(avisos, never()).insertarUnaVezPorDia(anyInt(), anyInt(), eq("DIA_TERMINADO"), anyInt(), anyInt(), any());
    }

    @Test
    void resultadoCargadoConElDiaCompletoAgregaTerminado() {
        resumen(3, 3);

        service.resultadoCargado(dia);

        verify(avisos).insertarUnaVezPorDia(ENTRENADOR_ID, JUGADOR_ID, "ENTRENAMIENTO_EMPEZADO", PLAN_ID,
                DIA_ID, AHORA);
        verify(avisos).insertarUnaVezPorDia(ENTRENADOR_ID, JUGADOR_ID, "DIA_TERMINADO", PLAN_ID, DIA_ID, AHORA);
    }

    @Test
    void unDiaSinSeriesPlanificadasNoSeCompleta() {
        resumen(0, 0);

        service.resultadoCargado(dia);

        verify(avisos, never()).insertarUnaVezPorDia(anyInt(), anyInt(), eq("DIA_TERMINADO"), anyInt(), anyInt(), any());
    }

    // ---------- Sin entrenador ----------

    @Test
    void unJugadorSinEntrenadorNoGuardaNada() {
        jugador.setEntrenador(null);
        resumen(1, 1);

        service.resultadoCargado(dia);
        service.diaTerminado(dia);
        service.rmNuevo(jugador, sentadilla);
        service.clipSubido(clip(serie));
        service.comentarioDia(new ComentarioDia(dia, "Bien", AHORA));

        verify(avisos, never()).save(any());
        verify(avisos, never()).insertarUnaVezPorDia(anyInt(), anyInt(), anyString(), anyInt(), anyInt(), any());
    }

    // ---------- Lectura y leído ----------

    @Test
    void listarDevuelveLosAvisosDelAutenticadoConElNombreDelJugadorYElEjercicio() {
        Aviso aviso = new Aviso(ENTRENADOR_ID, jugador, TipoAviso.RM_NUEVO, null, null, null, sentadilla, AHORA);
        ReflectionTestUtils.setField(aviso, "id", 5);
        when(avisos.findByDestinatarioIdOrderByCreadoEnDescIdDesc(ENTRENADOR_ID)).thenReturn(List.of(aviso));

        List<AvisoResponse> respuesta = service.listar(new UsuarioAutenticado(ENTRENADOR_ID, Rol.ENTRENADOR));

        assertThat(respuesta).singleElement().satisfies(r -> {
            assertThat(r.id()).isEqualTo(5);
            assertThat(r.tipo()).isEqualTo(TipoAviso.RM_NUEVO);
            assertThat(r.jugadorId()).isEqualTo(JUGADOR_ID);
            assertThat(r.jugadorNombre()).isEqualTo("U20 A20");
            assertThat(r.ejercicioId()).isEqualTo(10);
            assertThat(r.ejercicioNombre()).isEqualTo("Sentadilla");
            assertThat(r.planId()).isNull();
            assertThat(r.creadoEn()).isEqualTo(AHORA);
            assertThat(r.leidoEn()).isNull();
        });
    }

    @Test
    void jugadorSinApellidoSeMuestraSoloConElNombreEnElEventoYEnLaLista() {
        ReflectionTestUtils.setField(jugador, "apellido", null);
        Aviso aviso = new Aviso(ENTRENADOR_ID, jugador, TipoAviso.RM_NUEVO, null, null, null, sentadilla, AHORA);
        when(avisos.findByDestinatarioIdOrderByCreadoEnDescIdDesc(ENTRENADOR_ID)).thenReturn(List.of(aviso));

        List<AvisoResponse> respuesta = service.listar(new UsuarioAutenticado(ENTRENADOR_ID, Rol.ENTRENADOR));
        service.rmNuevo(jugador, sentadilla);

        assertThat(respuesta).singleElement().satisfies(r -> assertThat(r.jugadorNombre()).isEqualTo("U20"));
        ArgumentCaptor<AvisoGuardado> captor = ArgumentCaptor.forClass(AvisoGuardado.class);
        verify(publicador).publishEvent(captor.capture());
        assertThat(captor.getValue().jugadorNombre()).isEqualTo("U20");
    }

    @Test
    void marcarLeidoEsIdempotenteYConservaLaPrimeraFecha() {
        Aviso aviso = new Aviso(ENTRENADOR_ID, jugador, TipoAviso.RM_NUEVO, null, null, null, sentadilla,
                AHORA.minusSeconds(60));
        ReflectionTestUtils.setField(aviso, "id", 5);
        when(avisos.findById(5)).thenReturn(Optional.of(aviso));
        UsuarioAutenticado destinatario = new UsuarioAutenticado(ENTRENADOR_ID, Rol.ENTRENADOR);

        assertThat(service.marcarLeido(destinatario, 5).leidoEn()).isEqualTo(AHORA);
        ReflectionTestUtils.setField(aviso, "leidoEn", AHORA.minusSeconds(10));
        assertThat(service.marcarLeido(destinatario, 5).leidoEn()).isEqualTo(AHORA.minusSeconds(10));
    }

    @Test
    void marcarLeidoDeOtroUsuarioDa403YUnoInexistenteDa404() {
        Aviso aviso = new Aviso(ENTRENADOR_ID, jugador, TipoAviso.RM_NUEVO, null, null, null, sentadilla, AHORA);
        when(avisos.findById(5)).thenReturn(Optional.of(aviso));
        when(avisos.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.marcarLeido(new UsuarioAutenticado(JUGADOR_ID, Rol.JUGADOR), 5))
                .isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> service.marcarLeido(new UsuarioAutenticado(3, Rol.ADMIN), 5))
                .isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> service.marcarLeido(new UsuarioAutenticado(ENTRENADOR_ID, Rol.ENTRENADOR), 99))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThat(aviso.getLeidoEn()).isNull();
    }

    @Test
    void marcarTodosLeidosMarcaLosSinLeerDelAutenticadoConLaHoraDelReloj() {
        Aviso uno = new Aviso(ENTRENADOR_ID, jugador, TipoAviso.RM_NUEVO, null, null, null, sentadilla,
                AHORA.minusSeconds(60));
        Aviso otro = new Aviso(ENTRENADOR_ID, jugador, TipoAviso.COMENTARIO, null, null, null, null,
                AHORA.minusSeconds(30));
        when(avisos.findByDestinatarioIdAndLeidoEnIsNull(ENTRENADOR_ID)).thenReturn(List.of(uno, otro));

        service.marcarTodosLeidos(new UsuarioAutenticado(ENTRENADOR_ID, Rol.ENTRENADOR));

        assertThat(uno.getLeidoEn()).isEqualTo(AHORA);
        assertThat(otro.getLeidoEn()).isEqualTo(AHORA);
    }
}
