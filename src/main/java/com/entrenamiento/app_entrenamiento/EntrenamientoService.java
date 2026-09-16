package com.entrenamiento.app_entrenamiento;

import java.util.List;
import java.util.Collections;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

// Lógica principal de entrenamientos
@Service
public class EntrenamientoService {

    // Repositories
    private EjercicioRepository ejercicioRepository;

    private RegistroRMRepository registroRMRepository;

    private EntrenamientoRepository entrenamientoRepository;

    private ResultadoSerieRepository resultadoSerieRepository;

    // Constructor e inyección de dependencias
    @Autowired
    public EntrenamientoService(
            EntrenamientoRepository entrenamientoRepository,
            EjercicioRepository ejercicioRepository,
            RegistroRMRepository registroRMRepository,
            ResultadoSerieRepository resultadoSerieRepository) {

        this.entrenamientoRepository = entrenamientoRepository;

        this.ejercicioRepository = ejercicioRepository;

        this.registroRMRepository = registroRMRepository;

        this.resultadoSerieRepository = resultadoSerieRepository;

        crearEntrenamientos();
    }

    // =========================================================
    // RM
    // =========================================================

    // Obtiene el último RM de un ejercicio
    public double obtenerRM(int ejercicioId) {

        List<RegistroRM> registros = registroRMRepository
                .findByEjercicioId(ejercicioId);

        if (registros.isEmpty()) {
            return 0;
        }

        return registros
                .get(registros.size() - 1)
                .getPeso();
    }

    // Obtiene el último RM del jugador
    public double obtenerRM(
            Usuario jugador,
            int ejercicioId) {

        List<RegistroRM> registros = registroRMRepository
                .findByJugadorIdAndEjercicioId(
                        jugador.getId(),
                        ejercicioId);

        if (registros.isEmpty()) {
            return 0;
        }

        return registros
                .get(registros.size() - 1)
                .getPeso();
    }

    // Guarda un nuevo RM
    public void guardarRM(
            int ejercicioId,
            double peso) {

        Ejercicio ejercicio = ejercicioRepository
                .findById(ejercicioId)
                .orElse(null);

        if (ejercicio == null) {
            return;
        }

        RegistroRM registro = new RegistroRM(
                ejercicio,
                peso,
                java.time.LocalDate.now());

        registroRMRepository.save(registro);
    }

    // Guarda un RM del jugador
    public void guardarRM(
            Usuario jugador,
            int ejercicioId,
            double peso) {

        Ejercicio ejercicio = ejercicioRepository
                .findById(ejercicioId)
                .orElse(null);

        if (ejercicio == null) {
            return;
        }

        RegistroRM registro = new RegistroRM(
                ejercicio,
                peso,
                java.time.LocalDate.now());

        registro.setJugador(jugador);
        registroRMRepository.save(registro);
    }

    // =========================================================
    // ENTRENAMIENTOS
    // =========================================================

    // Crea los 5 días iniciales
    private void crearEntrenamientos() {

        if (entrenamientoRepository.count() == 0) {

            entrenamientoRepository.save(
                    new Entrenamiento(
                            1,
                            "Entrenamiento Día 1"));

            entrenamientoRepository.save(
                    new Entrenamiento(
                            2,
                            "Entrenamiento Día 2"));

            entrenamientoRepository.save(
                    new Entrenamiento(
                            3,
                            "Entrenamiento Día 3"));

            entrenamientoRepository.save(
                    new Entrenamiento(
                            4,
                            "Entrenamiento Día 4"));

            entrenamientoRepository.save(
                    new Entrenamiento(
                            5,
                            "Entrenamiento Día 5"));
        }
    }

    // Obtiene todos los entrenamientos
    public List<Entrenamiento> obtenerEntrenamientos() {

        return entrenamientoRepository.findAll();
    }

    // Obtiene entrenamientos del jugador
    public List<Entrenamiento> obtenerEntrenamientos(
            Usuario jugador) {

        return entrenamientoRepository
                .findByJugadorIdOrderByDiaAsc(jugador.getId());
    }

    // Cambia el nombre de un día
    public void cambiarNombreDia(int dia, String nombre) {

        for (Entrenamiento entrenamiento : entrenamientoRepository.findAll()) {

            if (entrenamiento.getDia() == dia) {

                entrenamiento.setNombre(nombre);

                entrenamientoRepository.save(
                        entrenamiento);

                return;
            }
        }
    }

    // =========================================================
    // EJERCICIOS
    // =========================================================

    // Obtiene todos los ejercicios
    public List<Ejercicio> obtenerEjercicios() {

        return ejercicioRepository.findAll();
    }

