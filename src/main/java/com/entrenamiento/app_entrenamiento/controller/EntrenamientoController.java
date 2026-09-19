package com.entrenamiento.app_entrenamiento.controller;

import com.entrenamiento.app_entrenamiento.model.*;
import com.entrenamiento.app_entrenamiento.repository.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.init.*;
import com.entrenamiento.app_entrenamiento.util.*;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import jakarta.servlet.http.HttpSession;

@Controller
public class EntrenamientoController {

    private final EntrenamientoService entrenamientoService;
    private final ResultadoSerieService resultadoSerieService;
    private final UsuarioRepository usuarioRepository;
    private final SemanaEntrenamientoService semanaEntrenamientoService;

    // Constructor e inyección
    @Autowired
    public EntrenamientoController(
            EntrenamientoService entrenamientoService,
            ResultadoSerieService resultadoSerieService,
            UsuarioRepository usuarioRepository,
            SemanaEntrenamientoService semanaEntrenamientoService) {

        this.entrenamientoService = entrenamientoService;
        this.resultadoSerieService = resultadoSerieService;
        this.usuarioRepository = usuarioRepository;
        this.semanaEntrenamientoService = semanaEntrenamientoService;
    }

    // ==========================================
    // INICIO
    // ==========================================

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    // Muestra el inicio
    @GetMapping("/")
    public String inicio(Model model, HttpSession session) {

        Usuario usuario = usuarioAutenticado();

        model.addAttribute("nombre", usuario.getNombre());
        model.addAttribute("rol", usuario.getRol());

        if (usuario.getRol() == Rol.ENTRENADOR) {

            Integer jugadorId = (Integer) session.getAttribute("jugadorSeleccionadoId");

            // El entrenador todavía no seleccionó un jugador
            if (jugadorId == null) {
                model.addAttribute("jugadorSeleccionado", null);
                model.addAttribute("entrenamientos", List.of());
                return "index";
            }

            Usuario jugador = obtenerJugadorDelEntrenador(jugadorId, usuario);

            // El jugador seleccionado ya no existe
            // o no pertenece a este entrenador
            if (jugador == null) {
                session.removeAttribute("jugadorSeleccionadoId");
                model.addAttribute("jugadorSeleccionado", null);
                model.addAttribute("entrenamientos", List.of());
                return "index";
            }

            entrenamientoService.crearEntrenamientosParaJugador(jugador);

            model.addAttribute(
                    "jugadorSeleccionado",
                    jugador);

            model.addAttribute(
                    "entrenamientos",
                    entrenamientoService.obtenerEntrenamientos(jugador));

            return "index";
        }

        // Jugador normal
        model.addAttribute(
                "entrenamientos",
                entrenamientoService.obtenerEntrenamientos(usuario));

        return "index";
    }

    // ==========================================
    // SEMANAS
    // ==========================================

    // Inicia una nueva semana para el jugador seleccionado
    @PostMapping("/semana/nueva")
    public String nuevaSemana(
            HttpSession session) {

        Usuario entrenador = usuarioAutenticado();

        if (entrenador.getRol() != Rol.ENTRENADOR) {
            return "redirect:/";
        }

        Integer jugadorId = (Integer) session.getAttribute(
                "jugadorSeleccionadoId");

        if (jugadorId == null) {
            return "redirect:/jugadores";
        }

        Usuario jugador = obtenerJugadorDelEntrenador(
                jugadorId,
                entrenador);

        if (jugador == null) {
            session.removeAttribute(
                    "jugadorSeleccionadoId");

            return "redirect:/jugadores";
        }

        semanaEntrenamientoService
                .iniciarNuevaSemana(jugador);

        return "redirect:/";
    }

    // ==========================================
    // ENTRENAMIENTOS
    // ==========================================

