package com.entrenamiento.app_entrenamiento.controller;

import com.entrenamiento.app_entrenamiento.model.*;
import com.entrenamiento.app_entrenamiento.repository.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.init.*;
import com.entrenamiento.app_entrenamiento.util.*;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class RegistroController {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public RegistroController(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder) {

        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping("/registro")
    public String registro() {
        return "registro";
    }

    @PostMapping("/registro")
    public String crearUsuario(
            @RequestParam(required = false, defaultValue = "")
            String nombre,
            @RequestParam(required = false, defaultValue = "")
            String email,
            @RequestParam(required = false, defaultValue = "")
            String password,
            @RequestParam(required = false, defaultValue = "")
            String rol,
            Model model) {

        String nombreLimpio = nombre.trim();
        String emailLimpio = email.trim().toLowerCase();

        if (nombreLimpio.isBlank()
                || emailLimpio.isBlank()
                || password.isBlank()
                || rol.isBlank()) {
            return error(
                    model,
                    "Completa todos los campos.",
                    nombreLimpio,
                    emailLimpio,
                    rol);
        }

        if (!emailLimpio.matches(
                "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            return error(
                    model,
                    "Introduce un email válido.",
                    nombreLimpio,
                    emailLimpio,
                    rol);
        }

        if (password.length() < 8) {
            return error(
                    model,
                    "La contraseña debe tener al menos 8 caracteres.",
                    nombreLimpio,
                    emailLimpio,
                    rol);
        }

        if (usuarioRepository.existsByEmailIgnoreCase(emailLimpio)) {
            return error(
                    model,
                    "Ya existe un usuario con ese email.",
                    nombreLimpio,
                    emailLimpio,
                    rol);
        }

        Rol rolSeleccionado;

        try {
            rolSeleccionado = Rol.valueOf(rol);
        } catch (IllegalArgumentException exception) {
            return error(
                    model,
                    "Selecciona un rol válido.",
                    nombreLimpio,
                    emailLimpio,
                    rol);
        }

        Usuario usuario = new Usuario(
                nombreLimpio,
                emailLimpio,
                passwordEncoder.encode(password),
                rolSeleccionado,
                true);

        usuarioRepository.save(usuario);

        return "redirect:/login?registro";
    }

    private String error(
            Model model,
            String mensaje,
            String nombre,
            String email,
            String rol) {

        model.addAttribute("error", mensaje);
        model.addAttribute("nombre", nombre);
        model.addAttribute("email", email);
        model.addAttribute("rol", rol);
        return "registro";
    }
}