    // Obtiene un ejercicio por ID
    public Ejercicio obtenerEjercicio(int id) {

        return ejercicioRepository
                .findById(id)
                .orElse(null);
    }

    // Guarda un ejercicio
    public void guardarEjercicio(
            Ejercicio ejercicio) {

        ejercicioRepository.save(
                ejercicio);
    }

    // =========================================================
    // EJERCICIOS DEL ENTRENAMIENTO
    // =========================================================

    // Agrega un ejercicio a un día
    public void agregarEjercicioAlDia(
            int dia,
            int ejercicioId) {

        Ejercicio ejercicioEncontrado = ejercicioRepository
                .findById(ejercicioId)
                .orElse(null);

        if (ejercicioEncontrado == null) {
            return;
        }

        Entrenamiento entrenamientoEncontrado = null;

        // Busca el día correspondiente
        for (Entrenamiento entrenamiento : entrenamientoRepository.findAll()) {

            if (entrenamiento.getDia() == dia) {

                entrenamientoEncontrado = entrenamiento;

                break;
            }
        }

        if (entrenamientoEncontrado == null) {
            return;
        }

        // Agrega el ejercicio al entrenamiento
        entrenamientoEncontrado.agregarEjercicio(
                new EjercicioEntrenamiento(
                        ejercicioEncontrado));

        // Guarda los cambios
        entrenamientoRepository.save(
                entrenamientoEncontrado);
    }

    // =========================================================
    // JUGADOR
    // =========================================================

    // Crea el jugador con sus RM
    public Jugador crearJugador() {

        Jugador jugador = new Jugador("Jugador");

        List<RegistroRM> registros = registroRMRepository.findAll();

        for (RegistroRM registro : registros) {

            jugador.agregarRM(
                    registro);
        }

        return jugador;
    }

    // Crea el jugador autenticado
    public Jugador crearJugador(Usuario usuario) {

        Jugador jugador = new Jugador(usuario.getNombre());

        List<RegistroRM> registros = registroRMRepository
                .findByJugadorId(usuario.getId());

        for (RegistroRM registro : registros) {
            jugador.agregarRM(registro);
        }

        return jugador;
    }

    // =========================================================
    // CONFIGURACIÓN DEL EJERCICIO
    // =========================================================

    // Configura bloques y series
    public void configurarEjercicio(

            int dia,

            int ejercicioIndex,

            String observacion,

            double[] porcentajes,

            int[][] repeticiones,

            int[][] repeticionesParte2,

            boolean[] combinadas

    ) {

        Entrenamiento entrenamiento = null;

        // Busca el entrenamiento
        for (Entrenamiento e : entrenamientoRepository.findAll()) {

            if (e.getDia() == dia) {

                entrenamiento = e;

                break;
            }
        }

        if (entrenamiento == null) {
            return;
        }

        // Comprueba que el índice sea válido
        if (ejercicioIndex < 0
                || ejercicioIndex >= entrenamiento
                        .getEjercicios()
                        .size()) {

            return;
        }

        // Obtiene el ejercicio
        EjercicioEntrenamiento ejercicio = entrenamiento
                .getEjercicios()
                .get(ejercicioIndex);

        ejercicio.setObservacion(
            observacion == null
                ? ""
                : observacion.trim());

        // Borra la configuración anterior
        ejercicio.limpiarBloques();

        // Crea hasta 5 bloques
        for (int i = 0; i < 5; i++) {

            if (porcentajes[i] <= 0) {
                continue;
            }

            BloqueCarga bloque = new BloqueCarga(
                    i + 1,
                    porcentajes[i]);

            // Repeticiones combinadas
            if (combinadas[i]) {

                bloque.setRepeticionesCombinadas(
                        true);

                for (int j = 0; j < 5; j++) {

                    int parte1 = repeticiones[i][j];

                    int parte2 = repeticionesParte2[i][j];

                    if (parte1 > 0
                            && parte2 > 0) {

                        bloque.agregarRepeticionCombinada(
                                parte1,
                                parte2);
                    }
                }

            } else {

                // Repeticiones normales
                for (int j = 0; j < 5; j++) {

                    int reps = repeticiones[i][j];

                    if (reps > 0) {

                        bloque.agregarRepeticiones(
                                reps);
                    }
                }
            }

            // Agrega el bloque al ejercicio
            ejercicio.agregarBloque(
                    bloque);
        }

        // Guarda el entrenamiento
        entrenamientoRepository.save(
                entrenamiento);
    }

