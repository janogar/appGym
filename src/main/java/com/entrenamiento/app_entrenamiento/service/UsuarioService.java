package com.entrenamiento.app_entrenamiento.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.regex.Pattern;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.CrearEntrenadorRequest;
import com.entrenamiento.app_entrenamiento.dto.CrearJugadorRequest;
import com.entrenamiento.app_entrenamiento.dto.FuncionesJugadorRequest;
import com.entrenamiento.app_entrenamiento.dto.RegistroRequest;
import com.entrenamiento.app_entrenamiento.dto.UsuarioAdminResponse;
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
import com.entrenamiento.app_entrenamiento.service.mapper.UsuarioMapper;

@Service
@Transactional(readOnly = true)
public class UsuarioService {

    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final int PASSWORD_MINIMA = 10;

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final AccesoJugadorService accesoJugadorService;
    private final CodigoInvitacionService codigoInvitacionService;
    private final Clock clock;

    public UsuarioService(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            AccesoJugadorService accesoJugadorService,
            CodigoInvitacionService codigoInvitacionService,
            Clock clock) {

        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.accesoJugadorService = accesoJugadorService;
        this.codigoInvitacionService = codigoInvitacionService;
        this.clock = clock;
    }

    public UsuarioResponse buscarPorId(int id) {
        return usuarioRepository.findById(id)
                .map(UsuarioMapper::aResponse)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
    }

    // Registro público con código de invitación (decisiones 7 y 16). Crea
    // siempre un JUGADOR del entrenador del código, sin plan hasta que su
    // entrenador le asigne uno (decisión 78), y marca el código como usado.
    // Todo va en la misma transacción: si el código ya no sirve al marcarlo,
    // no queda el jugador.
    @Transactional
    public UsuarioResponse registrar(RegistroRequest request) {
        String nombre = limpiar(request.nombre());
        String apellido = limpiar(request.apellido());
        String email = limpiar(request.email()).toLowerCase();
        String password = request.password() == null ? "" : request.password();
        String codigoTexto = limpiar(request.codigo());

        if (nombre.isBlank() || apellido.isBlank() || email.isBlank()
                || password.isBlank() || codigoTexto.isBlank()) {
            throw new DatosInvalidosException("Completa todos los campos.");
        }
        validarEmail(email);
        validarPassword(password);
        CodigoInvitacion codigo = codigoInvitacionService.vigente(codigoTexto);
        validarEmailLibre(email);

        Usuario jugador = new Usuario(nombre, email, passwordEncoder.encode(password), Rol.JUGADOR, true);
        jugador.setApellido(apellido);
        jugador.setEntrenador(codigo.getEntrenador());
        guardarNuevo(jugador);
        codigoInvitacionService.marcarUsado(codigo, jugador);

        return UsuarioMapper.aResponse(jugador);
    }

    // Alta de un jugador por su entrenador. El jugador nace sin plan hasta
    // que su entrenador le asigne uno (decisión 78), y con la contraseña que
    // eligió el entrenador como temporal: debeCambiarPassword=true (decisión 103).
    @Transactional
    public UsuarioResponse crearJugador(UsuarioAutenticado autenticado, CrearJugadorRequest request) {
        Usuario entrenador = cargarEntrenador(autenticado);

        String nombre = limpiar(request.nombre());
        String email = limpiar(request.email()).toLowerCase();
        String password = request.password() == null ? "" : request.password();

        if (nombre.isBlank() || email.isBlank() || !EMAIL.matcher(email).matches()) {
            throw new DatosInvalidosException("Introduce un nombre y un email válido.");
        }
        validarPassword(password);
        validarEmailLibre(email);

        Usuario jugador = new Usuario(nombre, email, passwordEncoder.encode(password), Rol.JUGADOR, true);
        jugador.setEntrenador(entrenador);
        jugador.setDebeCambiarPassword(true);
        guardarNuevo(jugador);

        return UsuarioMapper.aResponse(jugador);
    }

    // Alta de un entrenador por el ADMIN (decisión 56). La contraseña es
    // temporal: el entrenador queda con debeCambiarPassword=true (sección 5).
    @Transactional
    public UsuarioResponse crearEntrenador(UsuarioAutenticado autenticado, CrearEntrenadorRequest request) {
        if (autenticado.rol() != Rol.ADMIN) {
            throw new AccesoDenegadoException("Solo un administrador puede hacer esto");
        }

        String nombre = limpiar(request.nombre());
        String apellido = limpiar(request.apellido());
        String email = limpiar(request.email()).toLowerCase();
        String password = request.password() == null ? "" : request.password();

        if (nombre.isBlank() || apellido.isBlank() || email.isBlank() || password.isBlank()) {
            throw new DatosInvalidosException("Completa todos los campos.");
        }
        validarEmail(email);
        validarPassword(password);
        validarEmailLibre(email);

        Usuario entrenador = new Usuario(nombre, email, passwordEncoder.encode(password), Rol.ENTRENADOR, true);
        entrenador.setApellido(apellido);
        entrenador.setDebeCambiarPassword(true);
        guardarNuevo(entrenador);

        return UsuarioMapper.aResponse(entrenador);
    }

