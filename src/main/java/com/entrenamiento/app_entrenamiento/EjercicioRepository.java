package com.entrenamiento.app_entrenamiento;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EjercicioRepository
        extends JpaRepository<Ejercicio, Integer> {
}