    // Elimina un ejercicio de un día
    public void eliminarEjercicioDelDia(
            int dia,
            int ejercicioIndex) {

        Entrenamiento entrenamiento = null;

        for (Entrenamiento e : entrenamientoRepository.findAll()) {

            if (e.getDia() == dia) {
                entrenamiento = e;
                break;
            }
        }

        if (entrenamiento == null) {
            return;
        }

        entrenamiento.eliminarEjercicio(
                ejercicioIndex);

        entrenamientoRepository.save(
                entrenamiento);
    }

        // Mueve un ejercicio hacia arriba
        public void moverEjercicioArriba(
            int dia,
            int ejercicioIndex) {

        moverEjercicio(
            dia,
            ejercicioIndex,
            ejercicioIndex - 1);
        }

        // Mueve un ejercicio hacia abajo
        public void moverEjercicioAbajo(
            int dia,
            int ejercicioIndex) {

        moverEjercicio(
            dia,
            ejercicioIndex,
            ejercicioIndex + 1);
        }

        // Cambia el orden de dos ejercicios
        private void moverEjercicio(
            int dia,
            int ejercicioIndex,
            int nuevoIndice) {

        Entrenamiento entrenamiento = null;

        for (Entrenamiento e : entrenamientoRepository.findAll()) {

            if (e.getDia() == dia) {
            entrenamiento = e;
            break;
            }
        }

        if (entrenamiento == null
            || ejercicioIndex < 0
            || nuevoIndice < 0
            || ejercicioIndex >= entrenamiento
                .getEjercicios()
                .size()
            || nuevoIndice >= entrenamiento
                .getEjercicios()
                .size()) {
            return;
        }

        Collections.swap(
            entrenamiento.getEjercicios(),
            ejercicioIndex,
            nuevoIndice);

        entrenamientoRepository.save(
            entrenamiento);
        }

    // Obtiene un EjercicioEntrenamiento por ID
    public EjercicioEntrenamiento obtenerEjercicioEntrenamiento(int id) {
        for (Entrenamiento entrenamiento : entrenamientoRepository.findAll()) {
            for (EjercicioEntrenamiento ee : entrenamiento.getEjercicios()) {
                if (ee.getId() == id) {
                    return ee;
                }
            }
        }
        return null;
    }

    // Guarda una serie realizada
    public void guardarResultadoSerie(
            int ejercicioEntrenamientoId,
            int dia,
            int numeroBloque,
            int numeroSerie,
            double peso,
            int repeticiones,
            int repeticionesParte2) {

        EjercicioEntrenamiento ejercicioEntrenamiento =
                obtenerEjercicioEntrenamiento(ejercicioEntrenamientoId);

        Ejercicio ejercicio = ejercicioEntrenamiento != null
                ? ejercicioEntrenamiento.getEjercicio()
                : ejercicioRepository.findById(ejercicioEntrenamientoId).orElse(null);

        if (ejercicio == null
                || peso < 0
                || repeticiones < 0
                || repeticionesParte2 < 0) {
            return;
        }

        java.time.LocalDate hoy = java.time.LocalDate.now();

        if (ejercicioEntrenamiento != null) {
            if (resultadoSerieRepository
                    .existsByEjercicioEntrenamientoIdAndNumeroBloqueAndNumeroSerieAndFecha(
                            ejercicioEntrenamientoId,
                            numeroBloque,
                            numeroSerie,
                            hoy)) {
                return;
            }
        } else {
            if (resultadoSerieRepository
                    .existsByEjercicioIdAndDiaAndNumeroBloqueAndNumeroSerieAndFecha(
                            ejercicio.getId(),
                            dia,
                            numeroBloque,
                            numeroSerie,
                            hoy)) {
                return;
            }
        }

        double rm = obtenerRM(ejercicio.getId());

        ResultadoSerie resultado = new ResultadoSerie(
                ejercicio,
                ejercicioEntrenamiento,
                dia,
                hoy,
                numeroBloque,
                numeroSerie,
                peso,
                repeticiones,
                repeticionesParte2,
                rm);

        resultadoSerieRepository.save(resultado);
    }

