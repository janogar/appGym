package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;

import com.entrenamiento.app_entrenamiento.model.EventoAuditoria;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.Plantilla;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.AvisoRepository;
import com.entrenamiento.app_entrenamiento.repository.CodigoInvitacionRepository;
import com.entrenamiento.app_entrenamiento.repository.EventoAuditoriaRepository;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository;
import com.entrenamiento.app_entrenamiento.repository.PlantillaRepository;
import com.entrenamiento.app_entrenamiento.repository.RefreshTokenRepository;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoCircuitoRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSeriePlanRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;

// Borrado programado y retención (decisión 84) con un Clock fijo: límites de 1
// y 2 años, qué se borra de cada rol, el entrenador con jugadores, la
// anonimización, BORRADO_CUENTA y una cuenta que falla sin frenar a las demás.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BorradoProgramadoServiceTest {

    private static final int ENTRENADOR_ID = 2;
    private static final int JUGADOR_ID = 10;
    private static final int OTRO_JUGADOR_ID = 11;
    // 04:00 en Buenos Aires.
    private static final Instant AHORA = Instant.parse("2026-11-28T07:00:00Z");
    private static final Instant HACE_UN_ANIO = Instant.parse("2025-11-28T07:00:00Z");
    private static final Instant HACE_DOS_ANIOS = Instant.parse("2024-11-28T07:00:00Z");
    private static final Instant HACE_90_DIAS = Instant.parse("2026-08-30T07:00:00Z");

    @Mock private UsuarioRepository usuarioRepository;
    @Mock private PlanAsignadoRepository planAsignadoRepository;
    @Mock private ResultadoSeriePlanRepository resultadoSeriePlanRepository;
    @Mock private ResultadoCircuitoRepository resultadoCircuitoRepository;
    @Mock private RegistroRMRepository registroRMRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private CodigoInvitacionRepository codigoInvitacionRepository;
    @Mock private PlantillaRepository plantillaRepository;
    @Mock private EventoAuditoriaRepository eventoAuditoriaRepository;
    @Mock private AvisoRepository avisoRepository;
    @Mock private AuditoriaService auditoriaService;
    @Mock private ClipTecnicaService clipTecnicaService;
    @Mock private PlatformTransactionManager transactionManager;

    private BorradoProgramadoService service;

    private Usuario entrenador;
    private Usuario jugador;
    private Usuario otroJugador;

    private static Usuario usuario(int id, Rol rol) {
        Usuario usuario = new Usuario("u" + id, "u" + id + "@test", "hash", rol, false);
        ReflectionTestUtils.setField(usuario, "id", id);
        return usuario;
    }

    @BeforeEach
    void preparar() {
        service = new BorradoProgramadoService(usuarioRepository, planAsignadoRepository,
                resultadoSeriePlanRepository, resultadoCircuitoRepository, registroRMRepository, refreshTokenRepository,
                codigoInvitacionRepository, plantillaRepository, eventoAuditoriaRepository, avisoRepository,
                auditoriaService, clipTecnicaService, transactionManager,
                Clock.fixed(AHORA, ZoneId.of("America/Argentina/Buenos_Aires")));
        entrenador = usuario(ENTRENADOR_ID, Rol.ENTRENADOR);
        jugador = usuario(JUGADOR_ID, Rol.JUGADOR);
        otroJugador = usuario(OTRO_JUGADOR_ID, Rol.JUGADOR);
        cuentas(Rol.ENTRENADOR);
        cuentas(Rol.JUGADOR);
    }

    private void cuentas(Rol rol, Usuario... usuarios) {
        when(usuarioRepository.findByRolAndActivoFalseAndFechaDesactivacionBeforeOrderByIdAsc(rol, HACE_UN_ANIO))
                .thenReturn(List.of(usuarios));
    }

    private void verificarBorrada(int id, Rol rol) {
        verify(refreshTokenRepository).borrarDelUsuario(id);
        verify(avisoRepository).borrarDelUsuario(id);
        verify(eventoAuditoriaRepository).anonimizarActor(id);
        verify(eventoAuditoriaRepository).anonimizarAfectado(id);
        verify(usuarioRepository).deleteById(id);
        verify(auditoriaService).registrar(TipoEventoAuditoria.BORRADO_CUENTA, null, null, "Rol: " + rol.name());
    }

    // ---------- Límites ----------

    @Test
    void buscaLasCuentasDeHaceUnAnioYBorraLosEventosDeHaceDosEntrenadoresPrimero() {
        service.ejecutar();

        InOrder orden = inOrder(usuarioRepository, eventoAuditoriaRepository);
        orden.verify(usuarioRepository)
                .findByRolAndActivoFalseAndFechaDesactivacionBeforeOrderByIdAsc(Rol.ENTRENADOR, HACE_UN_ANIO);
        orden.verify(usuarioRepository)
                .findByRolAndActivoFalseAndFechaDesactivacionBeforeOrderByIdAsc(Rol.JUGADOR, HACE_UN_ANIO);
        orden.verify(eventoAuditoriaRepository).borrarAnterioresA(HACE_DOS_ANIOS);
        verify(avisoRepository).borrarAnterioresA(HACE_90_DIAS);
        verify(usuarioRepository, never()).deleteById(anyInt());
        verify(auditoriaService, never()).registrar(any(), any(), any(), any());
    }

    // ---------- Jugador ----------

    @Test
    void unJugadorSeBorraConSusPlanesResultadosRMCodigoYTokens() {
        cuentas(Rol.JUGADOR, jugador);
        List<PlanAsignado> planes = List.of(new PlanAsignado());
        when(planAsignadoRepository.findByJugadorIdOrderByAsignadoEnDescIdDesc(JUGADOR_ID)).thenReturn(planes);

        service.ejecutar();

        InOrder orden = inOrder(resultadoSeriePlanRepository, resultadoCircuitoRepository, planAsignadoRepository,
                usuarioRepository, auditoriaService);
        orden.verify(resultadoSeriePlanRepository).borrarDelJugador(JUGADOR_ID);
        orden.verify(resultadoCircuitoRepository).borrarDelJugador(JUGADOR_ID);
        orden.verify(planAsignadoRepository).deleteAll(planes);
        orden.verify(usuarioRepository).deleteById(JUGADOR_ID);
        orden.verify(auditoriaService).registrar(TipoEventoAuditoria.BORRADO_CUENTA, null, null, "Rol: JUGADOR");
        verify(registroRMRepository).borrarDelJugador(JUGADOR_ID);
        verify(codigoInvitacionRepository).borrarUsadoPor(JUGADOR_ID);
        verificarBorrada(JUGADOR_ID, Rol.JUGADOR);
        verify(plantillaRepository, never()).deleteAll(any());
        verify(codigoInvitacionRepository, never()).borrarDelEntrenador(anyInt());
    }

    // ---------- Entrenador ----------

    @Test
    void unEntrenadorSinJugadoresSeBorraConPlantillasCodigosYTokensYLasReasignacionesPierdenLosNombres() {
        cuentas(Rol.ENTRENADOR, entrenador);
        List<Plantilla> plantillas = List.of(new Plantilla());
        when(plantillaRepository.findByEntrenadorIdOrderByCreadaEnDescIdDesc(ENTRENADOR_ID)).thenReturn(plantillas);
        EventoAuditoria reasignacion = new EventoAuditoria(TipoEventoAuditoria.REASIGNACION_JUGADOR, null, null,
                AHORA, "De entrenador 2 (Ana Pérez) a entrenador 3 (Luis)");
        when(eventoAuditoriaRepository.findByTipoAndDetalleContaining(
                TipoEventoAuditoria.REASIGNACION_JUGADOR, "entrenador 2 (")).thenReturn(List.of(reasignacion));

        service.ejecutar();

        verify(plantillaRepository).deleteAll(plantillas);
        verify(codigoInvitacionRepository).borrarDelEntrenador(ENTRENADOR_ID);
        assertThat(reasignacion.getDetalle()).isEqualTo("De entrenador 2 a entrenador 3");
        verificarBorrada(ENTRENADOR_ID, Rol.ENTRENADOR);
        verify(resultadoSeriePlanRepository, never()).borrarDelJugador(anyInt());
        verify(resultadoCircuitoRepository, never()).borrarDelJugador(anyInt());
        verify(registroRMRepository, never()).borrarDelJugador(anyInt());
    }

    @Test
    void unEntrenadorConJugadoresNoSeToca() {
        cuentas(Rol.ENTRENADOR, entrenador);
        when(usuarioRepository.existsByRolAndEntrenadorId(Rol.JUGADOR, ENTRENADOR_ID)).thenReturn(true);

        service.ejecutar();

        verify(plantillaRepository, never()).deleteAll(any());
        verify(codigoInvitacionRepository, never()).borrarDelEntrenador(anyInt());
        verify(refreshTokenRepository, never()).borrarDelUsuario(anyInt());
        verify(avisoRepository, never()).borrarDelUsuario(anyInt());
        verify(eventoAuditoriaRepository, never()).anonimizarActor(anyInt());
        verify(eventoAuditoriaRepository, never()).anonimizarAfectado(anyInt());
        verify(usuarioRepository, never()).deleteById(anyInt());
        verify(auditoriaService, never()).registrar(any(), any(), any(), any());
        verify(eventoAuditoriaRepository).borrarAnterioresA(HACE_DOS_ANIOS);
    }

    // ---------- Una transacción por cuenta ----------

    @Test
    void unaCuentaQueFallaNoFrenaALasDemasNiALaRetencion() {
        cuentas(Rol.JUGADOR, jugador, otroJugador);
        when(resultadoSeriePlanRepository.borrarDelJugador(JUGADOR_ID)).thenThrow(new IllegalStateException("falla"));

        service.ejecutar();

        verify(transactionManager).rollback(any());
        verify(usuarioRepository, never()).deleteById(JUGADOR_ID);
        verify(auditoriaService, times(1)).registrar(eq(TipoEventoAuditoria.BORRADO_CUENTA), any(), any(), any());
        verificarBorrada(OTRO_JUGADOR_ID, Rol.JUGADOR);
        verify(eventoAuditoriaRepository).borrarAnterioresA(HACE_DOS_ANIOS);
    }

    // ---------- Detalle de la reasignación ----------

    @Test
    void sinNombresDejaSoloLosIdsDeLosEntrenadores() {
        assertThat(BorradoProgramadoService.sinNombres("De entrenador 2 (Ana Pérez) a entrenador 13 (Luis)"))
                .isEqualTo("De entrenador 2 a entrenador 13");
        assertThat(BorradoProgramadoService.sinNombres("De sin entrenador a entrenador 3 (Luis)"))
                .isEqualTo("De sin entrenador a entrenador 3");
        assertThat(BorradoProgramadoService.sinNombres("De entrenador 2 (Ana) a entrenador 3 (Nombre cort"))
                .isEqualTo("De entrenador 2 a entrenador 3");
        assertThat(BorradoProgramadoService.sinNombres("De entrenador 2 a entrenador 3"))
                .isEqualTo("De entrenador 2 a entrenador 3");
    }
}
