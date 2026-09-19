package com.entrenamiento.app_entrenamiento.controller;

import com.entrenamiento.app_entrenamiento.model.*;
import com.entrenamiento.app_entrenamiento.repository.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.init.*;
import com.entrenamiento.app_entrenamiento.util.*;

import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

@Controller
public class JugadorController {

        private final UsuarioRepository usuarioRepository;
        private final PasswordEncoder passwordEncoder;
        private final EntrenamientoService entrenamientoService;
        private final ResultadoSerieService resultadoSerieService;
        private final RegistroRMRepository registroRMRepository;

        public JugadorController(
                        UsuarioRepository usuarioRepository,
                        PasswordEncoder passwordEncoder,
                        EntrenamientoService entrenamientoService,
                        ResultadoSerieService resultadoSerieService,
                        RegistroRMRepository registroRMRepository) {

                this.usuarioRepository = usuarioRepository;
                this.passwordEncoder = passwordEncoder;
                this.entrenamientoService = entrenamientoService;
                this.resultadoSerieService = resultadoSerieService;
                this.registroRMRepository = registroRMRepository;
        }

        @GetMapping("/jugadores")
        public String jugadores(Model model) {

                Usuario entrenador = entrenadorAutenticado();

                List<Usuario> jugadores = usuarioRepository
                                .findByRolAndEntrenadorIdOrderByNombreAsc(
                                                Rol.JUGADOR,
                                                entrenador.getId());

                model.addAttribute("jugadores", jugadores);
                return "jugadores";
        }

        @GetMapping("/jugadores/nuevo")
        public String nuevoJugador() {
                return "nuevo-jugador";
        }

        @PostMapping("/jugadores/nuevo")
        public String crearJugador(
                        @RequestParam String nombre,
                        @RequestParam String email,
                        @RequestParam String password,
                        Model model) {

                String nombreLimpio = nombre == null ? "" : nombre.trim();
                String emailLimpio = email == null
                                ? ""
                                : email.trim().toLowerCase();

                if (nombreLimpio.isBlank()
                                || emailLimpio.isBlank()
                                || !emailLimpio.matches(
                                                "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
                        return errorNuevoJugador(
                                        model,
                                        "Introduce un nombre y un email válido.",
                                        nombreLimpio,
                                        emailLimpio);
                }

                if (password == null || password.length() < 8) {
                        return errorNuevoJugador(
                                        model,
                                        "La contraseña debe tener al menos 8 caracteres.",
                                        nombreLimpio,
                                        emailLimpio);
                }

                if (usuarioRepository.existsByEmailIgnoreCase(emailLimpio)) {
                        return errorNuevoJugador(
                                        model,
                                        "Ya existe un usuario con ese email.",
                                        nombreLimpio,
                                        emailLimpio);
                }

                Usuario jugador = new Usuario(
                                nombreLimpio,
                                emailLimpio,
                                passwordEncoder.encode(password),
                                Rol.JUGADOR,
                                true);

                jugador.setEntrenador(entrenadorAutenticado());
                usuarioRepository.save(jugador);
                entrenamientoService.crearEntrenamientosParaJugador(jugador);

                return "redirect:/jugadores";
        }

        @GetMapping("/jugadores/{id}")
        public String jugador(
                        @PathVariable int id,
                        Model model,
                        HttpSession session) {

                Usuario entrenador = entrenadorAutenticado();

                Usuario jugador = usuarioRepository
                                .findByIdAndRolAndEntrenadorId(
                                                id,
                                                Rol.JUGADOR,
                                                entrenador.getId())
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.FORBIDDEN));

                session.setAttribute("jugadorSeleccionadoId", jugador.getId());

                model.addAttribute("jugador", jugador);

                return "jugador";
        }

        @GetMapping("/jugadores/{id}/estadisticas")
        public String estadisticasJugador(
                        @PathVariable int id,
                        Model model) {

                Usuario entrenador = entrenadorAutenticado();

                Usuario jugador = usuarioRepository
                                .findByIdAndRolAndEntrenadorId(
                                                id,
                                                Rol.JUGADOR,
                                                entrenador.getId())
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.FORBIDDEN));

                List<ResultadoSerie> resultados = resultadoSerieService.obtenerTodas(jugador);

                model.addAttribute("jugador", jugador);

                model.addAttribute(
                                "resultados",
                                resultados);

                model.addAttribute(
                                "cantidadSeries",
                                resultados.size());

                model.addAttribute(
                                "cantidadEjercicios",
                                resultadoSerieService.contarEjerciciosDistintos(
                                                resultados));

                model.addAttribute(
                                "volumenTotal",
                                resultadoSerieService.calcularVolumen(
                                                resultados));

                model.addAttribute(
                                "pesoMaximo",
                                resultadoSerieService.calcularPesoMaximo(
                                                resultados));

                return "estadisticas";
        }

        @GetMapping("/jugadores/{id}/rm")
        public String rmJugador(
                        @PathVariable int id,
                        Model model) {

                Usuario entrenador = entrenadorAutenticado();

                Usuario jugador = usuarioRepository
                                .findByIdAndRolAndEntrenadorId(
                                                id,
                                                Rol.JUGADOR,
                                                entrenador.getId())
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.FORBIDDEN));

                List<RegistroRM> registros = registroRMRepository
                                .findByJugadorIdOrderByFechaAscIdAsc(jugador.getId());

                Map<Integer, Ejercicio> ejerciciosRM = new LinkedHashMap<>();
                Map<Integer, List<RegistroRM>> registrosPorEjercicio = new LinkedHashMap<>();

                for (RegistroRM registro : registros) {
                        int ejercicioId = registro.getEjercicio().getId();
                        ejerciciosRM.putIfAbsent(ejercicioId, registro.getEjercicio());
                        registrosPorEjercicio
                                        .computeIfAbsent(ejercicioId, k -> new java.util.ArrayList<>())
                                        .add(registro);
                }

                model.addAttribute("jugador", jugador);
                model.addAttribute("ejerciciosRM", ejerciciosRM.values());
                model.addAttribute("registrosPorEjercicio", registrosPorEjercicio);

                return "rm-jugador";
        }

        @GetMapping("/jugadores/{id}/entrenamientos")
        public String seleccionarJugador(
                        @PathVariable int id,
                        HttpSession session) {

                Usuario entrenador = entrenadorAutenticado();

                Usuario jugador = usuarioRepository
                                .findByIdAndRolAndEntrenadorId(
                                                id, Rol.JUGADOR, entrenador.getId())
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.FORBIDDEN));

                entrenamientoService.crearEntrenamientosParaJugador(jugador);
                session.setAttribute("jugadorSeleccionadoId", jugador.getId());

                return "redirect:/";
        }

        private Usuario entrenadorAutenticado() {

                Authentication authentication = SecurityContextHolder
                                .getContext()
                                .getAuthentication();

                Usuario usuario = usuarioRepository
                                .findByEmail(authentication.getName())
                                .orElseThrow();

                if (usuario.getRol() != Rol.ENTRENADOR) {
                        throw new ResponseStatusException(HttpStatus.FORBIDDEN);
                }

                return usuario;
        }

        private String errorNuevoJugador(
                        Model model,
                        String mensaje,
                        String nombre,
                        String email) {

                model.addAttribute("error", mensaje);
                model.addAttribute("nombre", nombre);
                model.addAttribute("email", email);
                return "nuevo-jugador";
        }

}