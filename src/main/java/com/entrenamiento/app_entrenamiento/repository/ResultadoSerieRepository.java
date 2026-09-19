package com.entrenamiento.app_entrenamiento.repository;

import com.entrenamiento.app_entrenamiento.model.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.controller.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.init.*;
import com.entrenamiento.app_entrenamiento.util.*;

import java.util.List;
import java.time.LocalDate;

import org.springframework.data.jpa.repository.JpaRepository;

// Repository de resultados
public interface ResultadoSerieRepository
                extends JpaRepository<ResultadoSerie, Integer> {

        List<ResultadoSerie> findByEjercicioIdOrderByFechaDesc(int ejercicioId);

        List<ResultadoSerie> findAllByOrderByFechaDesc();

        List<ResultadoSerie> findByJugadorIdOrderByFechaDesc(int jugadorId);

        List<ResultadoSerie> findByJugadorIdAndEjercicioIdOrderByFechaDesc(
                        int jugadorId,
                        int ejercicioId);

        List<ResultadoSerie> findByJugadorIdAndDiaAndFecha(
                        int jugadorId,
                        int dia,
                        LocalDate fecha);

        List<ResultadoSerie> findByDiaAndFecha(
                        int dia,
                        LocalDate fecha);

        // =========================================================
        // CONSULTAS ANTIGUAS POR FECHA
        // =========================================================

        boolean existsByEjercicioIdAndDiaAndNumeroBloqueAndNumeroSerieAndFecha(
                        int ejercicioId,
                        int dia,
                        int numeroBloque,
                        int numeroSerie,
                        LocalDate fecha);

        boolean existsByEjercicioEntrenamientoIdAndNumeroBloqueAndNumeroSerieAndFecha(
                        int ejercicioEntrenamientoId,
                        int numeroBloque,
                        int numeroSerie,
                        LocalDate fecha);

        boolean existsByJugadorIdAndEjercicioEntrenamientoIdAndNumeroBloqueAndNumeroSerieAndFecha(
                        int jugadorId,
                        int ejercicioEntrenamientoId,
                        int numeroBloque,
                        int numeroSerie,
                        LocalDate fecha);

        // =========================================================
        // CONSULTAS POR SEMANA
        // =========================================================

        // Comprueba si una serie ya fue realizada
        // dentro de una semana concreta
        boolean existsBySemanaIdAndEjercicioEntrenamientoIdAndNumeroBloqueAndNumeroSerie(
                        int semanaId,
                        int ejercicioEntrenamientoId,
                        int numeroBloque,
                        int numeroSerie);

        // Comprueba si una serie del jugador ya fue realizada
        // dentro de una semana concreta
        boolean existsBySemanaIdAndJugadorIdAndEjercicioEntrenamientoIdAndNumeroBloqueAndNumeroSerie(
                        int semanaId,
                        int jugadorId,
                        int ejercicioEntrenamientoId,
                        int numeroBloque,
                        int numeroSerie);
}