package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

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
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AccesoJugadorServiceTest {

    private static final int ENTRENADOR_ID = 1;
    private static final int OTRO_ENTRENADOR_ID = 2;
    private static final int JUGADOR_ID = 10;
    private static final int OTRO_JUGADOR_ID = 11;
    private static final int JUGADOR_SIN_ENTRENADOR_ID = 12;
    private static final int DESACTIVADO_ID = 13;
    private static final int INEXISTENTE_ID = 99;
    private static final int ADMIN_ID = 50;

    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private AccesoJugadorService service;

    private final UsuarioAutenticado jugador = new UsuarioAutenticado(JUGADOR_ID, Rol.JUGADOR);
    private final UsuarioAutenticado otroJugador = new UsuarioAutenticado(OTRO_JUGADOR_ID, Rol.JUGADOR);
    private final UsuarioAutenticado entrenador = new UsuarioAutenticado(ENTRENADOR_ID, Rol.ENTRENADOR);
    private final UsuarioAutenticado otroEntrenador = new UsuarioAutenticado(OTRO_ENTRENADOR_ID, Rol.ENTRENADOR);
    private final UsuarioAutenticado admin = new UsuarioAutenticado(ADMIN_ID, Rol.ADMIN);

    @BeforeEach
    void datos() {
        Usuario entrenadorEntidad = usuario(ENTRENADOR_ID, Rol.ENTRENADOR, null);
        registrar(entrenadorEntidad);
        registrar(usuario(JUGADOR_ID, Rol.JUGADOR, entrenadorEntidad));
        registrar(usuario(JUGADOR_SIN_ENTRENADOR_ID, Rol.JUGADOR, null));
        Usuario desactivado = usuario(DESACTIVADO_ID, Rol.JUGADOR, entrenadorEntidad);
        desactivado.desactivar(Instant.now());
        registrar(desactivado);
    }

    private Usuario usuario(int id, Rol rol, Usuario entrenador) {
        Usuario u = new Usuario("Nombre " + id, "u" + id + "@test.com", "hash", rol, true);
        ReflectionTestUtils.setField(u, "id", id);
        u.setEntrenador(entrenador);
        return u;
    }

    private void registrar(Usuario u) {
        when(usuarioRepository.findById(u.getId())).thenReturn(Optional.of(u));
    }

    // --- verificarLectura: el propio jugador o su entrenador ---

    @Test
    void lecturaPermiteAlPropioJugador() {
        assertThatCode(() -> service.verificarLectura(jugador, JUGADOR_ID)).doesNotThrowAnyException();
    }

    @Test
    void lecturaPermiteASuEntrenador() {
        assertThatCode(() -> service.verificarLectura(entrenador, JUGADOR_ID)).doesNotThrowAnyException();
    }

    @Test
    void lecturaNiegaAUnJugadorAjeno() {
        assertThatThrownBy(() -> service.verificarLectura(otroJugador, JUGADOR_ID))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void lecturaNiegaAUnEntrenadorAjeno() {
        assertThatThrownBy(() -> service.verificarLectura(otroEntrenador, JUGADOR_ID))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void lecturaNiegaAUnEntrenadorSiElJugadorNoTieneEntrenador() {
        assertThatThrownBy(() -> service.verificarLectura(entrenador, JUGADOR_SIN_ENTRENADOR_ID))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void lecturaNoConfundeUnIdDeEntrenadorConElIdDelJugador() {
        // Un ENTRENADOR cuyo id coincide con el del jugador no es "el propio jugador".
        UsuarioAutenticado entrenadorConMismoId = new UsuarioAutenticado(JUGADOR_ID, Rol.ENTRENADOR);
        assertThatThrownBy(() -> service.verificarLectura(entrenadorConMismoId, JUGADOR_ID))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void lecturaDaNoEncontradoConIdInexistente() {
        assertThatThrownBy(() -> service.verificarLectura(entrenador, INEXISTENTE_ID))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void lecturaDaNoEncontradoSiElIdEsDeUnEntrenador() {
        assertThatThrownBy(() -> service.verificarLectura(entrenador, ENTRENADOR_ID))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    // --- verificarLectura: el ADMIN lee sin verificar propiedad (decisión 13) ---

    @Test
    void lecturaPermiteAlAdminConCualquierJugador() {
        assertThatCode(() -> service.verificarLectura(admin, JUGADOR_ID)).doesNotThrowAnyException();
        assertThatCode(() -> service.verificarLectura(admin, JUGADOR_SIN_ENTRENADOR_ID)).doesNotThrowAnyException();
    }

    @Test
    void lecturaDelAdminDaNoEncontradoConIdInexistente() {
        assertThatThrownBy(() -> service.verificarLectura(admin, INEXISTENTE_ID))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void lecturaDelAdminDaNoEncontradoSiElIdEsDeUnEntrenador() {
        assertThatThrownBy(() -> service.verificarLectura(admin, ENTRENADOR_ID))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void escrituraPropiaNoConfundeUnIdDeAdminConElIdDelJugador() {
        // Un ADMIN lee igual, pero el id no lo vuelve "el propio jugador" para escribir.
        UsuarioAutenticado adminConMismoId = new UsuarioAutenticado(JUGADOR_ID, Rol.ADMIN);
        assertThatThrownBy(() -> service.verificarEscrituraPropia(adminConMismoId, JUGADOR_ID))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    // --- verificarEscrituraPlan: su entrenador ---

    @Test
    void escrituraPlanPermiteASuEntrenador() {
        assertThatCode(() -> service.verificarEscrituraPlan(entrenador, JUGADOR_ID)).doesNotThrowAnyException();
    }

    @Test
    void escrituraPlanNiegaAlPropioJugador() {
        assertThatThrownBy(() -> service.verificarEscrituraPlan(jugador, JUGADOR_ID))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void escrituraPlanNiegaAUnJugadorAjeno() {
        assertThatThrownBy(() -> service.verificarEscrituraPlan(otroJugador, JUGADOR_ID))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void escrituraPlanNiegaAUnEntrenadorAjeno() {
        assertThatThrownBy(() -> service.verificarEscrituraPlan(otroEntrenador, JUGADOR_ID))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void escrituraPlanNiegaAUnEntrenadorSiElJugadorNoTieneEntrenador() {
        assertThatThrownBy(() -> service.verificarEscrituraPlan(entrenador, JUGADOR_SIN_ENTRENADOR_ID))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void escrituraPlanNiegaAlAdmin() {
        assertThatThrownBy(() -> service.verificarEscrituraPlan(admin, JUGADOR_ID))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void escrituraPlanDaNoEncontradoConIdInexistente() {
        assertThatThrownBy(() -> service.verificarEscrituraPlan(entrenador, INEXISTENTE_ID))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    // --- verificarEscrituraPropia: el propio jugador ---

    @Test
    void escrituraPropiaPermiteAlPropioJugador() {
        assertThatCode(() -> service.verificarEscrituraPropia(jugador, JUGADOR_ID)).doesNotThrowAnyException();
    }

    @Test
    void escrituraPropiaNiegaASuEntrenador() {
        assertThatThrownBy(() -> service.verificarEscrituraPropia(entrenador, JUGADOR_ID))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void escrituraPropiaNiegaAUnJugadorAjeno() {
        assertThatThrownBy(() -> service.verificarEscrituraPropia(otroJugador, JUGADOR_ID))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void escrituraPropiaNiegaAUnEntrenadorAjeno() {
        assertThatThrownBy(() -> service.verificarEscrituraPropia(otroEntrenador, JUGADOR_ID))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void escrituraPropiaNiegaAlAdmin() {
        assertThatThrownBy(() -> service.verificarEscrituraPropia(admin, JUGADOR_ID))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void escrituraPropiaDaNoEncontradoConIdInexistente() {
        assertThatThrownBy(() -> service.verificarEscrituraPropia(jugador, INEXISTENTE_ID))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    // --- Jugador desactivado: modo lectura (decisiones 14 y 82) ---

    @Test
    void unDesactivadoSeSigueLeyendo() {
        assertThatCode(() -> service.verificarLectura(entrenador, DESACTIVADO_ID)).doesNotThrowAnyException();
        assertThatCode(() -> service.verificarLectura(admin, DESACTIVADO_ID)).doesNotThrowAnyException();
    }

    @Test
    void escribirSobreUnDesactivadoDaConflicto() {
        UsuarioAutenticado elDesactivado = new UsuarioAutenticado(DESACTIVADO_ID, Rol.JUGADOR);
        assertThatThrownBy(() -> service.verificarEscrituraPlan(entrenador, DESACTIVADO_ID))
                .isInstanceOf(ConflictoException.class);
        assertThatThrownBy(() -> service.verificarEscrituraPropia(elDesactivado, DESACTIVADO_ID))
                .isInstanceOf(ConflictoException.class);
    }

    @Test
    void sobreUnDesactivadoLosAjenosSiguenRecibiendo403() {
        assertThatThrownBy(() -> service.verificarEscrituraPlan(otroEntrenador, DESACTIVADO_ID))
                .isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> service.verificarEscrituraPropia(jugador, DESACTIVADO_ID))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    // --- cargarParaGestion: su entrenador o el ADMIN (decisiones 10 y 82) ---

    @Test
    void gestionPermiteASuEntrenadorYAlAdminYDevuelveElJugador() {
        assertThat(service.cargarParaGestion(entrenador, JUGADOR_ID).getId()).isEqualTo(JUGADOR_ID);
        assertThat(service.cargarParaGestion(admin, JUGADOR_SIN_ENTRENADOR_ID).getId())
                .isEqualTo(JUGADOR_SIN_ENTRENADOR_ID);
        assertThat(service.cargarParaGestion(entrenador, DESACTIVADO_ID).getId()).isEqualTo(DESACTIVADO_ID);
    }

    @Test
    void gestionNiegaAOtroEntrenadorAlPropioJugadorYAOtroJugador() {
        for (UsuarioAutenticado otro : new UsuarioAutenticado[] { otroEntrenador, jugador, otroJugador }) {
            assertThatThrownBy(() -> service.cargarParaGestion(otro, JUGADOR_ID))
                    .isInstanceOf(AccesoDenegadoException.class);
        }
        assertThatThrownBy(() -> service.cargarParaGestion(entrenador, JUGADOR_SIN_ENTRENADOR_ID))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void gestionDaNoEncontradoConIdInexistenteODeUnEntrenador() {
        assertThatThrownBy(() -> service.cargarParaGestion(admin, INEXISTENTE_ID))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.cargarParaGestion(admin, ENTRENADOR_ID))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }
}
