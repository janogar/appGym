package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import com.entrenamiento.app_entrenamiento.model.RefreshToken;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.RefreshTokenRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;

// Casos de la rotación que la API no puede forzar: la carrera entre dos
// pedidos con el mismo token.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RefreshTokenServiceTest {

    private static final int USUARIO_ID = 7;
    private static final int TOKEN_ID = 3;
    private static final String VALOR = "valor-del-token";

    @Mock
    RefreshTokenRepository refreshTokens;

    @Mock
    UsuarioRepository usuarios;

    @InjectMocks
    RefreshTokenService service;

    private Usuario usuario;
    private RefreshToken token;

    @BeforeEach
    void preparar() {
        usuario = new Usuario("u", "u@test", "hash", Rol.JUGADOR, true);
        ReflectionTestUtils.setField(usuario, "id", USUARIO_ID);
        Instant ahora = Instant.now();
        token = new RefreshToken(usuario, RefreshTokenService.hash(VALOR), ahora, ahora.plus(Duration.ofDays(7)));
        ReflectionTestUtils.setField(token, "id", TOKEN_ID);
        when(refreshTokens.findByTokenHash(RefreshTokenService.hash(VALOR))).thenReturn(Optional.of(token));
        when(usuarios.getReferenceById(USUARIO_ID)).thenReturn(usuario);
    }

    @Test
    void rotarRevocaElTokenYEmiteOtro() {
        when(refreshTokens.revocarSiActivo(eq(TOKEN_ID), any())).thenReturn(1);

        Optional<RefreshTokenService.Rotacion> rotacion = service.rotar(VALOR);

        assertThat(rotacion).get().satisfies(r -> {
            assertThat(r.usuarioId()).isEqualTo(USUARIO_ID);
            assertThat(r.rol()).isEqualTo(Rol.JUGADOR);
            assertThat(r.refreshToken()).isNotEqualTo(VALOR);
        });
        ArgumentCaptor<RefreshToken> guardado = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokens).save(guardado.capture());
        assertThat(guardado.getValue().getTokenHash()).isEqualTo(RefreshTokenService.hash(rotacion.get().refreshToken()));
        verify(refreshTokens, never()).revocarTodosDelUsuario(anyInt(), any());
    }

    @Test
    void siOtroPedidoLoRotoPrimeroRevocaTodosYNoEmite() {
        when(refreshTokens.revocarSiActivo(eq(TOKEN_ID), any())).thenReturn(0);

        assertThat(service.rotar(VALOR)).isEmpty();

        verify(refreshTokens).revocarTodosDelUsuario(eq(USUARIO_ID), any());
        verify(refreshTokens, never()).save(any());
    }

    @Test
    void unTokenRevocadoRevocaTodosYNoEmite() {
        ReflectionTestUtils.setField(token, "revocadoEn", Instant.now());

        assertThat(service.rotar(VALOR)).isEmpty();

        verify(refreshTokens).revocarTodosDelUsuario(eq(USUARIO_ID), any());
        verify(refreshTokens, never()).revocarSiActivo(anyInt(), any());
        verify(refreshTokens, never()).save(any());
    }
}
