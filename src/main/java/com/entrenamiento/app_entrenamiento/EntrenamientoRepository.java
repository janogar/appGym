package com.entrenamiento.app_entrenamiento;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EntrenamientoRepository
        extends JpaRepository<Entrenamiento, Integer> {

        List<Entrenamiento> findByJugadorIdOrderByDiaAsc(int jugadorId);
}