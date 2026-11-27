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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import com.entrenamiento.app_entrenamiento.dto.UsuarioResponse;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;

// Desactivar y reactivar jugadores (decisión 82): el acceso lo resuelve
// AccesoJugadorService; acá, el cambio, los refresh tokens, la auditoría y la
// idempotencia.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DesactivacionJugadorServiceTest {

    private static final int JUGADOR_ID = 10;
    private static final int ENTRENADOR_ID = 1;
    private static final Instant AHORA = Instant.parse("2026-11-28T15:00:00Z");

    @Mock
    private AccesoJugadorService acceso;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private AuditoriaService auditoriaService;

    private DesactivacionJugadorService service;

    private Usuario jugador;
    private final UsuarioAutenticado entrenador = new UsuarioAutenticado(ENTRENADOR_ID, Rol.ENTRENADOR);

    @BeforeEach
    void preparar() {
        service = new DesactivacionJugadorService(acceso, usuarioRepository, refreshTokenService, auditoriaService,
                Clock.fixed(AHORA, ZoneOffset.UTC));
        jugador = new Usuario("Jugador", "j@test", "hash", Rol.JUGADOR, true);
        ReflectionTestUtils.setField(jugador, "id", JUGADOR_ID);
        when(acceso.cargarParaGestion(entrenador, JUGADOR_ID)).thenReturn(jugador);
    }

    @Test
    void desactivarGuardaLaFechaRevocaLosTokensYAudita() {
        UsuarioResponse respuesta = service.desactivar(entrenador, JUGADOR_ID);

        assertThat(respuesta.activo()).isFalse();
        assertThat(jugador.isActivo()).isFalse();
        assertThat(jugador.getFechaDesactivacion()).isEqualTo(AHORA);
        verify(usuarioRepository).save(jugador);
        verify(refreshTokenService).revocarTodos(JUGADOR_ID);
        verify(auditoriaService).registrar(TipoEventoAuditoria.DESACTIVACION_JUGADOR, ENTRENADOR_ID, JUGADOR_ID, null);
    }

    @Test
    void desactivarUnDesactivadoNoCambiaNadaNiAudita() {
        jugador.desactivar(AHORA.minusSeconds(3600));

        UsuarioResponse respuesta = service.desactivar(entrenador, JUGADOR_ID);

        assertThat(respuesta.activo()).isFalse();
        assertThat(jugador.getFechaDesactivacion()).isEqualTo(AHORA.minusSeconds(3600));
        verify(usuarioRepository, never()).save(any());
        verify(refreshTokenService, never()).revocarTodos(anyInt());
        verify(auditoriaService, never()).registrar(any(), any(), anyInt(), any());
    }

    @Test
    void reactivarVuelveANullLaFechaYAudita() {
        jugador.desactivar(AHORA.minusSeconds(3600));

        UsuarioResponse respuesta = service.reactivar(entrenador, JUGADOR_ID);

        assertThat(respuesta.activo()).isTrue();
        assertThat(jugador.isActivo()).isTrue();
        assertThat(jugador.getFechaDesactivacion()).isNull();
        verify(usuarioRepository).save(jugador);
        verify(auditoriaService).registrar(TipoEventoAuditoria.REACTIVACION_JUGADOR, ENTRENADOR_ID, JUGADOR_ID, null);
    }

    @Test
    void reactivarUnActivoNoCambiaNadaNiAudita() {
        UsuarioResponse respuesta = service.reactivar(entrenador, JUGADOR_ID);

        assertThat(respuesta.activo()).isTrue();
        verify(usuarioRepository, never()).save(any());
        verify(auditoriaService, never()).registrar(any(), any(), anyInt(), any());
    }

    @Test
    void sinAccesoNoCambiaNadaNiAudita() {
        UsuarioAutenticado otro = new UsuarioAutenticado(2, Rol.ENTRENADOR);
        when(acceso.cargarParaGestion(otro, JUGADOR_ID)).thenThrow(new AccesoDenegadoException("No"));

        assertThatThrownBy(() -> service.desactivar(otro, JUGADOR_ID)).isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> service.reactivar(otro, JUGADOR_ID)).isInstanceOf(AccesoDenegadoException.class);

        assertThat(jugador.isActivo()).isTrue();
        verify(refreshTokenService, never()).revocarTodos(anyInt());
        verify(auditoriaService, never()).registrar(any(), any(), anyInt(), any());
    }
}
