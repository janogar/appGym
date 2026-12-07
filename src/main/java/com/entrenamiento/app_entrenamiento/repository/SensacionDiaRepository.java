package com.entrenamiento.app_entrenamiento.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.entrenamiento.app_entrenamiento.model.SensacionDia;

// Sensaciones al terminar los días del plan asignado (T149, decisión 160). A
// lo sumo una por día: lo asegura uq_sensacion_dia_dia.
public interface SensacionDiaRepository extends JpaRepository<SensacionDia, Integer> {

    Optional<SensacionDia> findByDiaId(int diaId);

    boolean existsByDiaId(int diaId);

    // Las sensaciones de los días del plan, con sus zonas, para la lectura del
    // plan (160).
    @Query("SELECT DISTINCT s FROM SensacionDia s LEFT JOIN FETCH s.zonas WHERE s.dia.semana.plan.id = :planId")
    List<SensacionDia> findByPlanId(@Param("planId") int planId);
}
