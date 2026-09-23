package com.entrenamiento.app_entrenamiento.service;

import com.entrenamiento.app_entrenamiento.model.*;
import com.entrenamiento.app_entrenamiento.repository.*;
import com.entrenamiento.app_entrenamiento.controller.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.init.*;
import com.entrenamiento.app_entrenamiento.util.*;

import java.util.List;
import java.util.Collections;
import java.util.Comparator;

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

    // Repository de semanas
    private SemanaEntrenamientoRepository semanaRepository;

    // Constructor e inyección de dependencias
    @Autowired
    public EntrenamientoService(
            EntrenamientoRepository entrenamientoRepository,
            EjercicioRepository ejercicioRepository,
            RegistroRMRepository registroRMRepository,
            ResultadoSerieRepository resultadoSerieRepository,
            SemanaEntrenamientoRepository semanaRepository) {

        this.entrenamientoRepository = entrenamientoRepository;
        this.ejercicioRepository = ejercicioRepository;
        this.registroRMRepository = registroRMRepository;
        this.resultadoSerieRepository = resultadoSerieRepository;
        this.semanaRepository = semanaRepository;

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

        return registros.stream()
                .max(Comparator
                        .comparing(RegistroRM::getFecha)
                        .thenComparing(RegistroRM::getId))
                .map(RegistroRM::getPeso)
                .orElse(0.0);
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

        return registros.stream()
                .max(Comparator
                        .comparing(RegistroRM::getFecha)
                        .thenComparing(RegistroRM::getId))
                .map(RegistroRM::getPeso)
                .orElse(0.0);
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

    // Crea los 5 días de un jugador
    public void crearEntrenamientosParaJugador(Usuario jugador) {

        List<Entrenamiento> existentes = obtenerEntrenamientos(jugador);

        for (int dia = 1; dia <= 5; dia++) {

            boolean existe = false;

            for (Entrenamiento entrenamiento : existentes) {

                if (entrenamiento.getDia() == dia) {
                    existe = true;
                    break;
                }
            }

            if (!existe) {

                Entrenamiento entrenamiento = new Entrenamiento(
                        dia,
                        "Entrenamiento Día " + dia);

                entrenamiento.setJugador(jugador);
                entrenamientoRepository.save(entrenamiento);

                existentes.add(entrenamiento);
            }
        }
    }

    // Obtiene un día concreto del jugador
    public Entrenamiento obtenerEntrenamiento(
            Usuario jugador,
            int dia) {

        for (Entrenamiento entrenamiento : obtenerEntrenamientos(jugador)) {

            if (entrenamiento.getDia() == dia) {
                return entrenamiento;
            }
        }

        return null;
    }

    private Entrenamiento obtenerEntrenamientoGlobal(
            int dia) {

        for (Entrenamiento entrenamiento : entrenamientoRepository.findAll()) {

            if (entrenamiento.getDia() == dia) {
                return entrenamiento;
            }
        }

        return null;
    }

    // Cambia el nombre del día del jugador
    public void cambiarNombreDia(
            Usuario jugador,
            int dia,
            String nombre) {

        if (jugador == null || nombre == null) {
            return;
        }

        Entrenamiento entrenamiento = entrenamientoRepository
                .findByJugadorIdAndDia(jugador.getId(), dia)
                .orElse(null);

        if (entrenamiento == null) {
            return;
        }

        String nombreLimpio = nombre.trim();

        if (nombreLimpio.isBlank()) {
            return;
        }

        entrenamiento.setNombre(nombreLimpio);
        entrenamientoRepository.save(entrenamiento);
    }

    // Cambia el nombre de un día
    public void cambiarNombreDia(
            int dia,
            String nombre) {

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

    // Agrega un ejercicio al día del jugador seleccionado
    public void agregarEjercicioAlDia(
            Usuario jugador,
            int dia,
            int ejercicioId) {

        Ejercicio ejercicioEncontrado = ejercicioRepository
                .findById(ejercicioId)
                .orElse(null);

        if (ejercicioEncontrado == null) {
            return;
        }

        if (jugador == null) {
            return;
        }

        crearEntrenamientosParaJugador(jugador);

        Entrenamiento entrenamiento = entrenamientoRepository
                .findByJugadorIdAndDia(jugador.getId(), dia)
                .orElse(null);

        if (entrenamiento == null) {
            return;
        }

        entrenamiento.agregarEjercicio(
                new EjercicioEntrenamiento(
                        ejercicioEncontrado));

        entrenamientoRepository.save(entrenamiento);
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
    public Jugador crearJugador(
            Usuario usuario) {

        Jugador jugador = new Jugador(usuario.getNombre());

        List<RegistroRM> registros = registroRMRepository
                .findByJugadorId(
                        usuario.getId());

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
            boolean[] combinadas,
            int[][] segundos,
            boolean[] usaSegundos) {

        Entrenamiento entrenamiento = obtenerEntrenamientoGlobal(dia);

        configurarEjercicioEnEntrenamiento(
                entrenamiento,
                ejercicioIndex,
                observacion,
                porcentajes,
                repeticiones,
                repeticionesParte2,
                combinadas,
                segundos,
                usaSegundos);
    }

    // Configura ejercicio del jugador seleccionado
    public void configurarEjercicio(
            Usuario jugador,
            int dia,
            int ejercicioEntrenamientoId,
            String observacion,
            double[] porcentajes,
            int[][] repeticiones,
            int[][] repeticionesParte2,
            boolean[] combinadas,
            int[][] segundos,
            boolean[] usaSegundos) {

        Entrenamiento entrenamiento = obtenerEntrenamiento(jugador, dia);

        configurarEjercicioEnEntrenamiento(
                entrenamiento,
                ejercicioEntrenamientoId,
                observacion,
                porcentajes,
                repeticiones,
                repeticionesParte2,
                combinadas,
                segundos,
                usaSegundos);
    }

    private void configurarEjercicioEnEntrenamiento(
            Entrenamiento entrenamiento,
            int ejercicioEntrenamientoId,
            String observacion,
            double[] porcentajes,
            int[][] repeticiones,
            int[][] repeticionesParte2,
            boolean[] combinadas,
            int[][] segundos,
            boolean[] usaSegundos) {

        if (entrenamiento == null) {
            return;
        }

        EjercicioEntrenamiento ejercicio = entrenamiento.obtenerEjercicio(
                ejercicioEntrenamientoId);

        if (ejercicio == null) {
            return;
        }

        ejercicio.setObservacion(
                observacion == null
                        ? ""
                        : observacion.trim());

        ejercicio.limpiarBloques();

        boolean usaRM = "P".equalsIgnoreCase(
                ejercicio.getEjercicio().getTipo());

        for (int i = 0; i < 5; i++) {

            boolean modoSegundos = usaSegundos != null
                    && usaSegundos[i];

            boolean modoCombinado = combinadas != null
                    && combinadas[i]
                    && !modoSegundos;

            double porcentaje = usaRM
                    ? porcentajes[i]
                    : 0;

            boolean hayDatos = false;

            for (int j = 0; j < 5; j++) {

                if (modoSegundos) {

                    hayDatos = hayDatos
                            || segundos[i][j] > 0;

                } else {

                    hayDatos = hayDatos
                            || repeticiones[i][j] > 0;

                    if (modoCombinado) {

                        hayDatos = hayDatos
                                || repeticionesParte2[i][j] > 0;
                    }
                }
            }

            if (!hayDatos) {
                continue;
            }

            BloqueCarga bloque = new BloqueCarga(
                    i + 1,
                    porcentaje);

            bloque.setUsaSegundos(
                    modoSegundos);

            if (modoSegundos) {

                for (int j = 0; j < 5; j++) {

                    if (segundos[i][j] > 0) {
                        bloque.agregarSegundos(
                                segundos[i][j]);
                    }
                }

            } else if (modoCombinado) {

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

                for (int j = 0; j < 5; j++) {

                    if (repeticiones[i][j] > 0) {

                        bloque.agregarRepeticiones(
                                repeticiones[i][j]);
                    }
                }
            }

            ejercicio.agregarBloque(bloque);
        }

        entrenamientoRepository.save(entrenamiento);
    }

    // Elimina un ejercicio de un día
    public void eliminarEjercicioDelDia(
            int dia,
            int ejercicioIndex) {

        eliminarEjercicioDelEntrenamiento(
                obtenerEntrenamientoGlobal(dia),
                ejercicioIndex);
    }

    // Elimina ejercicio del jugador seleccionado
    public void eliminarEjercicioDelDia(
            Usuario jugador,
            int dia,
            int ejercicioEntrenamientoId) {

        eliminarEjercicioDelEntrenamiento(
                obtenerEntrenamiento(jugador, dia),
                ejercicioEntrenamientoId);
    }

    private void eliminarEjercicioDelEntrenamiento(
            Entrenamiento entrenamiento,
            int ejercicioEntrenamientoId) {

        if (entrenamiento == null) {
            return;
        }

        if (entrenamiento.eliminarEjercicio(
                ejercicioEntrenamientoId)) {

            entrenamientoRepository.save(
                    entrenamiento);
        }
    }

    // Mueve un ejercicio hacia arriba
    public void moverEjercicioArriba(
            int dia,
            int ejercicioIndex) {

        moverEjercicio(
                obtenerEntrenamientoGlobal(dia),
                ejercicioIndex,
                ejercicioIndex - 1);
    }

    // Mueve ejercicio del jugador hacia arriba
    public void moverEjercicioArriba(
            Usuario jugador,
            int dia,
            int ejercicioEntrenamientoId) {

        moverEjercicioPorId(
                jugador,
                dia,
                ejercicioEntrenamientoId,
                -1);
    }

    // Mueve un ejercicio hacia abajo
    public void moverEjercicioAbajo(
            int dia,
            int ejercicioIndex) {

        moverEjercicio(
                obtenerEntrenamientoGlobal(dia),
                ejercicioIndex,
                ejercicioIndex + 1);
    }

    // Mueve ejercicio del jugador hacia abajo
    public void moverEjercicioAbajo(
            Usuario jugador,
            int dia,
            int ejercicioEntrenamientoId) {

        moverEjercicioPorId(
                jugador,
                dia,
                ejercicioEntrenamientoId,
                1);
    }

    private void moverEjercicioPorId(
            Usuario jugador,
            int dia,
            int ejercicioEntrenamientoId,
            int desplazamiento) {

        Entrenamiento entrenamiento = obtenerEntrenamiento(jugador, dia);

        if (entrenamiento == null) {
            return;
        }

        int indice = -1;

        for (int i = 0; i < entrenamiento.getEjercicios().size(); i++) {

            if (entrenamiento
                    .getEjercicios()
                    .get(i)
                    .getId() == ejercicioEntrenamientoId) {

                indice = i;
                break;
            }
        }

        if (indice < 0) {
            return;
        }

        moverEjercicio(
                entrenamiento,
                indice,
                indice + desplazamiento);
    }

    // Cambia el orden de dos ejercicios
    private void moverEjercicio(
            Entrenamiento entrenamiento,
            int ejercicioIndex,
            int nuevoIndice) {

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
    public EjercicioEntrenamiento obtenerEjercicioEntrenamiento(
            int id) {

        for (Entrenamiento entrenamiento : entrenamientoRepository.findAll()) {

            for (EjercicioEntrenamiento ee : entrenamiento.getEjercicios()) {

                if (ee.getId() == id) {
                    return ee;
                }
            }
        }

        return null;
    }

    public EjercicioEntrenamiento obtenerEjercicioEntrenamiento(
            Usuario jugador,
            int dia,
            int ejercicioEntrenamientoId) {

        Entrenamiento entrenamiento = obtenerEntrenamiento(
                jugador,
                dia);

        return entrenamiento == null
                ? null
                : entrenamiento.obtenerEjercicio(
                        ejercicioEntrenamientoId);
    }

    // =========================================================
    // SEMANA ACTIVA
    // =========================================================

    // Obtiene la semana activa.
    // Si el jugador todavía no tiene una,
    // crea automáticamente la Semana 1.
    private SemanaEntrenamiento obtenerOCrearSemanaActiva(
            Usuario jugador) {

        return semanaRepository
                .findByJugadorIdAndActivaTrue(
                        jugador.getId())
                .orElseGet(() -> {

                    SemanaEntrenamiento semana = new SemanaEntrenamiento(
                            1,
                            java.time.LocalDate.now(),
                            java.time.LocalDate.now().plusDays(6),
                            jugador);

                    semana.setActiva(true);

                    return semanaRepository.save(
                            semana);
                });
    }

    // =========================================================
    // RESULTADOS DE SERIES
    // =========================================================

    // Guarda una serie realizada
    public void guardarResultadoSerie(
            int ejercicioEntrenamientoId,
            int dia,
            int numeroBloque,
            int numeroSerie,
            double peso,
            int repeticiones,
            int repeticionesParte2) {

        EjercicioEntrenamiento ejercicioEntrenamiento = obtenerEjercicioEntrenamiento(
                ejercicioEntrenamientoId);

        if (ejercicioEntrenamiento == null) {
            return;
        }

        Ejercicio ejercicio = ejercicioEntrenamiento.getEjercicio();

        if (ejercicio == null
                || peso < 0
                || repeticiones < 0
                || repeticionesParte2 < 0) {

            return;
        }

        java.time.LocalDate hoy = java.time.LocalDate.now();

        if (resultadoSerieRepository
                .existsByEjercicioEntrenamientoIdAndNumeroBloqueAndNumeroSerieAndFecha(
                        ejercicioEntrenamientoId,
                        numeroBloque,
                        numeroSerie,
                        hoy)) {

            return;
        }

        double rm = obtenerRM(
                ejercicio.getId());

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

        resultadoSerieRepository.save(
                resultado);
    }

    // Guarda resultado con firma antigua
    public void guardarResultadoSerie(
            Usuario jugador,
            int ejercicioEntrenamientoId,
            int dia,
            int numeroBloque,
            int numeroSerie,
            double peso,
            int repeticiones,
            int repeticionesParte2) {

        guardarResultadoSerie(
                jugador,
                ejercicioEntrenamientoId,
                dia,
                numeroBloque,
                numeroSerie,
                peso,
                repeticiones,
                repeticionesParte2,
                0,
                null);
    }

    // =========================================================
    // RESULTADO DEL JUGADOR
    // =========================================================

    // Guarda el resultado del jugador
    public void guardarResultadoSerie(
            Usuario jugador,
            int ejercicioEntrenamientoId,
            int dia,
            int numeroBloque,
            int numeroSerie,
            double peso,
            int repeticiones,
            int repeticionesParte2,
            int segundos,
            Double alturaSaltoCm) {

        EjercicioEntrenamiento ejercicioEntrenamiento = obtenerEjercicioEntrenamiento(
                jugador,
                dia,
                ejercicioEntrenamientoId);

        Ejercicio ejercicio = ejercicioEntrenamiento == null
                ? null
                : ejercicioEntrenamiento
                        .getEjercicio();

        if (ejercicio == null
                || peso < 0
                || repeticiones < 0
                || repeticionesParte2 < 0
                || segundos < 0
                || (alturaSaltoCm != null
                        && alturaSaltoCm < 0)) {

            return;
        }

        // =====================================================
        // SEMANA ACTIVA
        // =====================================================

        SemanaEntrenamiento semana = obtenerOCrearSemanaActiva(jugador);

        // =====================================================
        // COMPROBAR SI YA ESTÁ HECHA
        // =====================================================

        if (resultadoSerieRepository
                .existsBySemanaIdAndJugadorIdAndEjercicioEntrenamientoIdAndNumeroBloqueAndNumeroSerie(
                        semana.getId(),
                        jugador.getId(),
                        ejercicioEntrenamientoId,
                        numeroBloque,
                        numeroSerie)) {

            return;
        }

        java.time.LocalDate hoy = java.time.LocalDate.now();

        // Guardamos el RM que tenía el jugador
        // antes de realizar esta serie
        double rmAnterior = obtenerRM(
                jugador,
                ejercicio.getId());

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
                rmAnterior);

        resultado.setJugador(jugador);

        // Asociamos el resultado con la semana activa
        resultado.setSemana(semana);

        resultado.setSegundos(
                segundos);

        resultado.setAlturaSaltoCm(
                alturaSaltoCm);

        resultadoSerieRepository.save(
                resultado);

        // Actualizamos el RM
        actualizarRMSiSuperaRM(
                jugador,
                ejercicio,
                peso,
                repeticiones);
    }

    // Actualiza el RM automáticamente
    // para cualquier ejercicio con peso
    private void actualizarRMSiSuperaRM(
            Usuario jugador,
            Ejercicio ejercicio,
            double peso,
            int repeticiones) {

        if (ejercicio == null
                || repeticiones <= 0
                || peso <= 0) {

            return;
        }

        double rmActual = obtenerRM(
                jugador,
                ejercicio.getId());

        if (peso > rmActual) {

            guardarRM(
                    jugador,
                    ejercicio.getId(),
                    peso);
        }
    }

    // =========================================================
    // SERIES COMPLETADAS
    // =========================================================

    // Indica si la serie ya fue registrada
    // en la semana activa
    public boolean serieCompletadaHoy(
            int ejercicioEntrenamientoId,
            int dia,
            int numeroBloque,
            int numeroSerie) {

        return false;
    }

    // Comprueba una serie del jugador
    // dentro de la semana activa
    public boolean serieCompletadaHoy(
            Usuario jugador,
            int ejercicioEntrenamientoId,
            int dia,
            int numeroBloque,
            int numeroSerie) {

        SemanaEntrenamiento semana = semanaRepository
                .findByJugadorIdAndActivaTrue(
                        jugador.getId())
                .orElse(null);

        if (semana == null) {
            return false;
        }

        return resultadoSerieRepository
                .existsBySemanaIdAndJugadorIdAndEjercicioEntrenamientoIdAndNumeroBloqueAndNumeroSerie(
                        semana.getId(),
                        jugador.getId(),
                        ejercicioEntrenamientoId,
                        numeroBloque,
                        numeroSerie);
    }

    // Cantidad de series registradas en la sesión actual
    public long obtenerSeriesCompletadasHoy(
            Entrenamiento entrenamiento) {

        long completadas = 0;

        for (EjercicioEntrenamiento ejercicio : entrenamiento.getEjercicios()) {

            for (BloqueCarga bloque : ejercicio.getBloques()) {

                for (int indice = 0; indice < (bloque.isUsaSegundos()
                        ? bloque.getSegundos().size()
                        : bloque.getRepeticiones().size()); indice++) {

                    boolean registrada = resultadoSerieRepository
                            .existsByEjercicioEntrenamientoIdAndNumeroBloqueAndNumeroSerieAndFecha(
                                    ejercicio.getId(),
                                    bloque.getNumeroBloque(),
                                    indice + 1,
                                    java.time.LocalDate.now());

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

        SemanaEntrenamiento semana = semanaRepository
                .findByJugadorIdAndActivaTrue(
                        jugador.getId())
                .orElse(null);

        if (semana == null) {
            return 0;
        }

        for (EjercicioEntrenamiento ejercicio : entrenamiento.getEjercicios()) {

            for (BloqueCarga bloque : ejercicio.getBloques()) {

                for (int indice = 0; indice < (bloque.isUsaSegundos()
                        ? bloque.getSegundos().size()
                        : bloque.getRepeticiones().size()); indice++) {

                    boolean registrada = resultadoSerieRepository
                            .existsBySemanaIdAndJugadorIdAndEjercicioEntrenamientoIdAndNumeroBloqueAndNumeroSerie(
                                    semana.getId(),
                                    jugador.getId(),
                                    ejercicio.getId(),
                                    bloque.getNumeroBloque(),
                                    indice + 1);

                    if (registrada) {
                        completadas++;
                    }
                }
            }
        }

        return completadas;
    }

    // Total de series planificadas para calcular
    // el progreso de la sesión
    public int obtenerTotalSeries(
            Entrenamiento entrenamiento) {

        int total = 0;

        for (EjercicioEntrenamiento ejercicio : entrenamiento.getEjercicios()) {

            for (BloqueCarga bloque : ejercicio.getBloques()) {

                total += bloque.isUsaSegundos()
                        ? bloque.getSegundos().size()
                        : bloque.getRepeticiones().size();
            }
        }

        return total;
    }
}