package com.entrenamiento.app_entrenamiento.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.entrenamiento.app_entrenamiento.model.ResultadoSeriePlan;

// Resultados de las series del plan asignado (T30). A lo sumo uno por serie:
// lo asegura uq_resultado_serie_plan_serie.
public interface ResultadoSeriePlanRepository extends JpaRepository<ResultadoSeriePlan, Integer> {

    Optional<ResultadoSeriePlan> findBySerieId(int serieId);

    boolean existsBySerieId(int serieId);

    // Los resultados de las series que siguen en el plan.
    @Query("SELECT r FROM ResultadoSeriePlan r WHERE r.serie.ejercicioDia.dia.semana.plan.id = :planId")
    List<ResultadoSeriePlan> findByPlanId(@Param("planId") int planId);

    // Todos los resultados del jugador en un ejercicio, también los que
    // quedaron sin serie (T31), del más nuevo al más viejo.
    List<ResultadoSeriePlan> findByJugadorIdAndEjercicioIdOrderByFechaDescIdDesc(int jugadorId, int ejercicioId);

    // Si alguna serie del día tiene resultado (el jugador ya no mueve el día).
    @Query("SELECT count(r) > 0 FROM ResultadoSeriePlan r WHERE r.serie.ejercicioDia.dia.id = :diaId")
    boolean existsByDiaId(@Param("diaId") int diaId);

    // Si alguna serie del ejercicio del día tiene resultado (no se reemplaza).
    @Query("SELECT count(r) > 0 FROM ResultadoSeriePlan r WHERE r.serie.ejercicioDia.id = :ejercicioDiaId")
    boolean existsByEjercicioDiaId(@Param("ejercicioDiaId") int ejercicioDiaId);

    // Unificar (decisión 81): solo cambia el ejercicio; peso, repeticiones y fecha no.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE resultado_serie_plan SET ejercicio_id = :queda "
            + "WHERE ejercicio_id = :duplicado", nativeQuery = true)
    int unificarEjercicio(@Param("duplicado") int duplicado, @Param("queda") int queda);

    // Borrado programado (decisión 84): todos los resultados del jugador.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM ResultadoSeriePlan r WHERE r.jugador.id = :jugadorId")
    int borrarDelJugador(@Param("jugadorId") int jugadorId);
}
