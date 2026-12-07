package com.entrenamiento.app_entrenamiento.repository;

import java.time.LocalDate;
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

    // Panel del entrenador (T151): dolor 4 o 5 sin leer de los días del rango,
    // del día más nuevo al más viejo.
    @Query("""
            SELECT DISTINCT s FROM SensacionDia s
            JOIN FETCH s.dia d JOIN FETCH d.semana sem JOIN FETCH sem.plan p
            LEFT JOIN FETCH s.zonas
            WHERE p.jugador.id IN :jugadorIds
              AND s.dolor >= 4
              AND s.leidoEn IS NULL
              AND d.fechaActual BETWEEN :desde AND :hasta
            ORDER BY d.fechaActual DESC, s.id DESC
            """)
    List<SensacionDia> findDolorAltoSinLeerDeJugadores(
            @Param("jugadorIds") List<Integer> jugadorIds,
            @Param("desde") LocalDate desde,
            @Param("hasta") LocalDate hasta);
}
