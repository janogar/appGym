package com.entrenamiento.app_entrenamiento.repository;

import com.entrenamiento.app_entrenamiento.model.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.init.*;
import com.entrenamiento.app_entrenamiento.util.*;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EjercicioRepository
        extends JpaRepository<Ejercicio, Integer> {

    boolean existsByNombreIgnoreCase(String nombre);

    // Para editar: el nombre de otro ejercicio, no el propio.
    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, int id);

    List<Ejercicio> findByActivoTrue();

    // Usado (sección 5, decisión 80): aparece en una plantilla o un plan
    // asignado, como ejercicio o como ejercicio base de una serie, en un
    // resultado del plan o en un RegistroRM.
    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM plantilla_ejercicio WHERE ejercicio_id = :id)
                OR EXISTS (SELECT 1 FROM plantilla_serie WHERE ejercicio_base_id = :id)
                OR EXISTS (SELECT 1 FROM plan_asignado_ejercicio WHERE ejercicio_id = :id)
                OR EXISTS (SELECT 1 FROM plan_asignado_serie WHERE ejercicio_base_id = :id)
                OR EXISTS (SELECT 1 FROM resultado_serie_plan WHERE ejercicio_id = :id)
                OR EXISTS (SELECT 1 FROM registrorm WHERE ejercicio_id = :id)
            """, nativeQuery = true)
    boolean estaUsado(@Param("id") int id);
}