    // Jugadores del entrenador autenticado, ordenados por nombre.
    public List<UsuarioResponse> listarJugadores(UsuarioAutenticado autenticado) {
        Usuario entrenador = cargarEntrenador(autenticado);
        return usuarioRepository
                .findByRolAndEntrenadorIdOrderByNombreAsc(Rol.JUGADOR, entrenador.getId())
                .stream()
                .map(UsuarioMapper::aResponse)
                .toList();
    }

    // Listado del ADMIN (decisión 109): todas las cuentas, también las
    // desactivadas, por nombre, apellido e id. rol y entrenadorId son filtros
    // opcionales y combinables; entrenadorId tiene que ser de un entrenador
    // (404 si no). Sin paginación y sin auditar la lectura.
    public List<UsuarioAdminResponse> listarParaAdmin(UsuarioAutenticado autenticado, Rol rol, Integer entrenadorId) {
        if (autenticado.rol() != Rol.ADMIN) {
            throw new AccesoDenegadoException("Solo un administrador puede hacer esto");
        }
        if (entrenadorId != null && usuarioRepository.findById(entrenadorId)
                .filter(entrenador -> entrenador.getRol() == Rol.ENTRENADOR)
                .isEmpty()) {
            throw new RecursoNoEncontradoException("Entrenador no encontrado");
        }

        Instant ahora = clock.instant();
        return usuarioRepository.findAll(Sort.by("nombre", "apellido", "id")).stream()
                .filter(usuario -> rol == null || usuario.getRol() == rol)
                .filter(usuario -> entrenadorId == null || (usuario.getEntrenador() != null
                        && usuario.getEntrenador().getId() == entrenadorId))
                .map(usuario -> UsuarioMapper.aAdminResponse(usuario, ahora))
                .toList();
    }

    // Lectura: el propio jugador o su entrenador (decisión 41).
    public UsuarioResponse buscarJugador(UsuarioAutenticado autenticado, int jugadorId) {
        accesoJugadorService.verificarLectura(autenticado, jugadorId);
        return buscarPorId(jugadorId);
    }

    // Activa o desactiva funciones de un jugador (decisión 127): solo su entrenador.
    @Transactional
    public UsuarioResponse actualizarFunciones(
            UsuarioAutenticado autenticado, int jugadorId, FuncionesJugadorRequest request) {
        accesoJugadorService.verificarEscrituraPlan(autenticado, jugadorId);
        if (request == null || (request.pesoCorporal() == null && request.rpe() == null && request.clips() == null)) {
            throw new DatosInvalidosException("Indicá al menos una función para actualizar.");
        }
        Usuario jugador = usuarioRepository.findById(jugadorId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Jugador no encontrado"));
        if (request.pesoCorporal() != null) {
            jugador.setUsaPesoCorporal(request.pesoCorporal());
        }
        if (request.rpe() != null) {
            jugador.setUsaRpe(request.rpe());
        }
        if (request.clips() != null) {
            jugador.setUsaClips(request.clips());
        }
        return UsuarioMapper.aResponse(jugador);
    }

    private Usuario cargarEntrenador(UsuarioAutenticado autenticado) {
        if (autenticado.rol() != Rol.ENTRENADOR) {
            throw new AccesoDenegadoException("Solo un entrenador puede hacer esto");
        }
        return usuarioRepository.findById(autenticado.id())
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
    }

    private static String limpiar(String texto) {
        return texto == null ? "" : texto.trim();
    }

    private static void validarEmail(String email) {
        if (!EMAIL.matcher(email).matches()) {
            throw new DatosInvalidosException("Introduce un email válido.");
        }
    }

    static void validarPassword(String password) {
        if (password.length() < PASSWORD_MINIMA) {
            throw new DatosInvalidosException("La contraseña debe tener al menos " + PASSWORD_MINIMA + " caracteres.");
        }
    }

    private void validarEmailLibre(String email) {
        if (usuarioRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictoException("Ya existe un usuario con ese email.");
        }
    }

    // validarEmailLibre no alcanza con dos altas simultáneas: el índice único
    // de V8 rechaza la segunda. El flush lleva el INSERT a la base acá, para
    // devolver el mismo 409 en lugar de un 500.
    private void guardarNuevo(Usuario usuario) {
        try {
            usuarioRepository.saveAndFlush(usuario);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictoException("Ya existe un usuario con ese email.");
        }
    }
}
