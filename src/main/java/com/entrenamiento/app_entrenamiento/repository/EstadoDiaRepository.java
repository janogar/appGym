package com.entrenamiento.app_entrenamiento.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.entrenamiento.app_entrenamiento.model.EstadoDia;

// Estados previos de los días del plan asignado (T86, decisión 128). A lo
// sumo uno por día: lo asegura uq_estado_dia_dia.
public interface EstadoDiaRepository extends JpaRepository<EstadoDia, Integer> {

    Optional<EstadoDia> findByDiaId(int diaId);

    boolean existsByDiaId(int diaId);

    // Los estados de los días del plan, para la lectura del plan (128).
    @Query("SELECT e FROM EstadoDia e WHERE e.dia.semana.plan.id = :planId")
    List<EstadoDia> findByPlanId(@Param("planId") int planId);
}
