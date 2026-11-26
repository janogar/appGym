package com.entrenamiento.app_entrenamiento.service;

import java.util.List;
import java.util.regex.Pattern;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.CrearJugadorRequest;
import com.entrenamiento.app_entrenamiento.dto.RegistroRequest;
import com.entrenamiento.app_entrenamiento.dto.UsuarioResponse;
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
    private static final int PASSWORD_MINIMA = 8;

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final EntrenamientoService entrenamientoService;
    private final AccesoJugadorService accesoJugadorService;

    public UsuarioService(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            EntrenamientoService entrenamientoService,
            AccesoJugadorService accesoJugadorService) {

        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.entrenamientoService = entrenamientoService;
        this.accesoJugadorService = accesoJugadorService;
    }

    public UsuarioResponse buscarPorId(int id) {
        return usuarioRepository.findById(id)
                .map(UsuarioMapper::aResponse)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
    }

    // Registro público. Hoy acepta cualquier rol, también ENTRENADOR:
    // es un bloqueante conocido que se cierra en el paso 4 (decisión 42).
    @Transactional
    public UsuarioResponse registrar(RegistroRequest request) {
        String nombre = limpiar(request.nombre());
        String email = limpiar(request.email()).toLowerCase();
        String password = request.password() == null ? "" : request.password();
        String rolTexto = limpiar(request.rol());

        if (nombre.isBlank() || email.isBlank() || password.isBlank() || rolTexto.isBlank()) {
            throw new DatosInvalidosException("Completa todos los campos.");
        }
        validarEmail(email);
        validarPassword(password);
        Rol rol = parsearRol(rolTexto);
        validarEmailLibre(email);

        Usuario usuario = new Usuario(nombre, email, passwordEncoder.encode(password), rol, true);
        return UsuarioMapper.aResponse(usuarioRepository.save(usuario));
    }

    // Alta de un jugador por su entrenador. El alta y los cinco días van en
    // la misma transacción: si falla la creación de los días, no queda el jugador.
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
        usuarioRepository.save(jugador);
        entrenamientoService.crearEntrenamientosParaJugador(jugador);

        return UsuarioMapper.aResponse(jugador);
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

    // Lectura: el propio jugador o su entrenador (decisión 41).
    public UsuarioResponse buscarJugador(UsuarioAutenticado autenticado, int jugadorId) {
        accesoJugadorService.verificarLectura(autenticado, jugadorId);
        return buscarPorId(jugadorId);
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

    private static void validarPassword(String password) {
        if (password.length() < PASSWORD_MINIMA) {
            throw new DatosInvalidosException("La contraseña debe tener al menos 8 caracteres.");
        }
    }

    private static Rol parsearRol(String rolTexto) {
        Rol rol;
        try {
            rol = Rol.valueOf(rolTexto);
        } catch (IllegalArgumentException e) {
            throw new DatosInvalidosException("Selecciona un rol válido.");
        }
        // El ADMIN no se registra: se crea al arrancar (decisión 6).
        if (rol == Rol.ADMIN) {
            throw new DatosInvalidosException("Selecciona un rol válido.");
        }
        return rol;
    }

    private void validarEmailLibre(String email) {
        if (usuarioRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictoException("Ya existe un usuario con ese email.");
        }
    }
}
