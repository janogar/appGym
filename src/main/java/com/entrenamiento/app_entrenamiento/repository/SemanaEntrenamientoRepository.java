package com.entrenamiento.app_entrenamiento.repository;

import com.entrenamiento.app_entrenamiento.model.SemanaEntrenamiento;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SemanaEntrenamientoRepository
        extends JpaRepository<SemanaEntrenamiento, Integer> {

    List<SemanaEntrenamiento>
    findByJugadorIdOrderByNumeroSemanaAsc(int jugadorId);

    Optional<SemanaEntrenamiento>
    findByJugadorIdAndActivaTrue(int jugadorId);
}