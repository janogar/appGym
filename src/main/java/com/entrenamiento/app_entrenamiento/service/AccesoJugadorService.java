package com.entrenamiento.app_entrenamiento.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

// Propiedad de los recursos de un jugador, sin sesión (decisión 41).
// Un id inexistente da 404; un id ajeno, 403 (decisión 40). Un jugador
// desactivado queda en modo lectura (decisiones 14 y 82): las escrituras dan 409.
@Service
@Transactional(readOnly = true)
public class AccesoJugadorService {

    private final UsuarioRepository usuarioRepository;

    public AccesoJugadorService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    // Lectura (plan, resultados, RM, progreso): el propio jugador, su entrenador
    // o el ADMIN, que lee sin verificar propiedad (decisión 13). El ADMIN no
    // escribe: las otras dos verificaciones le siguen dando 403.
    public void verificarLectura(UsuarioAutenticado usuario, int jugadorId) {
        Usuario jugador = cargarJugador(jugadorId);
        if (usuario.rol() == Rol.ADMIN) {
            return;
        }
        if (!esElPropioJugador(usuario, jugadorId) && !esSuEntrenador(usuario, jugador)) {
            throw denegado();
        }
    }

    // Escritura del plan (días, ejercicios, configuración, semanas): su entrenador.
    public void verificarEscrituraPlan(UsuarioAutenticado usuario, int jugadorId) {
        Usuario jugador = cargarJugador(jugadorId);
        if (!esSuEntrenador(usuario, jugador)) {
            throw denegado();
        }
        verificarActivo(jugador);
    }

    // Escritura de resultados, RM y comentarios: el propio jugador.
    public void verificarEscrituraPropia(UsuarioAutenticado usuario, int jugadorId) {
        Usuario jugador = cargarJugador(jugadorId);
        if (!esElPropioJugador(usuario, jugadorId)) {
            throw denegado();
        }
        verificarActivo(jugador);
    }

    // Desactivar y reactivar (decisiones 10 y 82): su entrenador o el ADMIN.
    // Devuelve el jugador para cambiarlo.
    public Usuario cargarParaGestion(UsuarioAutenticado usuario, int jugadorId) {
        Usuario jugador = cargarJugador(jugadorId);
        if (usuario.rol() != Rol.ADMIN && !esSuEntrenador(usuario, jugador)) {
            throw denegado();
        }
        return jugador;
    }

    private static void verificarActivo(Usuario jugador) {
        if (!jugador.isActivo()) {
            throw new ConflictoException("El jugador está desactivado: sus datos son solo de lectura.");
        }
    }

    private Usuario cargarJugador(int jugadorId) {
        return usuarioRepository.findById(jugadorId)
                .filter(u -> u.getRol() == Rol.JUGADOR)
                .orElseThrow(() -> new RecursoNoEncontradoException("Jugador no encontrado"));
    }

    private boolean esElPropioJugador(UsuarioAutenticado usuario, int jugadorId) {
        return usuario.rol() == Rol.JUGADOR && usuario.id() == jugadorId;
    }

    private boolean esSuEntrenador(UsuarioAutenticado usuario, Usuario jugador) {
        Usuario entrenador = jugador.getEntrenador();
        return usuario.rol() == Rol.ENTRENADOR
                && entrenador != null
                && entrenador.getId() == usuario.id();
    }

    private AccesoDenegadoException denegado() {
        return new AccesoDenegadoException("No tenés acceso a este jugador");
    }
}