    // Guarda el resultado del jugador
    public void guardarResultadoSerie(
            Usuario jugador,
            int ejercicioEntrenamientoId,
            int dia,
            int numeroBloque,
            int numeroSerie,
            double peso,
            int repeticiones,
            int repeticionesParte2) {

        EjercicioEntrenamiento ejercicioEntrenamiento =
                obtenerEjercicioEntrenamiento(ejercicioEntrenamientoId);

        Ejercicio ejercicio = ejercicioEntrenamiento != null
                ? ejercicioEntrenamiento.getEjercicio()
                : ejercicioRepository.findById(ejercicioEntrenamientoId).orElse(null);

        if (ejercicio == null
                || peso < 0
                || repeticiones < 0
                || repeticionesParte2 < 0) {
            return;
        }

        java.time.LocalDate hoy = java.time.LocalDate.now();

        if (ejercicioEntrenamiento != null) {
            if (resultadoSerieRepository
                    .existsByJugadorIdAndEjercicioEntrenamientoIdAndNumeroBloqueAndNumeroSerieAndFecha(
                            jugador.getId(),
                            ejercicioEntrenamientoId,
                            numeroBloque,
                            numeroSerie,
                            hoy)) {
                return;
            }
        } else {
            if (resultadoSerieRepository
                    .existsByJugadorIdAndEjercicioIdAndDiaAndNumeroBloqueAndNumeroSerieAndFecha(
                            jugador.getId(),
                            ejercicio.getId(),
                            dia,
                            numeroBloque,
                            numeroSerie,
                            hoy)) {
                return;
            }
        }

        ResultadoSerie resultado = new ResultadoSerie(
                ejercicio,
                ejercicioEntrenamiento,
                dia,
                hoy,
                numeroBloque,
                numeroSerie,
                peso,
                repeticiones,
                repeticionesParte2,
                obtenerRM(jugador, ejercicio.getId()));

        resultado.setJugador(jugador);
        resultadoSerieRepository.save(resultado);
    }

    // Indica si la serie ya fue registrada durante la sesión de hoy
    public boolean serieCompletadaHoy(
            int ejercicioEntrenamientoId,
            int dia,
            int numeroBloque,
            int numeroSerie) {

        return resultadoSerieRepository
                .existsByEjercicioEntrenamientoIdAndNumeroBloqueAndNumeroSerieAndFecha(
                        ejercicioEntrenamientoId,
                        numeroBloque,
                        numeroSerie,
                        java.time.LocalDate.now());
    }

    // Comprueba una serie del jugador
    public boolean serieCompletadaHoy(
            Usuario jugador,
            int ejercicioEntrenamientoId,
            int dia,
            int numeroBloque,
            int numeroSerie) {

        return resultadoSerieRepository
                .existsByJugadorIdAndEjercicioEntrenamientoIdAndNumeroBloqueAndNumeroSerieAndFecha(
                        jugador.getId(),
                        ejercicioEntrenamientoId,
                        numeroBloque,
                        numeroSerie,
                        java.time.LocalDate.now());
    }

    // Cantidad de series registradas en la sesión actual
    public long obtenerSeriesCompletadasHoy(Entrenamiento entrenamiento) {

        long completadas = 0;
        java.time.LocalDate hoy = java.time.LocalDate.now();

        for (EjercicioEntrenamiento ejercicio : entrenamiento.getEjercicios()) {
            for (BloqueCarga bloque : ejercicio.getBloques()) {
                for (int indice = 0;
                        indice < bloque.getRepeticiones().size();
                        indice++) {

                    boolean registrada = resultadoSerieRepository
                            .existsByEjercicioEntrenamientoIdAndNumeroBloqueAndNumeroSerieAndFecha(
                                    ejercicio.getId(),
                                    bloque.getNumeroBloque(),
                                    indice + 1,
                                    hoy);

                    if (registrada) {
                        completadas++;
                    }
                }
            }
        }

        return completadas;
    }

    // Cuenta series del jugador
    public long obtenerSeriesCompletadasHoy(
            Usuario jugador,
            Entrenamiento entrenamiento) {

        long completadas = 0;
        java.time.LocalDate hoy = java.time.LocalDate.now();

        for (EjercicioEntrenamiento ejercicio :
                entrenamiento.getEjercicios()) {

            for (BloqueCarga bloque : ejercicio.getBloques()) {

                for (int indice = 0;
                        indice < bloque.getRepeticiones().size();
                        indice++) {

                    boolean registrada = resultadoSerieRepository
                            .existsByJugadorIdAndEjercicioEntrenamientoIdAndNumeroBloqueAndNumeroSerieAndFecha(
                                    jugador.getId(),
                                    ejercicio.getId(),
                                    bloque.getNumeroBloque(),
                                    indice + 1,
                                    hoy);

                    if (registrada) {
                        completadas++;
                    }
                }
            }
        }

        return completadas;
    }

    // Total de series planificadas para calcular el progreso de la sesión
    public int obtenerTotalSeries(Entrenamiento entrenamiento) {

        int total = 0;

        for (EjercicioEntrenamiento ejercicio : entrenamiento.getEjercicios()) {
            for (BloqueCarga bloque : ejercicio.getBloques()) {
                total += bloque.getRepeticiones().size();
            }
        }

        return total;
    }
}