    // Muestra un día
    @GetMapping("/dia/{numero}")
    public String verDia(
            @PathVariable int numero,
            Model model) {

        Usuario usuario = usuarioAutenticado();

        List<Entrenamiento> entrenamientos;

        if (usuario.getRol() == Rol.JUGADOR) {
            entrenamientos = entrenamientoService.obtenerEntrenamientos(usuario);
        } else {
            Usuario jugador = jugadorSeleccionado(usuario, null);
            if (jugador == null) {
                return "redirect:/jugadores";
            }
            entrenamientos = entrenamientoService.obtenerEntrenamientos(jugador);
            model.addAttribute("jugadorSeleccionado", jugador);
        }

        Entrenamiento entrenamientoSeleccionado = null;

        for (Entrenamiento entrenamiento : entrenamientos) {

            if (entrenamiento.getDia() == numero) {

                entrenamientoSeleccionado = entrenamiento;
                break;
            }
        }

        if (entrenamientoSeleccionado == null) {
            return "redirect:/";
        }

        model.addAttribute("nombre", usuario.getNombre());
        model.addAttribute("rol", usuario.getRol());
        model.addAttribute(
                "entrenamiento",
                entrenamientoSeleccionado);
        if (usuario.getRol() == Rol.JUGADOR) {
            model.addAttribute("jugador", entrenamientoService.crearJugador(usuario));
        } else {
            Usuario jugadorSeleccionado = jugadorSeleccionado(usuario, null);
            model.addAttribute("jugador", entrenamientoService.crearJugador(jugadorSeleccionado));
        }
        model.addAttribute(
                "seriesCompletadas",
                usuario.getRol() == Rol.JUGADOR
                        ? entrenamientoService.obtenerSeriesCompletadasHoy(
                                usuario,
                                entrenamientoSeleccionado)
                        : entrenamientoService.obtenerSeriesCompletadasHoy(
                                entrenamientoSeleccionado));
        model.addAttribute(
                "seriesTotales",
                entrenamientoService.obtenerTotalSeries(
                        entrenamientoSeleccionado));
        model.addAttribute("fechaSesion", java.time.LocalDate.now());

        return "dia";
    }

