package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.entrenamiento.app_entrenamiento.dto.CrearEntrenadorRequest;
import com.entrenamiento.app_entrenamiento.dto.CrearJugadorRequest;
import com.entrenamiento.app_entrenamiento.dto.FuncionesJugadorRequest;
import com.entrenamiento.app_entrenamiento.dto.RegistroRequest;
import com.entrenamiento.app_entrenamiento.dto.UsuarioResponse;
import com.entrenamiento.app_entrenamiento.model.CodigoInvitacion;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UsuarioServiceTest {

    private static final int ENTRENADOR_ID = 1;
    private static final int JUGADOR_ID = 10;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AccesoJugadorService accesoJugadorService;

    @Mock
    private CodigoInvitacionService codigoInvitacionService;

    @InjectMocks
    private UsuarioService service;

    private final UsuarioAutenticado entrenador = new UsuarioAutenticado(ENTRENADOR_ID, Rol.ENTRENADOR);
    private final UsuarioAutenticado jugador = new UsuarioAutenticado(JUGADOR_ID, Rol.JUGADOR);
    private final UsuarioAutenticado admin = new UsuarioAutenticado(50, Rol.ADMIN);
    private Usuario entrenadorEntidad;
    private CodigoInvitacion codigo;

    @BeforeEach
    void preparar() {
        entrenadorEntidad = usuario(ENTRENADOR_ID, "Entrenador", Rol.ENTRENADOR);
        codigo = new CodigoInvitacion("ABCDEFGH23", entrenadorEntidad, Instant.now(), Instant.now().plusSeconds(60));
        when(codigoInvitacionService.vigente("ABCDEFGH23")).thenReturn(codigo);
        when(usuarioRepository.findById(ENTRENADOR_ID)).thenReturn(Optional.of(entrenadorEntidad));
        when(passwordEncoder.encode(any())).thenAnswer(i -> "hash(" + i.getArgument(0) + ")");
        when(usuarioRepository.saveAndFlush(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));
    }

    private static Usuario usuario(int id, String nombre, Rol rol) {
        Usuario u = new Usuario(nombre, nombre.toLowerCase() + "@test.com", "hash", rol, true);
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    private static RegistroRequest registro(String nombre, String apellido, String email, String password, String codigo) {
        return new RegistroRequest(nombre, apellido, email, password, codigo);
    }

    // Registro válido salvo el campo que cambia cada test.
    private static RegistroRequest registro(String email, String password) {
        return registro("Ana", "Pérez", email, password, "ABCDEFGH23");
    }

    private static CrearJugadorRequest nuevoJugador(String nombre, String email, String password) {
        return new CrearJugadorRequest(nombre, email, password);
    }

    // ---------- registrar ----------

    @Test
    void registrarRechazaCualquierCampoVacioONulo() {
        List<RegistroRequest> incompletos = List.of(
                registro("  ", "Pérez", "a@b.com", "1234567890", "ABCDEFGH23"),
                registro("Ana", " ", "a@b.com", "1234567890", "ABCDEFGH23"),
                registro("Ana", null, "a@b.com", "1234567890", "ABCDEFGH23"),
                registro("Ana", "Pérez", " ", "1234567890", "ABCDEFGH23"),
                registro("Ana", "Pérez", "a@b.com", " ", "ABCDEFGH23"),
                registro("Ana", "Pérez", "a@b.com", null, "ABCDEFGH23"),
                registro("Ana", "Pérez", "a@b.com", "1234567890", ""),
                registro("Ana", "Pérez", "a@b.com", "1234567890", null));

        for (RegistroRequest request : incompletos) {
            assertThatThrownBy(() -> service.registrar(request))
                    .as(request.toString())
                    .isInstanceOf(DatosInvalidosException.class)
                    .hasMessage("Completa todos los campos.");
        }
        verify(usuarioRepository, never()).saveAndFlush(any());
    }

    @Test
    void registrarRechazaEmailConFormatoInvalido() {
        assertThatThrownBy(() -> service.registrar(registro("sin-arroba", "1234567890")))
                .isInstanceOf(DatosInvalidosException.class)
                .hasMessage("Introduce un email válido.");
        assertThatThrownBy(() -> service.registrar(registro("a b@c.com", "1234567890")))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.registrar(registro("a@sinpunto", "1234567890")))
                .isInstanceOf(DatosInvalidosException.class);
    }

    @Test
    void registrarRechazaContrasenaDeNueveCaracteres() {
        assertThatThrownBy(() -> service.registrar(registro("a@b.com", "123456789")))
                .isInstanceOf(DatosInvalidosException.class)
                .hasMessage("La contraseña debe tener al menos 10 caracteres.");
        verify(usuarioRepository, never()).saveAndFlush(any());
    }

    @Test
    void registrarAceptaContrasenaDeDiezCaracteres() {
        UsuarioResponse r = service.registrar(registro("a@b.com", "1234567890"));

        assertThat(r.email()).isEqualTo("a@b.com");
    }

    @Test
    void registrarConCodigoInvalidoNoGuardaNada() {
        when(codigoInvitacionService.vigente("NOEXISTE23"))
                .thenThrow(new DatosInvalidosException("El código de invitación no es válido."));

        assertThatThrownBy(() -> service.registrar(registro("Ana", "Pérez", "a@b.com", "1234567890", "NOEXISTE23")))
                .isInstanceOf(DatosInvalidosException.class)
                .hasMessage("El código de invitación no es válido.");
        verify(usuarioRepository, never()).saveAndFlush(any());
        verify(codigoInvitacionService, never()).marcarUsado(any(), any());
    }

    @Test
    void registrarRechazaEmailDuplicadoSinDistinguirMayusculas() {
        when(usuarioRepository.existsByEmailIgnoreCase("a@b.com")).thenReturn(true);

        assertThatThrownBy(() -> service.registrar(registro(" A@B.com ", "1234567890")))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("Ya existe un usuario con ese email.");
        verify(usuarioRepository, never()).saveAndFlush(any());
        verify(codigoInvitacionService, never()).marcarUsado(any(), any());
    }

    @Test
    void registrarCreaUnJugadorDelEntrenadorDelCodigoYUsaElCodigo() {
        UsuarioResponse r = service.registrar(
                registro("  Ana María ", " Pérez ", "  ANA@Mail.COM ", "1234567890", " ABCDEFGH23 "));

        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).saveAndFlush(guardado.capture());
        Usuario u = guardado.getValue();
        assertThat(u.getNombre()).isEqualTo("Ana María");
        assertThat(u.getApellido()).isEqualTo("Pérez");
        assertThat(u.getEmail()).isEqualTo("ana@mail.com");
        assertThat(u.getPasswordHash()).isEqualTo("hash(1234567890)");
        assertThat(u.getRol()).isEqualTo(Rol.JUGADOR);
        assertThat(u.isActivo()).isTrue();
        assertThat(u.getEntrenador()).isSameAs(entrenadorEntidad);
        verify(codigoInvitacionService).marcarUsado(codigo, u);
        assertThat(r.nombre()).isEqualTo("Ana María");
        assertThat(r.apellido()).isEqualTo("Pérez");
        assertThat(r.rol()).isEqualTo(Rol.JUGADOR);
        assertThat(r.funciones()).isEqualTo(new UsuarioResponse.Funciones(false, false, false));
    }

    // Dos altas simultáneas: las dos pasan existsByEmailIgnoreCase y el
    // índice único de V8 rechaza la segunda al hacer el flush.
    private void indiceUnicoRechazaElAlta() {
        when(usuarioRepository.saveAndFlush(any(Usuario.class)))
                .thenThrow(new DataIntegrityViolationException("ux_usuario_email"));
    }

    @Test
    void registrarDa409SiChocaElIndiceUnicoYNoUsaElCodigo() {
        indiceUnicoRechazaElAlta();

        assertThatThrownBy(() -> service.registrar(registro("a@b.com", "1234567890")))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("Ya existe un usuario con ese email.");
        verify(codigoInvitacionService, never()).marcarUsado(any(), any());
    }

    @Test
    void registrarPropagaElErrorSiElCodigoYaNoSePuedeUsar() {
        doThrow(new DatosInvalidosException("El código de invitación no es válido."))
                .when(codigoInvitacionService).marcarUsado(any(), any());

        assertThatThrownBy(() -> service.registrar(registro("a@b.com", "1234567890")))
                .isInstanceOf(DatosInvalidosException.class)
                .hasMessage("El código de invitación no es válido.");
    }

    // ---------- crearJugador ----------

    @Test
    void crearJugadorExigeRolEntrenador() {
        assertThatThrownBy(() -> service.crearJugador(jugador, nuevoJugador("Ana", "a@b.com", "1234567890")))
                .isInstanceOf(AccesoDenegadoException.class);
        verify(usuarioRepository, never()).saveAndFlush(any());
    }

    @Test
    void crearJugadorRechazaNombreVacio() {
        assertThatThrownBy(() -> service.crearJugador(entrenador, nuevoJugador(" ", "a@b.com", "1234567890")))
                .isInstanceOf(DatosInvalidosException.class)
                .hasMessage("Introduce un nombre y un email válido.");
        assertThatThrownBy(() -> service.crearJugador(entrenador, nuevoJugador(null, "a@b.com", "1234567890")))
                .isInstanceOf(DatosInvalidosException.class);
    }

    @Test
    void crearJugadorRechazaEmailVacioOInvalido() {
        assertThatThrownBy(() -> service.crearJugador(entrenador, nuevoJugador("Ana", "", "1234567890")))
                .isInstanceOf(DatosInvalidosException.class)
                .hasMessage("Introduce un nombre y un email válido.");
        assertThatThrownBy(() -> service.crearJugador(entrenador, nuevoJugador("Ana", "sin-arroba", "1234567890")))
                .isInstanceOf(DatosInvalidosException.class)
                .hasMessage("Introduce un nombre y un email válido.");
    }

    @Test
    void crearJugadorRechazaContrasenaCortaONula() {
        assertThatThrownBy(() -> service.crearJugador(entrenador, nuevoJugador("Ana", "a@b.com", "123456789")))
                .isInstanceOf(DatosInvalidosException.class)
                .hasMessage("La contraseña debe tener al menos 10 caracteres.");
        assertThatThrownBy(() -> service.crearJugador(entrenador, nuevoJugador("Ana", "a@b.com", null)))
                .isInstanceOf(DatosInvalidosException.class)
                .hasMessage("La contraseña debe tener al menos 10 caracteres.");
    }

    @Test
    void crearJugadorRechazaEmailDuplicadoSinDistinguirMayusculas() {
        when(usuarioRepository.existsByEmailIgnoreCase("a@b.com")).thenReturn(true);

        assertThatThrownBy(() -> service.crearJugador(entrenador, nuevoJugador("Ana", "A@B.COM", "1234567890")))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("Ya existe un usuario con ese email.");
        verify(usuarioRepository, never()).saveAndFlush(any());
    }

    @Test
    void crearJugadorDa409SiChocaElIndiceUnico() {
        indiceUnicoRechazaElAlta();

        assertThatThrownBy(() -> service.crearJugador(entrenador, nuevoJugador("Ana", "a@b.com", "1234567890")))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("Ya existe un usuario con ese email.");
    }

    @Test
    void crearJugadorLoDejaConSuEntrenador() {
        UsuarioResponse r = service.crearJugador(entrenador, nuevoJugador(" Ana ", " ANA@B.com ", "1234567890"));

        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).saveAndFlush(guardado.capture());
        Usuario u = guardado.getValue();
        assertThat(u.getNombre()).isEqualTo("Ana");
        assertThat(u.getEmail()).isEqualTo("ana@b.com");
        assertThat(u.getPasswordHash()).isEqualTo("hash(1234567890)");
        assertThat(u.getRol()).isEqualTo(Rol.JUGADOR);
        assertThat(u.isActivo()).isTrue();
        assertThat(u.getEntrenador()).isSameAs(entrenadorEntidad);
        assertThat(r.rol()).isEqualTo(Rol.JUGADOR);
        assertThat(r.funciones()).isEqualTo(new UsuarioResponse.Funciones(false, false, false));
    }

    // ---------- crearEntrenador ----------

    private static CrearEntrenadorRequest nuevoEntrenador(String nombre, String apellido, String email, String password) {
        return new CrearEntrenadorRequest(nombre, apellido, email, password);
    }

    @Test
    void crearEntrenadorExigeRolAdmin() {
        for (UsuarioAutenticado otro : List.of(entrenador, jugador)) {
            assertThatThrownBy(() -> service.crearEntrenador(otro,
                    nuevoEntrenador("Ana", "Pérez", "a@b.com", "1234567890")))
                    .as(otro.rol().name())
                    .isInstanceOf(AccesoDenegadoException.class);
        }
        verify(usuarioRepository, never()).saveAndFlush(any());
    }

    @Test
    void crearEntrenadorRechazaCualquierCampoVacioONulo() {
        List<CrearEntrenadorRequest> incompletos = List.of(
                nuevoEntrenador(" ", "Pérez", "a@b.com", "1234567890"),
                nuevoEntrenador(null, "Pérez", "a@b.com", "1234567890"),
                nuevoEntrenador("Ana", " ", "a@b.com", "1234567890"),
                nuevoEntrenador("Ana", null, "a@b.com", "1234567890"),
                nuevoEntrenador("Ana", "Pérez", "", "1234567890"),
                nuevoEntrenador("Ana", "Pérez", "a@b.com", " "),
                nuevoEntrenador("Ana", "Pérez", "a@b.com", null));

        for (CrearEntrenadorRequest request : incompletos) {
            assertThatThrownBy(() -> service.crearEntrenador(admin, request))
                    .as(request.toString())
                    .isInstanceOf(DatosInvalidosException.class)
                    .hasMessage("Completa todos los campos.");
        }
        verify(usuarioRepository, never()).saveAndFlush(any());
    }

    @Test
    void crearEntrenadorRechazaEmailInvalido() {
        assertThatThrownBy(() -> service.crearEntrenador(admin, nuevoEntrenador("Ana", "Pérez", "sin-arroba", "1234567890")))
                .isInstanceOf(DatosInvalidosException.class)
                .hasMessage("Introduce un email válido.");
        verify(usuarioRepository, never()).saveAndFlush(any());
    }

    @Test
    void crearEntrenadorRechazaContrasenaDeNueveCaracteres() {
        assertThatThrownBy(() -> service.crearEntrenador(admin, nuevoEntrenador("Ana", "Pérez", "a@b.com", "123456789")))
                .isInstanceOf(DatosInvalidosException.class)
                .hasMessage("La contraseña debe tener al menos 10 caracteres.");
        verify(usuarioRepository, never()).saveAndFlush(any());
    }

    @Test
    void crearEntrenadorRechazaEmailDuplicadoSinDistinguirMayusculas() {
        when(usuarioRepository.existsByEmailIgnoreCase("a@b.com")).thenReturn(true);

        assertThatThrownBy(() -> service.crearEntrenador(admin, nuevoEntrenador("Ana", "Pérez", " A@B.COM ", "1234567890")))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("Ya existe un usuario con ese email.");
        verify(usuarioRepository, never()).saveAndFlush(any());
    }

    @Test
    void crearEntrenadorDa409SiChocaElIndiceUnico() {
        indiceUnicoRechazaElAlta();

        assertThatThrownBy(() -> service.crearEntrenador(admin, nuevoEntrenador("Ana", "Pérez", "a@b.com", "1234567890")))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("Ya existe un usuario con ese email.");
    }

    @Test
    void crearEntrenadorLoDejaActivoConContrasenaTemporal() {
        UsuarioResponse r = service.crearEntrenador(admin,
                nuevoEntrenador(" Ana ", " Pérez ", " ANA@B.com ", "1234567890"));

        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).saveAndFlush(guardado.capture());
        Usuario u = guardado.getValue();
        assertThat(u.getNombre()).isEqualTo("Ana");
        assertThat(u.getApellido()).isEqualTo("Pérez");
        assertThat(u.getEmail()).isEqualTo("ana@b.com");
        assertThat(u.getPasswordHash()).isEqualTo("hash(1234567890)");
        assertThat(u.getRol()).isEqualTo(Rol.ENTRENADOR);
        assertThat(u.isActivo()).isTrue();
        assertThat(u.isDebeCambiarPassword()).isTrue();
        assertThat(u.getEntrenador()).isNull();
        assertThat(r.rol()).isEqualTo(Rol.ENTRENADOR);
        assertThat(r.apellido()).isEqualTo("Pérez");
        assertThat(r.funciones()).isNull();
    }

    // ---------- listarJugadores ----------

    @Test
    void listarJugadoresExigeRolEntrenador() {
        assertThatThrownBy(() -> service.listarJugadores(jugador))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void listarJugadoresDevuelveLosDelEntrenadorEnElOrdenDelRepositorio() {
        when(usuarioRepository.findByRolAndEntrenadorIdOrderByNombreAsc(Rol.JUGADOR, ENTRENADOR_ID))
                .thenReturn(List.of(usuario(11, "Ana", Rol.JUGADOR), usuario(12, "Zoe", Rol.JUGADOR)));

        List<UsuarioResponse> r = service.listarJugadores(entrenador);

        assertThat(r).extracting(UsuarioResponse::nombre).containsExactly("Ana", "Zoe");
    }

    // ---------- buscarJugador ----------

    @Test
    void buscarJugadorVerificaLaLecturaYDevuelveElJugador() {
        Usuario j = usuario(JUGADOR_ID, "Ana", Rol.JUGADOR);
        when(usuarioRepository.findById(JUGADOR_ID)).thenReturn(Optional.of(j));

        UsuarioResponse r = service.buscarJugador(entrenador, JUGADOR_ID);

        verify(accesoJugadorService).verificarLectura(entrenador, JUGADOR_ID);
        assertThat(r.id()).isEqualTo(JUGADOR_ID);
    }

    @Test
    void buscarJugadorPropagaElAccesoDenegado() {
        doThrow(new AccesoDenegadoException("no")).when(accesoJugadorService).verificarLectura(entrenador, 99);

        assertThatThrownBy(() -> service.buscarJugador(entrenador, 99))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void buscarJugadorInexistenteDa404() {
        doThrow(new RecursoNoEncontradoException("no")).when(accesoJugadorService).verificarLectura(entrenador, 99);

        assertThatThrownBy(() -> service.buscarJugador(entrenador, 99))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    // ---------- actualizarFunciones ----------

    @Test
    void actualizarFuncionesVerificaEscrituraPlanYCambiaSoloLasEnviadas() {
        Usuario j = usuario(JUGADOR_ID, "Ana", Rol.JUGADOR);
        j.setUsaRpe(true);
        when(usuarioRepository.findById(JUGADOR_ID)).thenReturn(Optional.of(j));

        UsuarioResponse r = service.actualizarFunciones(
                entrenador, JUGADOR_ID, new FuncionesJugadorRequest(true, null, true));

        verify(accesoJugadorService).verificarEscrituraPlan(entrenador, JUGADOR_ID);
        assertThat(r.funciones()).isEqualTo(new UsuarioResponse.Funciones(true, true, true));
    }

    @Test
    void actualizarFuncionesSinCamposDa400() {
        assertThatThrownBy(() -> service.actualizarFunciones(
                entrenador, JUGADOR_ID, new FuncionesJugadorRequest(null, null, null)))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.actualizarFunciones(entrenador, JUGADOR_ID, null))
                .isInstanceOf(DatosInvalidosException.class);
    }

    @Test
    void actualizarFuncionesPropaga403Y409DeAcceso() {
        doThrow(new AccesoDenegadoException("no")).when(accesoJugadorService).verificarEscrituraPlan(admin, JUGADOR_ID);
        doThrow(new ConflictoException("desactivado"))
                .when(accesoJugadorService).verificarEscrituraPlan(entrenador, JUGADOR_ID);

        assertThatThrownBy(() -> service.actualizarFunciones(
                admin, JUGADOR_ID, new FuncionesJugadorRequest(true, false, false)))
                .isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> service.actualizarFunciones(
                entrenador, JUGADOR_ID, new FuncionesJugadorRequest(true, false, false)))
                .isInstanceOf(ConflictoException.class);
    }
}
