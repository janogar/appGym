package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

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

import com.entrenamiento.app_entrenamiento.dto.EventoAuditoriaResponse;
import com.entrenamiento.app_entrenamiento.model.EventoAuditoria;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.EventoAuditoriaRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AuditoriaServiceTest {

    private static final int ADMIN_ID = 1;
    private static final int USUARIO_ID = 5;

    @Mock
    private EventoAuditoriaRepository eventoAuditoriaRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private AuditoriaService service;

    private Usuario admin;
    private Usuario usuario;

    @BeforeEach
    void preparar() {
        admin = usuario(ADMIN_ID, Rol.ADMIN);
        usuario = usuario(USUARIO_ID, Rol.JUGADOR);
        when(usuarioRepository.getReferenceById(ADMIN_ID)).thenReturn(admin);
        when(usuarioRepository.getReferenceById(USUARIO_ID)).thenReturn(usuario);
    }

    private static Usuario usuario(int id, Rol rol) {
        Usuario u = new Usuario("u" + id, "u" + id + "@test", "x", rol, true);
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    private EventoAuditoria guardado() {
        ArgumentCaptor<EventoAuditoria> evento = ArgumentCaptor.forClass(EventoAuditoria.class);
        verify(eventoAuditoriaRepository).save(evento.capture());
        return evento.getValue();
    }

    // ---------- registrar ----------

    @Test
    void registrarGuardaTipoActorAfectadoFechaYDetalle() {
        Instant antes = Instant.now();

        service.registrar(TipoEventoAuditoria.BLOQUEO_MANUAL, ADMIN_ID, USUARIO_ID, "algo");

        EventoAuditoria evento = guardado();
        assertThat(evento.getTipo()).isEqualTo(TipoEventoAuditoria.BLOQUEO_MANUAL);
        assertThat(evento.getActor()).isSameAs(admin);
        assertThat(evento.getAfectado()).isSameAs(usuario);
        assertThat(evento.getFecha()).isBetween(antes, Instant.now());
        assertThat(evento.getDetalle()).isEqualTo("algo");
    }

    @Test
    void sinActorElEventoEsDelSistema() {
        service.registrar(TipoEventoAuditoria.LOGIN_FALLIDO, null, USUARIO_ID, null);

        EventoAuditoria evento = guardado();
        assertThat(evento.getActor()).isNull();
        assertThat(evento.getAfectado()).isSameAs(usuario);
        assertThat(evento.getDetalle()).isNull();
    }

    // BORRADO_CUENTA (decisión 84): del sistema y sin afectado, que ya se borró.
    @Test
    void sinAfectadoElEventoQuedaSinAfectado() {
        service.registrar(TipoEventoAuditoria.BORRADO_CUENTA, null, null, "Rol: JUGADOR");

        EventoAuditoria evento = guardado();
        assertThat(evento.getTipo()).isEqualTo(TipoEventoAuditoria.BORRADO_CUENTA);
        assertThat(evento.getActor()).isNull();
        assertThat(evento.getAfectado()).isNull();
        assertThat(evento.getDetalle()).isEqualTo("Rol: JUGADOR");
    }

    // ---------- listar ----------

    @Test
    void elAdminListaLosEventosEnElOrdenDelRepository() {
        Instant ahora = Instant.now();
        EventoAuditoria nuevo = evento(2, TipoEventoAuditoria.BLOQUEO_MANUAL, admin, ahora, null);
        EventoAuditoria viejo = evento(1, TipoEventoAuditoria.LOGIN_FALLIDO, null, ahora.minusSeconds(60), null);
        when(eventoAuditoriaRepository.findAllByOrderByFechaDescIdDesc()).thenReturn(List.of(nuevo, viejo));

        List<EventoAuditoriaResponse> eventos = service.listar(new UsuarioAutenticado(ADMIN_ID, Rol.ADMIN));

        assertThat(eventos).containsExactly(
                new EventoAuditoriaResponse(2, TipoEventoAuditoria.BLOQUEO_MANUAL, ADMIN_ID, USUARIO_ID, ahora, null),
                new EventoAuditoriaResponse(1, TipoEventoAuditoria.LOGIN_FALLIDO, null, USUARIO_ID,
                        ahora.minusSeconds(60), null));
    }

    // Un evento anonimizado (decisión 84) sale con actorId y afectadoId en null.
    @Test
    void unEventoAnonimizadoSaleSinActorNiAfectado() {
        Instant ahora = Instant.now();
        EventoAuditoria anonimo = new EventoAuditoria(TipoEventoAuditoria.ALTA_RM, null, null, ahora, "detalle");
        ReflectionTestUtils.setField(anonimo, "id", 3);
        when(eventoAuditoriaRepository.findAllByOrderByFechaDescIdDesc()).thenReturn(List.of(anonimo));

        assertThat(service.listar(new UsuarioAutenticado(ADMIN_ID, Rol.ADMIN))).containsExactly(
                new EventoAuditoriaResponse(3, TipoEventoAuditoria.ALTA_RM, null, null, ahora, "detalle"));
    }

    @Test
    void listarDeEntrenadorOJugadorDa403() {
        for (Rol rol : new Rol[] { Rol.ENTRENADOR, Rol.JUGADOR }) {
            assertThatThrownBy(() -> service.listar(new UsuarioAutenticado(2, rol)))
                    .as(rol.name())
                    .isInstanceOf(AccesoDenegadoException.class);
        }
        verifyNoInteractions(eventoAuditoriaRepository);
    }

    private EventoAuditoria evento(int id, TipoEventoAuditoria tipo, Usuario actor, Instant fecha, String detalle) {
        EventoAuditoria evento = new EventoAuditoria(tipo, actor, usuario, fecha, detalle);
        ReflectionTestUtils.setField(evento, "id", id);
        return evento;
    }
}