    // Muestra el resumen del entrenamiento
    @GetMapping("/dia/{dia}/resumen")
    public String resumenEntrenamiento(
            @PathVariable int dia,
            Model model) {

        Entrenamiento entrenamientoSeleccionado = null;

        Usuario usuario = usuarioAutenticado();

        List<Entrenamiento> entrenamientosResumen;
        if (usuario.getRol() == Rol.JUGADOR) {
            entrenamientosResumen = entrenamientoService.obtenerEntrenamientos(usuario);
        } else {
            Usuario jugador = jugadorSeleccionado(usuario, null);
            if (jugador == null)
                return "redirect:/jugadores";
            entrenamientosResumen = entrenamientoService.obtenerEntrenamientos(jugador);
        }

        for (Entrenamiento entrenamiento : entrenamientosResumen) {

            if (entrenamiento.getDia() == dia) {
                entrenamientoSeleccionado = entrenamiento;
                break;
            }
        }

        if (entrenamientoSeleccionado == null) {
            return "redirect:/";
        }

        java.time.LocalDate fecha = java.time.LocalDate.now();

        long seriesCompletadas;
        if (usuario.getRol() == Rol.JUGADOR) {
            seriesCompletadas = entrenamientoService.obtenerSeriesCompletadasHoy(
                    usuario, entrenamientoSeleccionado);
        } else {
            Usuario jugador = jugadorSeleccionado(usuario, null);
            seriesCompletadas = entrenamientoService.obtenerSeriesCompletadasHoy(
                    jugador, entrenamientoSeleccionado);
        }

        int seriesTotales = entrenamientoService.obtenerTotalSeries(
                entrenamientoSeleccionado);

        List<ResultadoSerie> resultados;
        if (usuario.getRol() == Rol.JUGADOR) {
            resultados = resultadoSerieService.obtenerPorDiaYFecha(
                    usuario, dia, fecha);
        } else {
            Usuario jugador = jugadorSeleccionado(usuario, null);
            resultados = resultadoSerieService.obtenerPorDiaYFecha(
                    jugador, dia, fecha);
        }

        double porcentajeCompletado = seriesTotales == 0
                ? 0
                : seriesCompletadas * 100.0 / seriesTotales;

        model.addAttribute(
                "entrenamiento",
                entrenamientoSeleccionado);
        model.addAttribute("fechaSesion", fecha);
        model.addAttribute("seriesCompletadas", seriesCompletadas);
        model.addAttribute("seriesTotales", seriesTotales);
        model.addAttribute(
                "porcentajeCompletado",
                porcentajeCompletado);
        model.addAttribute(
                "seriesPendientes",
                Math.max(seriesTotales - seriesCompletadas, 0));
        model.addAttribute(
                "ejerciciosRealizados",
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

        return "resumen-entrenamiento";
    }

    // ==========================================
    // EJERCICIOS
    // ==========================================

    // Muestra ejercicios
    @GetMapping("/ejercicios")
    public String verEjercicios(Model model) {

        Usuario usuario = usuarioAutenticado();

        List<Ejercicio> ejercicios = entrenamientoService.obtenerEjercicios();

        model.addAttribute("ejercicios", ejercicios);

        model.addAttribute("nombre", usuario.getNombre());

        model.addAttribute("rol", usuario.getRol());

        return "ejercicios";
    }

    // Muestra ejercicios para un día
    @GetMapping("/dia/{dia}/ejercicios")
    public String ejerciciosParaDia(
            @PathVariable int dia,
            Model model) {

        Usuario usuario = usuarioAutenticado();

        if (usuario.getRol() == Rol.ENTRENADOR
                && jugadorSeleccionado(usuario, null) == null) {
            return "redirect:/jugadores";
        }

        List<Ejercicio> ejercicios = entrenamientoService.obtenerEjercicios();
        model.addAttribute("ejercicios", ejercicios);
        model.addAttribute("dia", dia);

        return "ejercicios-dia";
    }

    // Agrega ejercicio a un día
    @PostMapping("/dia/{dia}/ejercicios/agregar")
    public String agregarEjercicio(
            @PathVariable int dia,
            @RequestParam int ejercicioId) {

        Usuario usuario = usuarioAutenticado();

        if (usuario.getRol() == Rol.ENTRENADOR) {
            Usuario jugador = jugadorSeleccionado(usuario, null);
            if (jugador == null) {
                return "redirect:/jugadores";
            }
            entrenamientoService.agregarEjercicioAlDia(
                    jugador, dia, ejercicioId);
        } else {
            entrenamientoService.agregarEjercicioAlDia(
                    dia, ejercicioId);
        }

        return "redirect:/dia/" + dia;
    }

    // Consulta desde la vista si una serie ya se completó hoy
    public boolean serieCompletadaHoy(
            int ejercicioEntrenamientoId,
            int dia,
            int bloque,
            int serie) {

        Usuario usuario = usuarioAutenticado();

        if (usuario.getRol() == Rol.JUGADOR) {
            return entrenamientoService.serieCompletadaHoy(
                    usuario,
                    ejercicioEntrenamientoId,
                    dia,
                    bloque,
                    serie);
        }

        Usuario jugador = jugadorSeleccionado(usuario, null);
        if (jugador == null) {
            return false;
        }

        return entrenamientoService.serieCompletadaHoy(
                jugador,
                ejercicioEntrenamientoId,
                dia,
                bloque,
                serie);
    }

    // Elimina ejercicio de un día
    @PostMapping("/dia/{dia}/ejercicio/{id}/eliminar")
    public String eliminarEjercicio(
            @PathVariable int dia,
            @PathVariable int id) {

        Usuario usuario = usuarioAutenticado();

        if (usuario.getRol() == Rol.ENTRENADOR) {
            Usuario jugador = jugadorSeleccionado(usuario, null);
            if (jugador == null)
                return "redirect:/jugadores";
            entrenamientoService.eliminarEjercicioDelDia(jugador, dia, id);
        } else {
            entrenamientoService.eliminarEjercicioDelDia(dia, id);
        }

        return "redirect:/dia/" + dia;
    }

    // Sube un ejercicio
    @PostMapping("/dia/{dia}/ejercicio/{id}/subir")
    public String subirEjercicio(
            @PathVariable int dia,
            @PathVariable int id) {

        Usuario usuario = usuarioAutenticado();
        if (usuario.getRol() == Rol.ENTRENADOR) {
            Usuario jugador = jugadorSeleccionado(usuario, null);
            if (jugador == null)
                return "redirect:/jugadores";
            entrenamientoService.moverEjercicioArriba(jugador, dia, id);
        } else {
            entrenamientoService.moverEjercicioArriba(dia, id);
        }

        return "redirect:/dia/" + dia;
    }

    // Baja un ejercicio
    @PostMapping("/dia/{dia}/ejercicio/{id}/bajar")
    public String bajarEjercicio(
            @PathVariable int dia,
            @PathVariable int id) {

        Usuario usuario = usuarioAutenticado();
        if (usuario.getRol() == Rol.ENTRENADOR) {
            Usuario jugador = jugadorSeleccionado(usuario, null);
            if (jugador == null)
                return "redirect:/jugadores";
            entrenamientoService.moverEjercicioAbajo(jugador, dia, id);
        } else {
            entrenamientoService.moverEjercicioAbajo(dia, id);
        }

        return "redirect:/dia/" + dia;
    }

    // ==========================================
    // CONFIGURACIÓN DE EJERCICIOS
    // ==========================================

    // Abre configuración
    @GetMapping("/dia/{dia}/ejercicio/{ejercicioEntrenamientoId}/configurar")
    public String configurarEjercicio(
            @PathVariable int dia,
            @PathVariable int ejercicioEntrenamientoId,
            Model model) {

        Usuario usuario = usuarioAutenticado();
        Entrenamiento entrenamiento;

        if (usuario.getRol() == Rol.ENTRENADOR) {
            Usuario jugador = jugadorSeleccionado(usuario, null);
            if (jugador == null)
                return "redirect:/jugadores";
            entrenamiento = entrenamientoService.obtenerEntrenamiento(jugador, dia);
        } else {
            entrenamiento = entrenamientoService.obtenerEntrenamiento(usuario, dia);
        }

        if (entrenamiento == null) {
            return "redirect:/dia/" + dia;
        }

        EjercicioEntrenamiento ejercicio = entrenamiento.obtenerEjercicio(ejercicioEntrenamientoId);

        if (ejercicio == null) {
            return "redirect:/dia/" + dia;
        }

        model.addAttribute("dia", dia);
        model.addAttribute("ejercicioEntrenamientoId", ejercicioEntrenamientoId);
        model.addAttribute("ejercicio", ejercicio);

        return "configurar-ejercicio";
    }

    // Guarda configuración
    @PostMapping("/dia/{dia}/ejercicio/{ejercicioEntrenamientoId}/configurar")
    public String guardarConfiguracion(
            @PathVariable int dia,
            @PathVariable int ejercicioEntrenamientoId,
            @RequestParam Map<String, String> parametros,
            @RequestParam(required = false, defaultValue = "") String observacion) {

        double[] porcentajes = new double[5];

        for (int i = 0; i < 5; i++) {

            String nombre = "porcentaje" + (i + 1);

            porcentajes[i] = convertirPorcentaje(
                    parametros.get(nombre));
        }

        int[][] repeticiones = new int[5][5];
        int[][] repeticionesParte2 = new int[5][5];
        int[][] segundos = new int[5][5];
        boolean[] combinadas = new boolean[5];
        boolean[] usaSegundos = new boolean[5];

        for (int bloque = 0; bloque < 5; bloque++) {

            int numeroBloque = bloque + 1;

            usaSegundos[bloque] = "SEGUNDOS".equals(parametros.get("modo" + numeroBloque));
            combinadas[bloque] = "true".equals(parametros.get("combinada" + numeroBloque))
                    && !usaSegundos[bloque];

            for (int serie = 0; serie < 5; serie++) {

                int numeroSerie = serie + 1;

                String nombreNormal = "b" + numeroBloque
                        + "s" + numeroSerie;

                String nombreParte1 = "b" + numeroBloque
                        + "s" + numeroSerie
                        + "parte1";

                String nombreParte2 = "b" + numeroBloque
                        + "s" + numeroSerie
                        + "parte2";

                segundos[bloque][serie] = convertirReps(
                        parametros.get("b" + numeroBloque + "s" + numeroSerie + "segundos"));

                repeticionesParte2[bloque][serie] = convertirReps(parametros.get(nombreParte2));

                if (usaSegundos[bloque]) {
                    repeticiones[bloque][serie] = 0;
                } else if (combinadas[bloque]) {

                    repeticiones[bloque][serie] = convertirReps(
                            parametros.get(
                                    nombreParte1));

                } else {

                    repeticiones[bloque][serie] = convertirReps(
                            parametros.get(
                                    nombreNormal));
                }
            }
        }

        Usuario usuario = usuarioAutenticado();

        if (usuario.getRol() == Rol.ENTRENADOR) {
            Usuario jugador = jugadorSeleccionado(usuario, null);
            if (jugador == null)
                return "redirect:/jugadores";
            entrenamientoService.configurarEjercicio(
                    jugador, dia, ejercicioEntrenamientoId, observacion, porcentajes,
                    repeticiones, repeticionesParte2, combinadas, segundos, usaSegundos);
        } else {
            entrenamientoService.configurarEjercicio(
                    dia, ejercicioEntrenamientoId, observacion, porcentajes,
                    repeticiones, repeticionesParte2, combinadas, segundos, usaSegundos);
        }

        return "redirect:/dia/" + dia;
    }

    // ==========================================
    // RM
    // ==========================================

    // Muestra RM
    @GetMapping("/ejercicios/{id}/rm")
    public String verRM(
            @PathVariable int id,
            Model model) {

        Ejercicio ejercicio = entrenamientoService.obtenerEjercicio(id);

        if (ejercicio == null) {
            return "redirect:/ejercicios";
        }

        Usuario usuario = usuarioAutenticado();

        double rm = usuario.getRol() == Rol.JUGADOR
                ? entrenamientoService.obtenerRM(usuario, id)
                : entrenamientoService.obtenerRM(id);

        model.addAttribute("ejercicio", ejercicio);
        model.addAttribute("rm", rm);
        model.addAttribute("rol", usuario.getRol());

        return "rm";
    }

    // Guarda RM
    @PostMapping("/ejercicios/{id}/rm")
    public String guardarRM(
            @PathVariable int id,
            @RequestParam double peso) {

        entrenamientoService.guardarRM(
                usuarioAutenticado(),
                id,
                peso);

        return "redirect:/ejercicios";
    }

    // ==========================================
    // EJERCICIOS NUEVOS
    // ==========================================

    // Abre formulario
    @GetMapping("/ejercicios/nuevo")
    public String nuevoEjercicio() {

        return "nuevo-ejercicio";
    }

    // Guarda ejercicio nuevo
    @PostMapping("/ejercicios/nuevo")
    public String guardarEjercicio(
            @RequestParam String nombre,
            @RequestParam String tipo,
            @RequestParam(required = false) String foto,
            @RequestParam(required = false) String video) {

        Ejercicio ejercicio = new Ejercicio(nombre, tipo);

        ejercicio.setFoto(foto);
        ejercicio.setVideo(video);

        entrenamientoService.guardarEjercicio(
                ejercicio);

        return "redirect:/ejercicios";
    }

    // ==========================================
    // NOMBRE DEL DÍA
    // ==========================================

    // Abre edición
    @GetMapping("/dia/{dia}/editar")
    public String editarDia(
            @PathVariable int dia,
            Model model) {

        Usuario usuario = usuarioAutenticado();
        List<Entrenamiento> entrenamientos;

        if (usuario.getRol() == Rol.ENTRENADOR) {
            Usuario jugador = jugadorSeleccionado(usuario, null);
            if (jugador == null)
                return "redirect:/jugadores";
            entrenamientos = entrenamientoService.obtenerEntrenamientos(jugador);
        } else {
            entrenamientos = entrenamientoService.obtenerEntrenamientos(usuario);
        }

        for (Entrenamiento entrenamiento : entrenamientos) {

            if (entrenamiento.getDia() == dia) {

                model.addAttribute(
                        "entrenamiento",
                        entrenamiento);

                return "editar-dia";
            }
        }

        return "redirect:/";
    }

    // Guarda nombre
    @PostMapping("/dia/{dia}/editar")
    public String guardarNombreDia(
            @PathVariable int dia,
            @RequestParam String nombre) {

        Usuario usuario = usuarioAutenticado();

        if (usuario.getRol() == Rol.ENTRENADOR) {
            Usuario jugador = jugadorSeleccionado(usuario, null);
            if (jugador == null)
                return "redirect:/jugadores";
            entrenamientoService.cambiarNombreDia(jugador, dia, nombre);
        } else {
            entrenamientoService.cambiarNombreDia(dia, nombre);
        }

        return "redirect:/dia/" + dia;
    }

    // ==========================================
    // RESULTADOS
    // ==========================================

    // Guarda una serie realizada
    @PostMapping("/dia/{dia}/ejercicio/{ejercicioEntrenamientoId}"
            + "/bloque/{bloque}/serie/{serie}/resultado")
    public String guardarResultadoSerie(
            @PathVariable int dia,
            @PathVariable int ejercicioEntrenamientoId,
            @PathVariable int bloque,
            @PathVariable int serie,
            @RequestParam double peso,
            @RequestParam int repeticiones,
            @RequestParam(required = false, defaultValue = "0") int repeticionesParte2,
            @RequestParam(required = false, defaultValue = "0") int segundos,
            @RequestParam(required = false) Double alturaSaltoCm) {

        entrenamientoService.guardarResultadoSerie(
                usuarioAutenticado(),
                ejercicioEntrenamientoId,
                dia,
                bloque,
                serie,
                peso,
                repeticiones,
                repeticionesParte2,
                segundos,
                alturaSaltoCm);

        return "redirect:/dia/" + dia;
    }

    // ==========================================
    // HISTORIAL
    // ==========================================

    // Muestra historial general
    @GetMapping("/historial")
    public String historial(
            Model model,
            HttpSession session) {

        Usuario usuario = usuarioAutenticado();

        if (usuario.getRol() == Rol.JUGADOR) {

            model.addAttribute(
                    "resultados",
                    resultadoSerieService.obtenerTodas(usuario));

        } else {

            Integer jugadorId = (Integer) session.getAttribute("jugadorSeleccionadoId");

            if (jugadorId == null) {
                return "redirect:/jugadores";
            }

            Usuario jugador = usuarioRepository
                    .findByIdAndRolAndEntrenadorId(
                            jugadorId,
                            Rol.JUGADOR,
                            usuario.getId())
                    .orElse(null);

            if (jugador == null) {
                session.removeAttribute("jugadorSeleccionadoId");
                return "redirect:/jugadores";
            }

            model.addAttribute(
                    "resultados",
                    resultadoSerieService.obtenerTodas(jugador));
        }

        return "historial";
    }

    // Muestra historial de ejercicio
    @GetMapping("/ejercicios/{id}/historial")
    public String historialEjercicio(
            @PathVariable int id,
            Model model) {

        Usuario usuario = usuarioAutenticado();

        Ejercicio ejercicio = entrenamientoService.obtenerEjercicio(id);

        if (ejercicio == null) {
            return "redirect:/ejercicios";
        }

        model.addAttribute(
                "ejercicio",
                ejercicio);

        model.addAttribute(
                "resultados",
                usuario.getRol() == Rol.JUGADOR
                        ? resultadoSerieService.obtenerPorEjercicio(
                                usuario,
                                id)
                        : resultadoSerieService.obtenerPorEjercicio(id));

        model.addAttribute(
                "registrosRM",
                usuario.getRol() == Rol.JUGADOR
                        ? resultadoSerieService.obtenerRM(usuario, id)
                        : resultadoSerieService.obtenerRM(id));

        model.addAttribute(
                "pesoMaximo",
                usuario.getRol() == Rol.JUGADOR
                        ? resultadoSerieService.obtenerPesoMaximo(
                                usuario,
                                id)
                        : resultadoSerieService.obtenerPesoMaximo(id));

        model.addAttribute(
                "cantidadSeries",
                usuario.getRol() == Rol.JUGADOR
                        ? resultadoSerieService.obtenerCantidadSeries(
                                usuario,
                                id)
                        : resultadoSerieService.obtenerCantidadSeries(id));

        model.addAttribute(
                "volumenTotal",
                usuario.getRol() == Rol.JUGADOR
                        ? resultadoSerieService.obtenerVolumenTotal(
                                usuario,
                                id)
                        : resultadoSerieService.obtenerVolumenTotal(id));

        return "historial-ejercicio";
    }

    // ==========================================
    // PERFIL DEL JUGADOR
    // ==========================================

    @GetMapping("/perfil")
    public String perfil(Model model) {
        Usuario usuario = usuarioAutenticado();
        if (usuario.getRol() != Rol.JUGADOR)
            return "redirect:/";

        model.addAttribute("usuario", usuario);
        model.addAttribute("ejercicios", entrenamientoService.obtenerEjercicios());
        model.addAttribute("rms", resultadoSerieService.obtenerUltimosRMs(usuario));
        return "perfil";
    }

    @PostMapping("/perfil/rm")
    public String guardarRMPerfil(
            @RequestParam int ejercicioId,
            @RequestParam double peso) {

        Usuario usuario = usuarioAutenticado();
        if (usuario.getRol() != Rol.JUGADOR)
            return "redirect:/";
        if (peso > 0)
            entrenamientoService.guardarRM(usuario, ejercicioId, peso);
        return "redirect:/perfil";
    }

    // ==========================================
    // CONVERSIONES
    // ==========================================

    private Usuario obtenerJugadorDelEntrenador(int jugadorId, Usuario entrenador) {
        return usuarioRepository
                .findByIdAndRolAndEntrenadorId(
                        jugadorId, Rol.JUGADOR, entrenador.getId())
                .orElse(null);
    }

    private Usuario jugadorSeleccionado(Usuario entrenador, Integer ignorado) {
        jakarta.servlet.http.HttpSession session = ((org.springframework.web.context.request.ServletRequestAttributes) org.springframework.web.context.request.RequestContextHolder
                .currentRequestAttributes())
                .getRequest()
                .getSession(false);

        if (session == null) {
            return null;
        }

        Object valor = session.getAttribute("jugadorSeleccionadoId");
        if (!(valor instanceof Integer jugadorId)) {
            return null;
        }

        return obtenerJugadorDelEntrenador(jugadorId, entrenador);
    }

    private Usuario usuarioAutenticado() {

        Authentication authentication = SecurityContextHolder
                .getContext()
                .getAuthentication();

        return usuarioRepository
                .findByEmail(authentication.getName())
                .orElseThrow();
    }

    // Convierte porcentaje
    private double convertirPorcentaje(String valor) {

        if (valor == null || valor.isBlank()) {
            return 0;
        }

        try {

            double numero = Double.parseDouble(valor);

            return numero / 100.0;

        } catch (NumberFormatException e) {

            return 0;
        }
    }

    // Convierte repeticiones
    private int convertirReps(String valor) {

        if (valor == null || valor.isBlank()) {
            return 0;
        }

        try {

            return Integer.parseInt(valor);

        } catch (NumberFormatException e) {

            return 0;
        }
    }
}
