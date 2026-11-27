package com.entrenamiento.app_entrenamiento.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.entrenamiento.app_entrenamiento.model.PlanAsignado;

// Las semanas, días, ejercicios y series se guardan en cascada desde
// PlanAsignado.
public interface PlanAsignadoRepository extends JpaRepository<PlanAsignado, Integer> {

    // A lo sumo uno: lo asegura el índice único parcial ux_plan_asignado_activo.
    Optional<PlanAsignado> findByJugadorIdAndActivoTrue(int jugadorId);

    // Del más nuevo al más viejo.
    List<PlanAsignado> findByJugadorIdOrderByAsignadoEnDescIdDesc(int jugadorId);

    // Unificar (decisión 81): los ejercicios del día del duplicado pasan al que queda.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE plan_asignado_ejercicio SET ejercicio_id = :queda "
            + "WHERE ejercicio_id = :duplicado", nativeQuery = true)
    int unificarEjercicio(@Param("duplicado") int duplicado, @Param("queda") int queda);

    // Unificar (decisión 81): las series en % del duplicado pasan al que queda.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE plan_asignado_serie SET ejercicio_base_id = :queda "
            + "WHERE ejercicio_base_id = :duplicado", nativeQuery = true)
    int unificarEjercicioBase(@Param("duplicado") int duplicado, @Param("queda") int queda);
}
