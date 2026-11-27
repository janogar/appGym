package com.entrenamiento.app_entrenamiento.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.entrenamiento.app_entrenamiento.model.Plantilla;

// Las semanas, días, ejercicios y series se guardan en cascada desde Plantilla.
public interface PlantillaRepository extends JpaRepository<Plantilla, Integer> {

    List<Plantilla> findByEntrenadorIdOrderByCreadaEnDescIdDesc(int entrenadorId);

    List<Plantilla> findAllByOrderByCreadaEnDescIdDesc();
}
