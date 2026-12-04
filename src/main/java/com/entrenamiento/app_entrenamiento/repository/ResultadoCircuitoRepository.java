package com.entrenamiento.app_entrenamiento.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.entrenamiento.app_entrenamiento.model.ResultadoCircuito;

// Resultados de los circuitos del plan asignado (T129, decisión 154). A lo
// sumo uno por ejercicio inicio de circuito (uq_resultado_circuito_ejercicio_dia).
public interface ResultadoCircuitoRepository extends JpaRepository<ResultadoCircuito, Integer> {

    Optional<ResultadoCircuito> findByEjercicioDiaId(int ejercicioDiaId);

    boolean existsByEjercicioDiaId(int ejercicioDiaId);

    @Query("SELECT DISTINCT r FROM ResultadoCircuito r LEFT JOIN FETCH r.tiemposVueltas "
            + "WHERE r.ejercicioDia.dia.semana.plan.id = :planId")
    List<ResultadoCircuito> findByPlanId(@Param("planId") int planId);

    // Borrado programado (decisión 84): todos los resultados de circuito del jugador.
    // Nativo para que PostgreSQL borre en cascada resultado_circuito_vuelta.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "DELETE FROM resultado_circuito WHERE jugador_id = :jugadorId", nativeQuery = true)
    int borrarDelJugador(@Param("jugadorId") int jugadorId);
}
