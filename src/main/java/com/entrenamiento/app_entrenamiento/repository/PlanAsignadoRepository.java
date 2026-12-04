package com.entrenamiento.app_entrenamiento.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.entrenamiento.app_entrenamiento.model.PlanAsignado;

// Las semanas, días, ejercicios y series se guardan en cascada desde
// PlanAsignado.
public interface PlanAsignadoRepository extends JpaRepository<PlanAsignado, Integer> {

    // Resumen por día del plan activo en la semana ISO hasta hoy (T83, decisión 125).
    record ResumenDiaSemana(
            int jugadorId,
            int diaId,
            LocalDate fechaActual,
            long seriesPlanificadas,
            long seriesHechas) {
    }

    // A lo sumo uno: lo asegura el índice único parcial ux_plan_asignado_activo.
    Optional<PlanAsignado> findByJugadorIdAndActivoTrue(int jugadorId);

    // Planes activos de los jugadores dados (a lo sumo uno por jugador).
    @Query("SELECT p FROM PlanAsignado p WHERE p.activo = true AND p.jugador.id IN :jugadorIds")
    List<PlanAsignado> findActivosPorJugadores(@Param("jugadorIds") List<Integer> jugadorIds);

    // Días del plan activo con fechaActual en [desde, hasta], con sus series
    // planificadas (incluidas SIN_CARGA, decisión 76) y las hechas (incluyendo
    // series de circuitos con resultado, decisión 154).
    @Query("""
            SELECT new com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository$ResumenDiaSemana(
                    p.jugador.id,
                    d.id,
                    d.fechaActual,
                    COUNT(DISTINCT s.id),
                    COUNT(DISTINCT CASE
                            WHEN r.id IS NOT NULL OR EXISTS (
                                SELECT 1 FROM ResultadoCircuito rc
                                WHERE rc.ejercicioDia.dia = d
                                  AND rc.ejercicioDia.circuito = true
                                  AND rc.ejercicioDia.orden <= e.orden
                                  AND NOT EXISTS (
                                      SELECT 1 FROM PlanAsignadoEjercicio m
                                      WHERE m.dia = d
                                        AND m.orden > rc.ejercicioDia.orden
                                        AND m.orden <= e.orden
                                        AND m.combinadoConAnterior = false
                                  )
                            )
                            THEN s.id
                            ELSE NULL
                    END))
            FROM PlanAsignadoDia d
            JOIN d.semana sem
            JOIN sem.plan p
            LEFT JOIN d.ejercicios e
            LEFT JOIN e.series s
            LEFT JOIN ResultadoSeriePlan r ON r.serie = s
            WHERE p.activo = true
              AND p.jugador.id IN :jugadorIds
              AND d.fechaActual BETWEEN :desde AND :hasta
            GROUP BY p.jugador.id, d.id, d.fechaActual
            """)
    List<ResumenDiaSemana> resumenDiasSemana(
            @Param("jugadorIds") List<Integer> jugadorIds,
            @Param("desde") LocalDate desde,
            @Param("hasta") LocalDate hasta);

    // Del más nuevo al más viejo.
    List<PlanAsignado> findByJugadorIdOrderByAsignadoEnDescIdDesc(int jugadorId);

    // Unificar (decisión 81): los ejercicios del día del duplicado pasan al que queda.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE plan_asignado_ejercicio SET ejercicio_id = :queda "
            + "WHERE ejercicio_id = :duplicado", nativeQuery = true)
    int unificarEjercicio(@Param("duplicado") int duplicado, @Param("queda") int queda);

    // Unificar (decisión 81): las series en % del duplicado pasan al que queda.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE plan_asignado_serie SET ejercicio_base_id = :queda "
            + "WHERE ejercicio_base_id = :duplicado", nativeQuery = true)
    int unificarEjercicioBase(@Param("duplicado") int duplicado, @Param("queda") int queda);
}
