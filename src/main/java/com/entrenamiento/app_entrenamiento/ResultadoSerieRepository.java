package com.entrenamiento.app_entrenamiento;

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

    boolean existsByEjercicioIdAndDiaAndNumeroBloqueAndNumeroSerieAndFecha(
            int ejercicioId,
            int dia,
            int numeroBloque,
            int numeroSerie,
            LocalDate fecha);

    boolean existsByJugadorIdAndEjercicioIdAndDiaAndNumeroBloqueAndNumeroSerieAndFecha(
            int jugadorId,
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
}
