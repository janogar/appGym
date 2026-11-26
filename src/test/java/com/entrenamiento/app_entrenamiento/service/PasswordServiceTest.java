package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.entrenamiento.app_entrenamiento.dto.CambiarPasswordRequest;
import com.entrenamiento.app_entrenamiento.dto.ResetPasswordRequest;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PasswordServiceTest {

    private static final int USUARIO_ID = 5;
    private static final int ADMIN_ID = 1;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private AuditoriaService auditoriaService;

    @InjectMocks
    private PasswordService service;

    private Usuario usuario;
    private final UsuarioAutenticado autenticado = new UsuarioAutenticado(USUARIO_ID, Rol.ENTRENADOR);
    private final UsuarioAutenticado admin = new UsuarioAutenticado(ADMIN_ID, Rol.ADMIN);

    @BeforeEach
    void preparar() {
        usuario = new Usuario("u", "u@test", "hash-viejo", Rol.ENTRENADOR, true);
        ReflectionTestUtils.setField(usuario, "id", USUARIO_ID);
        when(usuarioRepository.findById(USUARIO_ID)).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("actual-correcta", "hash-viejo")).thenReturn(true);
        when(passwordEncoder.encode(any())).thenAnswer(i -> "hash-de-" + i.getArgument(0));
    }

    // ---------- cambiar ----------

    @Test
    void cambiarGuardaLaNuevaQuitaElFlagYRevocaLosRefreshTokens() {
        usuario.setDebeCambiarPassword(true);

        service.cambiar(autenticado, new CambiarPasswordRequest("actual-correcta", "nueva-de-10"));

        assertThat(usuario.getPasswordHash()).isEqualTo("hash-de-nueva-de-10");
        assertThat(usuario.isDebeCambiarPassword()).isFalse();
        verify(usuarioRepository).save(usuario);
        verify(refreshTokenService).revocarTodos(USUARIO_ID);
        verifyNoInteractions(auditoriaService);
    }

    @Test
    void cambiarConLaActualIncorrectaDa400SinCambiarNada() {
        assertThatThrownBy(() -> service.cambiar(autenticado,
                new CambiarPasswordRequest("incorrecta", "nueva-de-10")))
                .isInstanceOf(DatosInvalidosException.class)
                .hasMessage("La contraseña actual no es correcta.");

        assertThat(usuario.getPasswordHash()).isEqualTo("hash-viejo");
        verify(usuarioRepository, never()).save(any());
        verify(refreshTokenService, never()).revocarTodos(anyInt());
    }

    @Test
    void cambiarSinLaActualDa400() {
        assertThatThrownBy(() -> service.cambiar(autenticado, new CambiarPasswordRequest(null, "nueva-de-10")))
                .isInstanceOf(DatosInvalidosException.class);

        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void cambiarConLaNuevaCortaDa400SinCambiarNada() {
        usuario.setDebeCambiarPassword(true);

        assertThatThrownBy(() -> service.cambiar(autenticado,
                new CambiarPasswordRequest("actual-correcta", "123456789")))
                .isInstanceOf(DatosInvalidosException.class)
                .hasMessage("La contraseña debe tener al menos 10 caracteres.");

        assertThat(usuario.getPasswordHash()).isEqualTo("hash-viejo");
        assertThat(usuario.isDebeCambiarPassword()).isTrue();
        verify(usuarioRepository, never()).save(any());
        verify(refreshTokenService, never()).revocarTodos(anyInt());
    }

    // ---------- resetear ----------

    @Test
    void resetearAsignaLaTemporalMarcaElFlagYRevocaLosRefreshTokens() {
        service.resetear(admin, USUARIO_ID, new ResetPasswordRequest("temporal-123"));

        assertThat(usuario.getPasswordHash()).isEqualTo("hash-de-temporal-123");
        assertThat(usuario.isDebeCambiarPassword()).isTrue();
        verify(usuarioRepository).save(usuario);
        verify(refreshTokenService).revocarTodos(USUARIO_ID);
        verify(auditoriaService).registrar(TipoEventoAuditoria.RESET_PASSWORD, ADMIN_ID, USUARIO_ID, null);
    }

    @Test
    void resetearDeEntrenadorOJugadorDa403() {
        for (Rol rol : new Rol[] { Rol.ENTRENADOR, Rol.JUGADOR }) {
            assertThatThrownBy(() -> service.resetear(new UsuarioAutenticado(2, rol), USUARIO_ID,
                    new ResetPasswordRequest("temporal-123")))
                    .as(rol.name())
                    .isInstanceOf(AccesoDenegadoException.class);
        }

        assertThat(usuario.getPasswordHash()).isEqualTo("hash-viejo");
        verify(usuarioRepository, never()).save(any());
        verify(refreshTokenService, never()).revocarTodos(anyInt());
        verifyNoInteractions(auditoriaService);
    }

    @Test
    void resetearUnUsuarioInexistenteDa404() {
        when(usuarioRepository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.resetear(admin, 99, new ResetPasswordRequest("temporal-123")))
                .isInstanceOf(RecursoNoEncontradoException.class);

        verify(refreshTokenService, never()).revocarTodos(anyInt());
        verifyNoInteractions(auditoriaService);
    }

    @Test
    void resetearConLaTemporalCortaDa400SinCambiarNada() {
        assertThatThrownBy(() -> service.resetear(admin, USUARIO_ID, new ResetPasswordRequest("123456789")))
                .isInstanceOf(DatosInvalidosException.class);

        assertThat(usuario.getPasswordHash()).isEqualTo("hash-viejo");
        assertThat(usuario.isDebeCambiarPassword()).isFalse();
        verify(usuarioRepository, never()).save(any());
        verify(refreshTokenService, never()).revocarTodos(anyInt());
        verifyNoInteractions(auditoriaService);
    }
}
