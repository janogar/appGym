package com.entrenamiento.app_entrenamiento.repository;

import com.entrenamiento.app_entrenamiento.model.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.init.*;
import com.entrenamiento.app_entrenamiento.util.*;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EjercicioRepository
        extends JpaRepository<Ejercicio, Integer> {

    boolean existsByNombreIgnoreCase(String nombre);

    List<Ejercicio> findByActivoTrue();

    // Usado (sección 5, decisión 80): aparece en una plantilla o un plan
    // asignado, como ejercicio o como ejercicio base de una serie, en un
    // resultado del plan, en un RegistroRM o referenciado como rm_base/rm_estimado_de.
    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM plantilla_ejercicio WHERE ejercicio_id = :id)
                OR EXISTS (SELECT 1 FROM plantilla_serie WHERE ejercicio_base_id = :id)
                OR EXISTS (SELECT 1 FROM plan_asignado_ejercicio WHERE ejercicio_id = :id)
                OR EXISTS (SELECT 1 FROM plan_asignado_serie WHERE ejercicio_base_id = :id)
                OR EXISTS (SELECT 1 FROM resultado_serie_plan WHERE ejercicio_id = :id)
                OR EXISTS (SELECT 1 FROM registrorm WHERE ejercicio_id = :id)
                OR EXISTS (SELECT 1 FROM ejercicio WHERE rm_base_id = :id OR rm_estimado_de_id = :id)
            """, nativeQuery = true)
    boolean estaUsado(@Param("id") int id);

    // Unificar (decisión 137): pasa las referencias de catálogo al que queda,
    // limpiando primero si el que queda apuntaba al duplicado para no violar el CHECK.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE ejercicio SET rm_base_id = NULL "
            + "WHERE id = :queda AND rm_base_id = :duplicado", nativeQuery = true)
    int limpiarRmBaseAlUnificar(@Param("duplicado") int duplicado, @Param("queda") int queda);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE ejercicio SET rm_base_id = :queda "
            + "WHERE rm_base_id = :duplicado AND id <> :queda", nativeQuery = true)
    int unificarRmBase(@Param("duplicado") int duplicado, @Param("queda") int queda);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE ejercicio SET rm_estimado_de_id = NULL, rm_estimado_porcentaje = NULL "
            + "WHERE id = :queda AND rm_estimado_de_id = :duplicado", nativeQuery = true)
    int limpiarRmEstimadoAlUnificar(@Param("duplicado") int duplicado, @Param("queda") int queda);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE ejercicio SET rm_estimado_de_id = :queda "
            + "WHERE rm_estimado_de_id = :duplicado AND id <> :queda", nativeQuery = true)
    int unificarRmEstimadoDe(@Param("duplicado") int duplicado, @Param("queda") int queda);
}
