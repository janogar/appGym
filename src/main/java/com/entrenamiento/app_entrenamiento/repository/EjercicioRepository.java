package com.entrenamiento.app_entrenamiento.repository;

import com.entrenamiento.app_entrenamiento.model.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.controller.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.init.*;
import com.entrenamiento.app_entrenamiento.util.*;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EjercicioRepository
        extends JpaRepository<Ejercicio, Integer> {

    boolean existsByNombreIgnoreCase(String nombre);
}