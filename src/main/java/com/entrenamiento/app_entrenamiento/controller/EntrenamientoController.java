package com.entrenamiento.app_entrenamiento.controller;

import com.entrenamiento.app_entrenamiento.model.*;
import com.entrenamiento.app_entrenamiento.repository.*;
import com.entrenamiento.app_entrenamiento.service.*;

import java.time.LocalDate;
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

    // Constructor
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

    // Login
    @GetMapping("/login")
    public String login() {
        return "login";
    }

    // Inicio
    @GetMapping("/")
    public String inicio(
            Model model,
            HttpSession session) {

        Usuario usuario = usuarioAutenticado();

        model.addAttribute(
                "nombre",
                usuario.getNombre());

        model.addAttribute(
                "rol",
                usuario.getRol());

        if (usuario.getRol() == Rol.ENTRENADOR) {

            Usuario jugador = jugadorSeleccionado(usuario, session);

            if (jugador == null) {

                model.addAttribute(
                        "jugadorSeleccionado",
                        null);

                model.addAttribute(
                        "entrenamientos",
                        List.of());

                return "index";
            }

            entrenamientoService
                    .crearEntrenamientosParaJugador(jugador);

            model.addAttribute(
                    "jugadorSeleccionado",
                    jugador);

            model.addAttribute(
                    "entrenamientos",
                    entrenamientoService
                            .obtenerEntrenamientos(jugador));

            return "index";
        }

        model.addAttribute(
                "entrenamientos",
                entrenamientoService
                        .obtenerEntrenamientos(usuario));

        return "index";
    }

    // Nueva semana
    @PostMapping("/semana/nueva")
    public String nuevaSemana(
            HttpSession session) {

        Usuario entrenador = usuarioAutenticado();

        if (entrenador.getRol() != Rol.ENTRENADOR) {
            return "redirect:/";
        }

        Usuario jugador = jugadorSeleccionado(
                entrenador,
                session);

        if (jugador == null) {
            return "redirect:/jugadores";
        }

        semanaEntrenamientoService
                .iniciarNuevaSemana(jugador);

        return "redirect:/";
    }

    // Día
    @GetMapping("/dia/{numero}")
    public String verDia(
            @PathVariable int numero,
            Model model,
            HttpSession session) {

        Usuario usuario = usuarioAutenticado();

        List<Entrenamiento> entrenamientos;

        Usuario jugador;

        if (usuario.getRol() == Rol.JUGADOR) {

            jugador = usuario;

            entrenamientos = entrenamientoService
                    .obtenerEntrenamientos(usuario);

        } else {

            jugador = jugadorSeleccionado(
                    usuario,
                    session);

            if (jugador == null) {
                return "redirect:/jugadores";
            }

            entrenamientos = entrenamientoService
                    .obtenerEntrenamientos(jugador);

            model.addAttribute(
                    "jugadorSeleccionado",
                    jugador);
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

        model.addAttribute(
                "nombre",
                usuario.getNombre());

        model.addAttribute(
                "rol",
                usuario.getRol());

        model.addAttribute(
                "entrenamiento",
                entrenamientoSeleccionado);

        model.addAttribute(
                "ejercicios",
                entrenamientoService.obtenerEjercicios());

        model.addAttribute(
                "jugador",
                entrenamientoService
                        .crearJugador(jugador));

        model.addAttribute(
                "seriesCompletadas",
                entrenamientoService
                        .obtenerSeriesCompletadasHoy(
                                jugador,
                                entrenamientoSeleccionado));

        model.addAttribute(
                "seriesTotales",
                entrenamientoService
                        .obtenerTotalSeries(
                                entrenamientoSeleccionado));

        model.addAttribute(
                "fechaSesion",
                LocalDate.now());

        return "dia";
    }

    // Resumen
    @GetMapping("/dia/{dia}/resumen")
    public String resumenEntrenamiento(
            @PathVariable int dia,
            Model model,
            HttpSession session) {

        Usuario usuario = usuarioAutenticado();

        Usuario jugador;

        if (usuario.getRol() == Rol.JUGADOR) {

            jugador = usuario;

        } else {

            jugador = jugadorSeleccionado(
                    usuario,
                    session);

            if (jugador == null) {
                return "redirect:/jugadores";
            }
        }

        List<Entrenamiento> entrenamientos = entrenamientoService
                .obtenerEntrenamientos(jugador);

        Entrenamiento entrenamientoSeleccionado = null;

        for (Entrenamiento entrenamiento : entrenamientos) {

            if (entrenamiento.getDia() == dia) {

                entrenamientoSeleccionado = entrenamiento;

                break;
            }
        }

        if (entrenamientoSeleccionado == null) {
            return "redirect:/";
        }

        LocalDate fecha = LocalDate.now();

        long seriesCompletadas = entrenamientoService
                .obtenerSeriesCompletadasHoy(
                        jugador,
                        entrenamientoSeleccionado);

        int seriesTotales = entrenamientoService
                .obtenerTotalSeries(
                        entrenamientoSeleccionado);

        List<ResultadoSerie> resultados = resultadoSerieService
                .obtenerPorDiaYFecha(
                        jugador,
                        dia,
                        fecha);

        double porcentajeCompletado = seriesTotales == 0
                ? 0
                : seriesCompletadas * 100.0
                        / seriesTotales;

        model.addAttribute(
                "entrenamiento",
                entrenamientoSeleccionado);

        model.addAttribute(
                "fechaSesion",
                fecha);

        model.addAttribute(
                "seriesCompletadas",
                seriesCompletadas);

        model.addAttribute(
                "seriesTotales",
                seriesTotales);

        model.addAttribute(
                "porcentajeCompletado",
                porcentajeCompletado);

        model.addAttribute(
                "seriesPendientes",
                Math.max(
                        seriesTotales -
                                (int) seriesCompletadas,
                        0));

        model.addAttribute(
                "ejerciciosRealizados",
                resultadoSerieService
                        .contarEjerciciosDistintos(
                                resultados));

        model.addAttribute(
                "volumenTotal",
                resultadoSerieService
                        .calcularVolumen(
                                resultados));

        model.addAttribute(
                "pesoMaximo",
                resultadoSerieService
                        .calcularPesoMaximo(
                                resultados));

        return "resumen-entrenamiento";
    }

    // Lista de ejercicios
    @GetMapping("/ejercicios")
    public String verEjercicios(
            Model model) {

        Usuario usuario = usuarioAutenticado();

        model.addAttribute(
                "ejercicios",
                entrenamientoService
                        .obtenerEjercicios());

        model.addAttribute(
                "nombre",
                usuario.getNombre());

        model.addAttribute(
                "rol",
                usuario.getRol());

        return "ejercicios";
    }

    // Ejercicios del día
    @GetMapping("/dia/{dia}/ejercicios")
    public String ejerciciosParaDia(
            @PathVariable int dia,
            Model model,
            HttpSession session) {

        Usuario usuario = usuarioAutenticado();

        if (usuario.getRol() != Rol.ENTRENADOR) {
            return "redirect:/";
        }

        Usuario jugador = jugadorSeleccionado(
                usuario,
                session);

        if (jugador == null) {
            return "redirect:/jugadores";
        }

        entrenamientoService
                .crearEntrenamientosParaJugador(jugador);

        Entrenamiento entrenamiento = entrenamientoService
                .obtenerEntrenamiento(
                        jugador,
                        dia);

        if (entrenamiento == null) {
            return "redirect:/";
        }

        model.addAttribute(
                "ejercicios",
                entrenamientoService
                        .obtenerEjercicios());

        model.addAttribute(
                "dia",
                dia);

        model.addAttribute(
                "entrenamiento",
                entrenamiento);

        model.addAttribute(
                "jugadorSeleccionado",
                jugador);

        model.addAttribute(
                "rol",
                usuario.getRol());

        return "ejercicios-dia";
    }

    // Agrega ejercicio
    @PostMapping("/dia/{dia}/ejercicios/agregar")
    public String agregarEjercicio(
            @PathVariable int dia,
            @RequestParam int ejercicioId,
            HttpSession session) {

        Usuario usuario = usuarioAutenticado();

        if (usuario.getRol() != Rol.ENTRENADOR) {
            return "redirect:/";
        }

        Usuario jugador = jugadorSeleccionado(
                usuario,
                session);

        if (jugador == null) {
            return "redirect:/jugadores";
        }

        entrenamientoService
                .crearEntrenamientosParaJugador(jugador);

        entrenamientoService
                .agregarEjercicioAlDia(
                        jugador,
                        dia,
                        ejercicioId);

        return "redirect:/dia/" + dia;
    }

    // Serie completada
    public boolean serieCompletadaHoy(
            int ejercicioEntrenamientoId,
            int dia,
            int bloque,
            int serie) {

        Usuario usuario = usuarioAutenticado();

        Usuario jugador;

        if (usuario.getRol() == Rol.JUGADOR) {

            jugador = usuario;

        } else {

            jugador = jugadorSeleccionado(
                    usuario,
                    null);

            if (jugador == null) {
                return false;
            }
        }

        return entrenamientoService
                .serieCompletadaHoy(
                        jugador,
                        ejercicioEntrenamientoId,
                        dia,
                        bloque,
                        serie);
    }

    // Elimina ejercicio
    @PostMapping("/dia/{dia}/ejercicio/{id}/eliminar")
    public String eliminarEjercicio(
            @PathVariable int dia,
            @PathVariable int id,
            HttpSession session) {

        Usuario usuario = usuarioAutenticado();

        if (usuario.getRol() != Rol.ENTRENADOR) {
            return "redirect:/";
        }

        Usuario jugador = jugadorSeleccionado(
                usuario,
                session);

        if (jugador == null) {
            return "redirect:/jugadores";
        }

        entrenamientoService
                .eliminarEjercicioDelDia(
                        jugador,
                        dia,
                        id);

        return "redirect:/dia/" + dia;
    }

    // Sube ejercicio
    @PostMapping("/dia/{dia}/ejercicio/{id}/subir")
    public String subirEjercicio(
            @PathVariable int dia,
            @PathVariable int id,
            HttpSession session) {

        Usuario usuario = usuarioAutenticado();

        if (usuario.getRol() != Rol.ENTRENADOR) {
            return "redirect:/";
        }

        Usuario jugador = jugadorSeleccionado(
                usuario,
                session);

        if (jugador == null) {
            return "redirect:/jugadores";
        }

        entrenamientoService
                .moverEjercicioArriba(
                        jugador,
                        dia,
                        id);

        return "redirect:/dia/" + dia;
    }

    // Baja ejercicio
    @PostMapping("/dia/{dia}/ejercicio/{id}/bajar")
    public String bajarEjercicio(
            @PathVariable int dia,
            @PathVariable int id,
            HttpSession session) {

        Usuario usuario = usuarioAutenticado();

        if (usuario.getRol() != Rol.ENTRENADOR) {
            return "redirect:/";
        }

        Usuario jugador = jugadorSeleccionado(
                usuario,
                session);

        if (jugador == null) {
            return "redirect:/jugadores";
        }

        entrenamientoService
                .moverEjercicioAbajo(
                        jugador,
                        dia,
                        id);

        return "redirect:/dia/" + dia;
    }

    // Configurar ejercicio
    @GetMapping("/dia/{dia}/ejercicio/{ejercicioEntrenamientoId}/configurar")
    public String configurarEjercicio(
            @PathVariable int dia,
            @PathVariable int ejercicioEntrenamientoId,
            Model model,
            HttpSession session) {

        Usuario usuario = usuarioAutenticado();

        if (usuario.getRol() != Rol.ENTRENADOR) {
            return "redirect:/";
        }

        Usuario jugador = jugadorSeleccionado(
                usuario,
                session);

        if (jugador == null) {
            return "redirect:/jugadores";
        }

        Entrenamiento entrenamiento = entrenamientoService
                .obtenerEntrenamiento(
                        jugador,
                        dia);

        if (entrenamiento == null) {
            return "redirect:/dia/" + dia;
        }

        EjercicioEntrenamiento ejercicio = entrenamiento.obtenerEjercicio(
                ejercicioEntrenamientoId);

        if (ejercicio == null) {
            return "redirect:/dia/" + dia;
        }

        model.addAttribute(
                "dia",
                dia);

        model.addAttribute(
                "ejercicioEntrenamientoId",
                ejercicioEntrenamientoId);

        model.addAttribute(
                "ejercicio",
                ejercicio);

        model.addAttribute(
                "jugadorSeleccionado",
                jugador);

        model.addAttribute(
                "entrenamiento",
                entrenamiento);

        return "configurar-ejercicio";
    }

    // Guarda configuración
    @PostMapping("/dia/{dia}/ejercicio/{ejercicioEntrenamientoId}/configurar")
    public String guardarConfiguracion(
            @PathVariable int dia,
            @PathVariable int ejercicioEntrenamientoId,
            @RequestParam Map<String, String> parametros,
            @RequestParam(required = false, defaultValue = "") String observacion,
            HttpSession session) {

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

            usaSegundos[bloque] = "SEGUNDOS".equals(
                    parametros.get(
                            "modo" + numeroBloque));

            combinadas[bloque] = "true".equals(
                    parametros.get(
                            "combinada"
                                    + numeroBloque))
                    && !usaSegundos[bloque];

            for (int serie = 0; serie < 5; serie++) {

                int numeroSerie = serie + 1;

                String nombreNormal = "b"
                        + numeroBloque
                        + "s"
                        + numeroSerie;

                String nombreParte1 = "b"
                        + numeroBloque
                        + "s"
                        + numeroSerie
                        + "parte1";

                String nombreParte2 = "b"
                        + numeroBloque
                        + "s"
                        + numeroSerie
                        + "parte2";

                segundos[bloque][serie] = convertirReps(
                        parametros.get(
                                "b"
                                        + numeroBloque
                                        + "s"
                                        + numeroSerie
                                        + "segundos"));

                repeticionesParte2[bloque][serie] = convertirReps(
                        parametros.get(
                                nombreParte2));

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

        if (usuario.getRol() != Rol.ENTRENADOR) {
            return "redirect:/";
        }

        Usuario jugador = jugadorSeleccionado(
                usuario,
                session);

        if (jugador == null) {
            return "redirect:/jugadores";
        }

        entrenamientoService
                .configurarEjercicio(
                        jugador,
                        dia,
                        ejercicioEntrenamientoId,
                        observacion,
                        porcentajes,
                        repeticiones,
                        repeticionesParte2,
                        combinadas,
                        segundos,
                        usaSegundos);

        return "redirect:/dia/" + dia;
    }

    // RM
    @GetMapping("/ejercicios/{id}/rm")
    public String verRM(
            @PathVariable int id,
            Model model) {

        Ejercicio ejercicio = entrenamientoService
                .obtenerEjercicio(id);

        if (ejercicio == null) {
            return "redirect:/ejercicios";
        }

        Usuario usuario = usuarioAutenticado();

        double rm;

        if (usuario.getRol() == Rol.JUGADOR) {

            rm = entrenamientoService
                    .obtenerRM(
                            usuario,
                            id);

        } else {

            rm = entrenamientoService
                    .obtenerRM(id);
        }

        model.addAttribute(
                "ejercicio",
                ejercicio);

        model.addAttribute(
                "rm",
                rm);

        model.addAttribute(
                "rol",
                usuario.getRol());

        return "rm";
    }

    // Guarda RM
    @PostMapping("/ejercicios/{id}/rm")
    public String guardarRM(
            @PathVariable int id,
            @RequestParam double peso) {

        Usuario usuario = usuarioAutenticado();

        if (usuario.getRol() != Rol.JUGADOR) {
            return "redirect:/";
        }

        entrenamientoService
                .guardarRM(
                        usuario,
                        id,
                        peso);

        return "redirect:/ejercicios";
    }

    // Nuevo ejercicio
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

        Usuario usuario = usuarioAutenticado();

        if (usuario.getRol() != Rol.ENTRENADOR) {
            return "redirect:/";
        }

        Ejercicio ejercicio = new Ejercicio(
                nombre,
                tipo);

        ejercicio.setFoto(foto);
        ejercicio.setVideo(video);

        entrenamientoService
                .guardarEjercicio(
                        ejercicio);

        return "redirect:/ejercicios";
    }

    // Editar día
    @GetMapping("/dia/{dia}/editar")
    public String editarDia(
            @PathVariable int dia,
            Model model,
            HttpSession session) {

        Usuario usuario = usuarioAutenticado();

        if (usuario.getRol() != Rol.ENTRENADOR) {
            return "redirect:/";
        }

        Usuario jugador = jugadorSeleccionado(
                usuario,
                session);

        if (jugador == null) {
            return "redirect:/jugadores";
        }

        entrenamientoService
                .crearEntrenamientosParaJugador(jugador);

        Entrenamiento entrenamiento = entrenamientoService
                .obtenerEntrenamiento(
                        jugador,
                        dia);

        if (entrenamiento == null) {
            return "redirect:/";
        }

        model.addAttribute(
                "entrenamiento",
                entrenamiento);

        return "editar-dia";
    }

    // Guarda nombre del día
    @PostMapping("/dia/{dia}/editar")
    public String guardarNombreDia(
            @PathVariable int dia,
            @RequestParam String nombre,
            HttpSession session) {

        Usuario usuario = usuarioAutenticado();

        if (usuario.getRol() != Rol.ENTRENADOR) {
            return "redirect:/";
        }

        Usuario jugador = jugadorSeleccionado(
                usuario,
                session);

        if (jugador == null) {
            return "redirect:/jugadores";
        }

        entrenamientoService
                .crearEntrenamientosParaJugador(jugador);

        entrenamientoService
                .cambiarNombreDia(
                        jugador,
                        dia,
                        nombre);

        return "redirect:/dia/" + dia;
    }

    // Resultado de serie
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

        Usuario usuario = usuarioAutenticado();

        if (usuario.getRol() != Rol.JUGADOR) {
            return "redirect:/";
        }

        entrenamientoService
                .guardarResultadoSerie(
                        usuario,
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

    // Historial
    @GetMapping("/historial")
    public String historial(
            Model model,
            HttpSession session) {

        Usuario usuario = usuarioAutenticado();

        if (usuario.getRol() == Rol.JUGADOR) {

            model.addAttribute(
                    "resultados",
                    resultadoSerieService
                            .obtenerTodas(usuario));

        } else {

            Usuario jugador = jugadorSeleccionado(
                    usuario,
                    session);

            if (jugador == null) {
                return "redirect:/jugadores";
            }

            model.addAttribute(
                    "resultados",
                    resultadoSerieService
                            .obtenerTodas(jugador));
        }

        return "historial";
    }

    // Historial de ejercicio
    @GetMapping("/ejercicios/{id}/historial")
    public String historialEjercicio(
            @PathVariable int id,
            Model model) {

        Usuario usuario = usuarioAutenticado();

        Ejercicio ejercicio = entrenamientoService
                .obtenerEjercicio(id);

        if (ejercicio == null) {
            return "redirect:/ejercicios";
        }

        model.addAttribute(
                "ejercicio",
                ejercicio);

        if (usuario.getRol() == Rol.JUGADOR) {

            model.addAttribute(
                    "resultados",
                    resultadoSerieService
                            .obtenerPorEjercicio(
                                    usuario,
                                    id));

            model.addAttribute(
                    "registrosRM",
                    resultadoSerieService
                            .obtenerRM(
                                    usuario,
                                    id));

            model.addAttribute(
                    "pesoMaximo",
                    resultadoSerieService
                            .obtenerPesoMaximo(
                                    usuario,
                                    id));

            model.addAttribute(
                    "cantidadSeries",
                    resultadoSerieService
                            .obtenerCantidadSeries(
                                    usuario,
                                    id));

            model.addAttribute(
                    "volumenTotal",
                    resultadoSerieService
                            .obtenerVolumenTotal(
                                    usuario,
                                    id));

        } else {

            model.addAttribute(
                    "resultados",
                    resultadoSerieService
                            .obtenerPorEjercicio(id));

            model.addAttribute(
                    "registrosRM",
                    resultadoSerieService
                            .obtenerRM(id));

            model.addAttribute(
                    "pesoMaximo",
                    resultadoSerieService
                            .obtenerPesoMaximo(id));

            model.addAttribute(
                    "cantidadSeries",
                    resultadoSerieService
                            .obtenerCantidadSeries(id));

            model.addAttribute(
                    "volumenTotal",
                    resultadoSerieService
                            .obtenerVolumenTotal(id));
        }

        return "historial-ejercicio";
    }

    // Perfil
    @GetMapping("/perfil")
    public String perfil(
            Model model) {

        Usuario usuario = usuarioAutenticado();

        if (usuario.getRol() != Rol.JUGADOR) {
            return "redirect:/";
        }

        model.addAttribute(
                "usuario",
                usuario);

        model.addAttribute(
                "ejercicios",
                entrenamientoService
                        .obtenerEjercicios());

        model.addAttribute(
                "rms",
                resultadoSerieService
                        .obtenerUltimosRMs(usuario));

        return "perfil";
    }

    // RM desde perfil
    @PostMapping("/perfil/rm")
    public String guardarRMPerfil(
            @RequestParam int ejercicioId,
            @RequestParam double peso) {

        Usuario usuario = usuarioAutenticado();

        if (usuario.getRol() != Rol.JUGADOR) {
            return "redirect:/";
        }

        if (peso > 0) {

            entrenamientoService
                    .guardarRM(
                            usuario,
                            ejercicioId,
                            peso);
        }

        return "redirect:/perfil";
    }

    // Jugador del entrenador
    private Usuario obtenerJugadorDelEntrenador(
            int jugadorId,
            Usuario entrenador) {

        return usuarioRepository
                .findByIdAndRolAndEntrenadorId(
                        jugadorId,
                        Rol.JUGADOR,
                        entrenador.getId())
                .orElse(null);
    }

    // Jugador seleccionado
    private Usuario jugadorSeleccionado(
            Usuario entrenador,
            HttpSession session) {

        if (session == null) {
            return null;
        }

        Object valor = session.getAttribute(
                "jugadorSeleccionadoId");

        if (!(valor instanceof Number numero)) {
            return null;
        }

        return obtenerJugadorDelEntrenador(
                numero.intValue(),
                entrenador);
    }

    // Usuario autenticado
    private Usuario usuarioAutenticado() {

        Authentication authentication = SecurityContextHolder
                .getContext()
                .getAuthentication();

        return usuarioRepository
                .findByEmail(
                        authentication.getName())
                .orElseThrow();
    }

    // Porcentaje
    private double convertirPorcentaje(
            String valor) {

        if (valor == null ||
                valor.isBlank()) {

            return 0;
        }

        try {

            double numero = Double.parseDouble(valor);

            return numero / 100.0;

        } catch (NumberFormatException e) {

            return 0;
        }
    }

    // Repeticiones
    private int convertirReps(
            String valor) {

        if (valor == null ||
                valor.isBlank()) {

            return 0;
        }

        try {

            return Integer.parseInt(valor);

        } catch (NumberFormatException e) {

            return 0;
        }
    }

}