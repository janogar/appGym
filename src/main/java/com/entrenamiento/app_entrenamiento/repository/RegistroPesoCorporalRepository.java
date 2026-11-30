package com.entrenamiento.app_entrenamiento.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.entrenamiento.app_entrenamiento.model.RegistroPesoCorporal;

public interface RegistroPesoCorporalRepository extends JpaRepository<RegistroPesoCorporal, Integer> {

    List<RegistroPesoCorporal> findByJugadorIdOrderByFechaDescIdDesc(int jugadorId);

    Optional<RegistroPesoCorporal> findByIdAndJugadorId(int id, int jugadorId);
}
