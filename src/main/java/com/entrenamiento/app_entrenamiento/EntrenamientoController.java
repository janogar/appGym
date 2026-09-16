package com.entrenamiento.app_entrenamiento;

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

@Controller
public class EntrenamientoController {

    private final EntrenamientoService entrenamientoService;
    private final ResultadoSerieService resultadoSerieService;
        private final UsuarioRepository usuarioRepository;

    // Constructor e inyección
    @Autowired
    public EntrenamientoController(
            EntrenamientoService entrenamientoService,
                        ResultadoSerieService resultadoSerieService,
                        UsuarioRepository usuarioRepository) {

        this.entrenamientoService = entrenamientoService;
        this.resultadoSerieService = resultadoSerieService;
                this.usuarioRepository = usuarioRepository;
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
    public String inicio(Model model) {

        Usuario usuario = usuarioAutenticado();

        List<Entrenamiento> entrenamientos = usuario.getRol()
                == Rol.JUGADOR
                ? entrenamientoService.obtenerEntrenamientos(usuario)
                : entrenamientoService.obtenerEntrenamientos();

        model.addAttribute("nombre", usuario.getNombre());
        model.addAttribute("rol", usuario.getRol());
        model.addAttribute("entrenamientos", entrenamientos);

        return "index";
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

        List<Entrenamiento> entrenamientos = usuario.getRol()
                == Rol.JUGADOR
                ? entrenamientoService.obtenerEntrenamientos(usuario)
                : entrenamientoService.obtenerEntrenamientos();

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
        model.addAttribute(
                "entrenamiento",
                entrenamientoSeleccionado);
        model.addAttribute(
                "jugador",
                usuario.getRol() == Rol.JUGADOR
                        ? entrenamientoService.crearJugador(usuario)
                        : entrenamientoService.crearJugador());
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

        for (Entrenamiento entrenamiento : usuario.getRol()
                == Rol.JUGADOR
                ? entrenamientoService.obtenerEntrenamientos(usuario)
                : entrenamientoService.obtenerEntrenamientos()) {

            if (entrenamiento.getDia() == dia) {
                entrenamientoSeleccionado = entrenamiento;
                break;
            }
        }

        if (entrenamientoSeleccionado == null) {
            return "redirect:/";
        }

        java.time.LocalDate fecha = java.time.LocalDate.now();

        long seriesCompletadas = usuario.getRol()
                == Rol.JUGADOR
                ? entrenamientoService.obtenerSeriesCompletadasHoy(
                        usuario,
                        entrenamientoSeleccionado)
                : entrenamientoService.obtenerSeriesCompletadasHoy(
                        entrenamientoSeleccionado);

        int seriesTotales =
                entrenamientoService.obtenerTotalSeries(
                        entrenamientoSeleccionado);

        List<ResultadoSerie> resultados = usuario.getRol()
                == Rol.JUGADOR
                ? resultadoSerieService.obtenerPorDiaYFecha(
                        usuario,
                        dia,
                        fecha)
                : resultadoSerieService.obtenerPorDiaYFecha(
                        dia,
                        fecha);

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

        List<Ejercicio> ejercicios =
                entrenamientoService.obtenerEjercicios();

        model.addAttribute("ejercicios", ejercicios);

        return "ejercicios";
    }


    // Muestra ejercicios para un día
    @GetMapping("/dia/{dia}/ejercicios")
    public String ejerciciosParaDia(
            @PathVariable int dia,
            Model model) {

        List<Ejercicio> ejercicios =
                entrenamientoService.obtenerEjercicios();

        model.addAttribute("ejercicios", ejercicios);
        model.addAttribute("dia", dia);

        return "ejercicios-dia";
    }


    // Agrega ejercicio a un día
    @PostMapping("/dia/{dia}/ejercicios/agregar")
    public String agregarEjercicio(
            @PathVariable int dia,
            @RequestParam int ejercicioId) {

        entrenamientoService.agregarEjercicioAlDia(
                dia,
                ejercicioId);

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

        return entrenamientoService.serieCompletadaHoy(
                ejercicioEntrenamientoId,
                dia,
                bloque,
                serie);
    }


    // Elimina ejercicio de un día
    @PostMapping("/dia/{dia}/ejercicio/{indice}/eliminar")
    public String eliminarEjercicio(
            @PathVariable int dia,
            @PathVariable int indice) {

        entrenamientoService.eliminarEjercicioDelDia(
                dia,
                indice);

        return "redirect:/dia/" + dia;
    }

        // Sube un ejercicio
        @PostMapping("/dia/{dia}/ejercicio/{indice}/subir")
        public String subirEjercicio(
                        @PathVariable int dia,
                        @PathVariable int indice) {

                entrenamientoService.moverEjercicioArriba(
                                dia,
                                indice);

                return "redirect:/dia/" + dia;
        }

        // Baja un ejercicio
        @PostMapping("/dia/{dia}/ejercicio/{indice}/bajar")
        public String bajarEjercicio(
                        @PathVariable int dia,
                        @PathVariable int indice) {

                entrenamientoService.moverEjercicioAbajo(
                                dia,
                                indice);

                return "redirect:/dia/" + dia;
        }


    // ==========================================
    // CONFIGURACIÓN DE EJERCICIOS
    // ==========================================

    // Abre configuración
    @GetMapping("/dia/{dia}/ejercicio/{indice}/configurar")
    public String configurarEjercicio(
            @PathVariable int dia,
            @PathVariable int indice,
            Model model) {

        Entrenamiento entrenamiento = null;

        for (Entrenamiento e :
                entrenamientoService.obtenerEntrenamientos()) {

            if (e.getDia() == dia) {

                entrenamiento = e;
                break;
            }
        }

        if (entrenamiento == null
                || indice < 0
                || indice >= entrenamiento
                        .getEjercicios()
                        .size()) {

            return "redirect:/dia/" + dia;
        }

        EjercicioEntrenamiento ejercicio =
                entrenamiento
                        .getEjercicios()
                        .get(indice);

        model.addAttribute("dia", dia);
        model.addAttribute("indice", indice);
        model.addAttribute("ejercicio", ejercicio);

        return "configurar-ejercicio";
    }


    // Guarda configuración
    @PostMapping("/dia/{dia}/ejercicio/{indice}/configurar")
    public String guardarConfiguracion(
            @PathVariable int dia,
            @PathVariable int indice,
            @RequestParam Map<String, String> parametros,
            @RequestParam(
                    required = false,
                    defaultValue = "")
            String observacion) {

        double[] porcentajes = new double[5];

        for (int i = 0; i < 5; i++) {

            String nombre = "porcentaje" + (i + 1);

            porcentajes[i] =
                    convertirPorcentaje(
                            parametros.get(nombre));
        }


        int[][] repeticiones = new int[5][5];
        int[][] repeticionesParte2 = new int[5][5];
        boolean[] combinadas = new boolean[5];


        for (int bloque = 0; bloque < 5; bloque++) {

            int numeroBloque = bloque + 1;

            combinadas[bloque] =
                    "true".equals(
                            parametros.get(
                                    "combinada" + numeroBloque));


            for (int serie = 0; serie < 5; serie++) {

                int numeroSerie = serie + 1;

                String nombreNormal =
                        "b" + numeroBloque
                        + "s" + numeroSerie;

                String nombreParte1 =
                        "b" + numeroBloque
                        + "s" + numeroSerie
                        + "parte1";

                String nombreParte2 =
                        "b" + numeroBloque
                        + "s" + numeroSerie
                        + "parte2";


                repeticionesParte2[bloque][serie] =
                        convertirReps(
                                parametros.get(
                                        nombreParte2));


                if (combinadas[bloque]) {

                    repeticiones[bloque][serie] =
                            convertirReps(
                                    parametros.get(
                                            nombreParte1));

                } else {

                    repeticiones[bloque][serie] =
                            convertirReps(
                                    parametros.get(
                                            nombreNormal));
                }
            }
        }


        entrenamientoService.configurarEjercicio(
                dia,
                indice,
                observacion,
                porcentajes,
                repeticiones,
                repeticionesParte2,
                combinadas);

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

        Ejercicio ejercicio =
                entrenamientoService.obtenerEjercicio(id);

        if (ejercicio == null) {
            return "redirect:/ejercicios";
        }

        Usuario usuario = usuarioAutenticado();

        double rm = usuario.getRol() == Rol.JUGADOR
                ? entrenamientoService.obtenerRM(usuario, id)
                : entrenamientoService.obtenerRM(id);

        model.addAttribute("ejercicio", ejercicio);
        model.addAttribute("rm", rm);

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

        Ejercicio ejercicio =
                new Ejercicio(nombre, tipo);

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

        for (Entrenamiento entrenamiento :
                entrenamientoService.obtenerEntrenamientos()) {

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

        entrenamientoService.cambiarNombreDia(
                dia,
                nombre);

        return "redirect:/dia/" + dia;
    }


    // ==========================================
    // RESULTADOS
    // ==========================================

    // Guarda una serie realizada
    @PostMapping(
            "/dia/{dia}/ejercicio/{ejercicioEntrenamientoId}"
            + "/bloque/{bloque}/serie/{serie}/resultado")
    public String guardarResultadoSerie(
            @PathVariable int dia,
            @PathVariable int ejercicioEntrenamientoId,
            @PathVariable int bloque,
            @PathVariable int serie,
            @RequestParam double peso,
            @RequestParam int repeticiones,
            @RequestParam(
                    required = false,
                    defaultValue = "0")
            int repeticionesParte2) {

        entrenamientoService.guardarResultadoSerie(
                usuarioAutenticado(),
                ejercicioEntrenamientoId,
                dia,
                bloque,
                serie,
                peso,
                repeticiones,
                repeticionesParte2);

        return "redirect:/dia/" + dia;
    }


    // ==========================================
    // HISTORIAL
    // ==========================================

    // Muestra historial general
    @GetMapping("/historial")
    public String historial(Model model) {

        Usuario usuario = usuarioAutenticado();

        model.addAttribute(
                "resultados",
                usuario.getRol() == Rol.JUGADOR
                        ? resultadoSerieService.obtenerTodas(usuario)
                        : resultadoSerieService.obtenerTodas());

        return "historial";
    }


    // Muestra historial de ejercicio
    @GetMapping("/ejercicios/{id}/historial")
    public String historialEjercicio(
            @PathVariable int id,
            Model model) {

        Usuario usuario = usuarioAutenticado();

        Ejercicio ejercicio =
                entrenamientoService.obtenerEjercicio(id);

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
    // CONVERSIONES
    // ==========================================

    private Usuario usuarioAutenticado() {

        Authentication authentication =
                SecurityContextHolder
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

            double numero =
                    Double.parseDouble(valor);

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
