package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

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
class BloqueoServiceTest {

    private static final int USUARIO_ID = 5;
    private static final int ADMIN_ID = 1;
    private static final String EMAIL = "u@test";

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private AuditoriaService auditoriaService;

    @InjectMocks
    private BloqueoService service;

    private Usuario usuario;
    private final UsuarioAutenticado admin = new UsuarioAutenticado(ADMIN_ID, Rol.ADMIN);

    @BeforeEach
    void preparar() {
        usuario = new Usuario("u", EMAIL, "hash", Rol.JUGADOR, true);
        ReflectionTestUtils.setField(usuario, "id", USUARIO_ID);
        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.findById(USUARIO_ID)).thenReturn(Optional.of(usuario));
    }

    // ---------- Usuario.estaBloqueado ----------

    @Test
    void estaBloqueadoSegunElManualYElVencimientoDelAutomatico() {
        Instant ahora = Instant.now();
        assertThat(usuario.estaBloqueado(ahora)).isFalse();

        usuario.setBloqueadoHasta(ahora.plusSeconds(60));
        assertThat(usuario.estaBloqueado(ahora)).isTrue();

        usuario.setBloqueadoHasta(ahora.minusSeconds(1));
        assertThat(usuario.estaBloqueado(ahora)).isFalse();

        usuario.setBloqueoManual(true);
        assertThat(usuario.estaBloqueado(ahora)).isTrue();
    }

    // ---------- registrarFallo ----------

    @Test
    void losPrimerosCuatroFallosSoloSuman() {
        for (int i = 1; i < BloqueoService.INTENTOS_MAXIMOS; i++) {
            service.registrarFallo(EMAIL);
            assertThat(usuario.getIntentosFallidos()).isEqualTo(i);
        }

        assertThat(usuario.getBloqueadoHasta()).isNull();
        assertThat(usuario.estaBloqueado(Instant.now())).isFalse();
        verify(auditoriaService, times(BloqueoService.INTENTOS_MAXIMOS - 1))
                .registrar(TipoEventoAuditoria.LOGIN_FALLIDO, null, USUARIO_ID, null);
        verify(auditoriaService, never())
                .registrar(eq(TipoEventoAuditoria.BLOQUEO_AUTOMATICO), any(), anyInt(), any());
    }

    @Test
    void elQuintoFalloBloquea15MinutosYReiniciaElContador() {
        usuario.setIntentosFallidos(BloqueoService.INTENTOS_MAXIMOS - 1);
        Instant antes = Instant.now();

        service.registrarFallo(EMAIL);

        assertThat(usuario.getIntentosFallidos()).isZero();
        assertThat(usuario.getBloqueadoHasta())
                .isBetween(antes.plus(Duration.ofMinutes(15)), Instant.now().plus(Duration.ofMinutes(15)));
        assertThat(usuario.estaBloqueado(Instant.now())).isTrue();
        verify(usuarioRepository).save(usuario);
        verify(auditoriaService).registrar(TipoEventoAuditoria.LOGIN_FALLIDO, null, USUARIO_ID, null);
        verify(auditoriaService).registrar(TipoEventoAuditoria.BLOQUEO_AUTOMATICO, null, USUARIO_ID, null);
    }

    @Test
    void unEmailInexistenteNoCuentaNiSeAudita() {
        when(usuarioRepository.findByEmail("nadie@test")).thenReturn(Optional.empty());

        service.registrarFallo("nadie@test");

        verify(usuarioRepository, never()).save(any());
        verifyNoInteractions(auditoriaService);
    }

    // ---------- registrarExito ----------

    @Test
    void unLoginCorrectoReiniciaElContadorYElBloqueoVencido() {
        usuario.setIntentosFallidos(3);
        usuario.setBloqueadoHasta(Instant.now().minusSeconds(1));

        service.registrarExito(USUARIO_ID);

        assertThat(usuario.getIntentosFallidos()).isZero();
        assertThat(usuario.getBloqueadoHasta()).isNull();
        verify(usuarioRepository).save(usuario);
    }

    @Test
    void unLoginCorrectoSinFallosNoGuarda() {
        service.registrarExito(USUARIO_ID);

        verify(usuarioRepository, never()).save(any());
    }

    // ---------- bloquear ----------

    @Test
    void bloquearMarcaElBloqueoManualYRevocaLosRefreshTokens() {
        service.bloquear(admin, USUARIO_ID);

        assertThat(usuario.isBloqueoManual()).isTrue();
        assertThat(usuario.estaBloqueado(Instant.now())).isTrue();
        verify(usuarioRepository).save(usuario);
        verify(refreshTokenService).revocarTodos(USUARIO_ID);
        verify(auditoriaService).registrar(TipoEventoAuditoria.BLOQUEO_MANUAL, ADMIN_ID, USUARIO_ID, null);
    }

    @Test
    void bloquearDeEntrenadorOJugadorDa403() {
        for (Rol rol : new Rol[] { Rol.ENTRENADOR, Rol.JUGADOR }) {
            assertThatThrownBy(() -> service.bloquear(new UsuarioAutenticado(2, rol), USUARIO_ID))
                    .as(rol.name())
                    .isInstanceOf(AccesoDenegadoException.class);
        }

        assertThat(usuario.isBloqueoManual()).isFalse();
        verify(refreshTokenService, never()).revocarTodos(anyInt());
        verifyNoInteractions(auditoriaService);
    }

    @Test
    void bloquearUnUsuarioInexistenteDa404() {
        when(usuarioRepository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.bloquear(admin, 99))
                .isInstanceOf(RecursoNoEncontradoException.class);
        verifyNoInteractions(auditoriaService);
    }

    @Test
    void elAdminNoPuedeBloquearseASiMismo() {
        Usuario elAdmin = new Usuario("a", "a@test", "hash", Rol.ADMIN, true);
        ReflectionTestUtils.setField(elAdmin, "id", ADMIN_ID);
        when(usuarioRepository.findById(ADMIN_ID)).thenReturn(Optional.of(elAdmin));

        assertThatThrownBy(() -> service.bloquear(admin, ADMIN_ID))
                .isInstanceOf(DatosInvalidosException.class)
                .hasMessage("No podés bloquearte a vos mismo.");

        assertThat(elAdmin.isBloqueoManual()).isFalse();
        verify(refreshTokenService, never()).revocarTodos(anyInt());
        verifyNoInteractions(auditoriaService);
    }

    // ---------- desbloquear ----------

    @Test
    void desbloquearLevantaElManualYElAutomaticoYReiniciaElContador() {
        usuario.setBloqueoManual(true);
        usuario.setBloqueadoHasta(Instant.now().plus(Duration.ofMinutes(10)));
        usuario.setIntentosFallidos(2);

        service.desbloquear(admin, USUARIO_ID);

        assertThat(usuario.isBloqueoManual()).isFalse();
        assertThat(usuario.getBloqueadoHasta()).isNull();
        assertThat(usuario.getIntentosFallidos()).isZero();
        assertThat(usuario.estaBloqueado(Instant.now())).isFalse();
        verify(usuarioRepository).save(usuario);
        verify(auditoriaService).registrar(TipoEventoAuditoria.DESBLOQUEO, ADMIN_ID, USUARIO_ID, null);
    }

    @Test
    void desbloquearDeEntrenadorOJugadorDa403YDeUnInexistente404() {
        usuario.setBloqueoManual(true);
        for (Rol rol : new Rol[] { Rol.ENTRENADOR, Rol.JUGADOR }) {
            assertThatThrownBy(() -> service.desbloquear(new UsuarioAutenticado(2, rol), USUARIO_ID))
                    .as(rol.name())
                    .isInstanceOf(AccesoDenegadoException.class);
        }
        assertThat(usuario.isBloqueoManual()).isTrue();

        when(usuarioRepository.findById(99)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.desbloquear(admin, 99))
                .isInstanceOf(RecursoNoEncontradoException.class);
        verifyNoInteractions(auditoriaService);
    }
}
