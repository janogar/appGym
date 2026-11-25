package com.entrenamiento.app_entrenamiento.api;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.CrearJugadorRequest;
import com.entrenamiento.app_entrenamiento.dto.RegistroRequest;
import com.entrenamiento.app_entrenamiento.dto.UsuarioResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.UsuarioService;

@RestController
@RequestMapping("/api")
public class UsuarioController {

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    // Público (ver SecurityConfig).
    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse registrar(@RequestBody RegistroRequest request) {
        return usuarioService.registrar(request);
    }

    // Jugadores del entrenador autenticado, por nombre.
    @GetMapping("/jugadores")
    public List<UsuarioResponse> listarJugadores(@AuthenticationPrincipal UsuarioPrincipal principal) {
        return usuarioService.listarJugadores(principal.usuarioAutenticado());
    }

    @PostMapping("/jugadores")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse crearJugador(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @RequestBody CrearJugadorRequest request) {
        return usuarioService.crearJugador(principal.usuarioAutenticado(), request);
    }

    @GetMapping("/jugadores/{id}")
    public UsuarioResponse jugador(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id) {
        return usuarioService.buscarJugador(principal.usuarioAutenticado(), id);
    }
}
