package com.entrenamiento.app_entrenamiento.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.entrenamiento.app_entrenamiento.model.PlanAsignado;

// Las semanas, días, ejercicios y series se guardan en cascada desde
// PlanAsignado.
public interface PlanAsignadoRepository extends JpaRepository<PlanAsignado, Integer> {

    // A lo sumo uno: lo asegura el índice único parcial ux_plan_asignado_activo.
    Optional<PlanAsignado> findByJugadorIdAndActivoTrue(int jugadorId);

    // Del más nuevo al más viejo.
    List<PlanAsignado> findByJugadorIdOrderByAsignadoEnDescIdDesc(int jugadorId);
}
