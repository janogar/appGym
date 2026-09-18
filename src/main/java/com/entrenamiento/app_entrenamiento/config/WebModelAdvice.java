package com.entrenamiento.app_entrenamiento.config;

import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class WebModelAdvice {

    private final UsuarioRepository usuarioRepository;

    public WebModelAdvice(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    @ModelAttribute
    public void agregarDatosDeNavegacion(Model model) {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {
            return;
        }

        Usuario usuario = usuarioRepository
                .findByEmail(authentication.getName())
                .orElse(null);

        if (usuario == null) {
            return;
        }

        model.addAttribute("usuarioNombre", usuario.getNombre());
        model.addAttribute("rol", usuario.getRol());
    }
}
