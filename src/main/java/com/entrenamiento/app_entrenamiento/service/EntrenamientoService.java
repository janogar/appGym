package com.entrenamiento.app_entrenamiento.service;

import com.entrenamiento.app_entrenamiento.model.*;
import com.entrenamiento.app_entrenamiento.repository.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.init.*;
import com.entrenamiento.app_entrenamiento.util.*;

import java.time.Clock;
import java.util.List;
import java.util.Comparator;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Lógica principal de entrenamientos
@Service
@Transactional
public class EntrenamientoService {

    // Repositories
    private EjercicioRepository ejercicioRepository;

    private RegistroRMRepository registroRMRepository;

    private EntrenamientoRepository entrenamientoRepository;

    private ResultadoSerieRepository resultadoSerieRepository;

    // Repository de semanas
    private SemanaEntrenamientoRepository semanaRepository;

    private final Clock clock;

    // Constructor e inyección de dependencias
    @Autowired
    public EntrenamientoService(
            EntrenamientoRepository entrenamientoRepository,
            EjercicioRepository ejercicioRepository,
            RegistroRMRepository registroRMRepository,
            ResultadoSerieRepository resultadoSerieRepository,
            SemanaEntrenamientoRepository semanaRepository,
            Clock clock) {

        this.entrenamientoRepository = entrenamientoRepository;
        this.ejercicioRepository = ejercicioRepository;
        this.registroRMRepository = registroRMRepository;
        this.resultadoSerieRepository = resultadoSerieRepository;
        this.semanaRepository = semanaRepository;
        this.clock = clock;

        crearEntrenamientos();
    }

    // =========================================================
    // RM
    // =========================================================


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
                java.time.LocalDate.now(clock));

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

    // =========================================================
    // EJERCICIOS
    // =========================================================

    // Guarda un ejercicio
    public void guardarEjercicio(
            Ejercicio ejercicio) {

        ejercicioRepository.save(
                ejercicio);
    }

    // =========================================================
    // EJERCICIOS DEL ENTRENAMIENTO
    // =========================================================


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
                            java.time.LocalDate.now(clock),
                            java.time.LocalDate.now(clock).plusDays(6),
                            jugador);

                    semana.setActiva(true);

                    return semanaRepository.save(
                            semana);
                });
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

        java.time.LocalDate hoy = java.time.LocalDate.now(clock);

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