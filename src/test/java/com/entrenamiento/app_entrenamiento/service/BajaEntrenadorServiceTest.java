package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import com.entrenamiento.app_entrenamiento.dto.EntrenadorDestinoRequest;
import com.entrenamiento.app_entrenamiento.dto.UsuarioResponse;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

// Baja de entrenador y reasignación (decisión 83): solo el ADMIN; idempotencia,
// refresh tokens, códigos pendientes y auditoría.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BajaEntrenadorServiceTest {

    private static final int ADMIN_ID = 1;
    private static final int ENTRENADOR_ID = 2;
    private static final int OTRO_ENTRENADOR_ID = 3;
    private static final int JUGADOR_ID = 10;
    private static final Instant AHORA = Instant.parse("2026-11-28T15:00:00Z");

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private CodigoInvitacionService codigoInvitacionService;

    @Mock
    private AuditoriaService auditoriaService;

    private BajaEntrenadorService service;

    private final UsuarioAutenticado admin = new UsuarioAutenticado(ADMIN_ID, Rol.ADMIN);
    private Usuario entrenador;
    private Usuario otroEntrenador;
    private Usuario jugador;

    private static Usuario usuario(int id, String nombre, Rol rol) {
        Usuario usuario = new Usuario(nombre, nombre + "@test", "hash", rol, true);
        ReflectionTestUtils.setField(usuario, "id", id);
        return usuario;
    }

    @BeforeEach
    void preparar() {
        service = new BajaEntrenadorService(usuarioRepository, refreshTokenService, codigoInvitacionService,
                auditoriaService, Clock.fixed(AHORA, ZoneOffset.UTC));
        entrenador = usuario(ENTRENADOR_ID, "Ana", Rol.ENTRENADOR);
        entrenador.setApellido("Pérez");
        otroEntrenador = usuario(OTRO_ENTRENADOR_ID, "Luis", Rol.ENTRENADOR);
        jugador = usuario(JUGADOR_ID, "Jugador", Rol.JUGADOR);
        jugador.setEntrenador(entrenador);
        when(usuarioRepository.findById(ENTRENADOR_ID)).thenReturn(Optional.of(entrenador));
        when(usuarioRepository.findById(OTRO_ENTRENADOR_ID)).thenReturn(Optional.of(otroEntrenador));
        when(usuarioRepository.findById(JUGADOR_ID)).thenReturn(Optional.of(jugador));
        when(usuarioRepository.findById(ADMIN_ID)).thenReturn(Optional.of(usuario(ADMIN_ID, "Admin", Rol.ADMIN)));
    }

    private void sinCambiosNiEventos() {
        verify(usuarioRepository, never()).save(any());
        verify(refreshTokenService, never()).revocarTodos(anyInt());
        verify(codigoInvitacionService, never()).revocarPendientes(anyInt(), any());
        verify(auditoriaService, never()).registrar(any(), any(), anyInt(), any());
    }

    // ---------- Baja y reactivación ----------

    @Test
    void desactivarSinJugadoresActivosGuardaLaFechaRevocaTokensYCodigosYAudita() {
        UsuarioResponse respuesta = service.desactivar(admin, ENTRENADOR_ID);

        assertThat(respuesta.activo()).isFalse();
        assertThat(respuesta.entrenadorId()).isNull();
        assertThat(entrenador.getFechaDesactivacion()).isEqualTo(AHORA);
        verify(usuarioRepository).save(entrenador);
        verify(refreshTokenService).revocarTodos(ENTRENADOR_ID);
        verify(codigoInvitacionService).revocarPendientes(ENTRENADOR_ID, AHORA);
        verify(auditoriaService).registrar(TipoEventoAuditoria.DESACTIVACION_ENTRENADOR, ADMIN_ID, ENTRENADOR_ID, null);
    }

    @Test
    void conJugadoresActivosDa409SinCambios() {
        when(usuarioRepository.existsByRolAndEntrenadorIdAndActivoTrue(Rol.JUGADOR, ENTRENADOR_ID)).thenReturn(true);

        assertThatThrownBy(() -> service.desactivar(admin, ENTRENADOR_ID)).isInstanceOf(ConflictoException.class);

        assertThat(entrenador.isActivo()).isTrue();
        sinCambiosNiEventos();
    }

    @Test
    void desactivarUnDadoDeBajaNoCambiaNadaNiAudita() {
        entrenador.desactivar(AHORA.minusSeconds(60));

        assertThat(service.desactivar(admin, ENTRENADOR_ID).activo()).isFalse();

        assertThat(entrenador.getFechaDesactivacion()).isEqualTo(AHORA.minusSeconds(60));
        sinCambiosNiEventos();
    }

    @Test
    void reactivarVuelveANullLaFechaYAuditaYRepetirNoCambiaNada() {
        entrenador.desactivar(AHORA.minusSeconds(60));

        assertThat(service.reactivar(admin, ENTRENADOR_ID).activo()).isTrue();
        assertThat(entrenador.getFechaDesactivacion()).isNull();
        verify(usuarioRepository).save(entrenador);
        verify(auditoriaService).registrar(TipoEventoAuditoria.REACTIVACION_ENTRENADOR, ADMIN_ID, ENTRENADOR_ID, null);

        service.reactivar(admin, ENTRENADOR_ID);
        verify(usuarioRepository).save(entrenador);
    }

    @Test
    void unIdInexistenteOQueNoEsDeUnEntrenadorDa404() {
        for (int id : new int[] { 999, JUGADOR_ID, ADMIN_ID }) {
            assertThatThrownBy(() -> service.desactivar(admin, id)).isInstanceOf(RecursoNoEncontradoException.class);
            assertThatThrownBy(() -> service.reactivar(admin, id)).isInstanceOf(RecursoNoEncontradoException.class);
        }
        sinCambiosNiEventos();
    }

    @Test
    void otroRolRecibe403SinCambios() {
        for (Rol rol : new Rol[] { Rol.ENTRENADOR, Rol.JUGADOR }) {
            UsuarioAutenticado otro = new UsuarioAutenticado(ENTRENADOR_ID, rol);
            assertThatThrownBy(() -> service.desactivar(otro, ENTRENADOR_ID))
                    .isInstanceOf(AccesoDenegadoException.class);
            assertThatThrownBy(() -> service.reactivar(otro, ENTRENADOR_ID))
                    .isInstanceOf(AccesoDenegadoException.class);
            assertThatThrownBy(() -> service.reasignar(otro, JUGADOR_ID,
                    new EntrenadorDestinoRequest(OTRO_ENTRENADOR_ID))).isInstanceOf(AccesoDenegadoException.class);
        }
        assertThat(jugador.getEntrenador()).isSameAs(entrenador);
        sinCambiosNiEventos();
    }

    // ---------- Reasignación ----------

    @Test
    void reasignarCambiaElEntrenadorYAuditaConLosDosEntrenadores() {
        UsuarioResponse respuesta = service.reasignar(admin, JUGADOR_ID, new EntrenadorDestinoRequest(OTRO_ENTRENADOR_ID));

        assertThat(respuesta.entrenadorId()).isEqualTo(OTRO_ENTRENADOR_ID);
        assertThat(jugador.getEntrenador()).isSameAs(otroEntrenador);
        verify(usuarioRepository).save(jugador);
        verify(auditoriaService).registrar(TipoEventoAuditoria.REASIGNACION_JUGADOR, ADMIN_ID, JUGADOR_ID,
                "De entrenador 2 (Ana Pérez) a entrenador 3 (Luis)");
    }

    @Test
    void unJugadorDesactivadoTambienSeReasignaYSigueDesactivado() {
        jugador.desactivar(AHORA.minusSeconds(60));

        UsuarioResponse respuesta = service.reasignar(admin, JUGADOR_ID, new EntrenadorDestinoRequest(OTRO_ENTRENADOR_ID));

        assertThat(respuesta.activo()).isFalse();
        assertThat(jugador.getEntrenador()).isSameAs(otroEntrenador);
    }

    @Test
    void reasignarSinEntrenadorIdOConElActualDa400() {
        assertThatThrownBy(() -> service.reasignar(admin, JUGADOR_ID, new EntrenadorDestinoRequest(null)))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.reasignar(admin, JUGADOR_ID, null))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.reasignar(admin, JUGADOR_ID, new EntrenadorDestinoRequest(ENTRENADOR_ID)))
                .isInstanceOf(DatosInvalidosException.class);
        sinCambiosNiEventos();
    }

    @Test
    void reasignarConJugadorODestinoInexistenteODeOtroRolDa404() {
        for (int id : new int[] { 999, ENTRENADOR_ID, ADMIN_ID }) {
            assertThatThrownBy(() -> service.reasignar(admin, id, new EntrenadorDestinoRequest(OTRO_ENTRENADOR_ID)))
                    .isInstanceOf(RecursoNoEncontradoException.class);
        }
        for (int destino : new int[] { 999, JUGADOR_ID, ADMIN_ID }) {
            assertThatThrownBy(() -> service.reasignar(admin, JUGADOR_ID, new EntrenadorDestinoRequest(destino)))
                    .isInstanceOf(RecursoNoEncontradoException.class);
        }
        assertThat(jugador.getEntrenador()).isSameAs(entrenador);
        sinCambiosNiEventos();
    }

    @Test
    void reasignarAUnEntrenadorDadoDeBajaDa409() {
        otroEntrenador.desactivar(AHORA.minusSeconds(60));

        assertThatThrownBy(() -> service.reasignar(admin, JUGADOR_ID, new EntrenadorDestinoRequest(OTRO_ENTRENADOR_ID)))
                .isInstanceOf(ConflictoException.class);

        assertThat(jugador.getEntrenador()).isSameAs(entrenador);
        sinCambiosNiEventos();
    }

    @Test
    void elDetalleNombraAlJugadorSinEntrenadorYSeCortaEn255() {
        assertThat(BajaEntrenadorService.detalle(null, otroEntrenador))
                .isEqualTo("De sin entrenador a entrenador 3 (Luis)");
        Usuario largo = usuario(4, "N".repeat(300), Rol.ENTRENADOR);
        assertThat(BajaEntrenadorService.detalle(entrenador, largo)).hasSize(255);
    }
}
