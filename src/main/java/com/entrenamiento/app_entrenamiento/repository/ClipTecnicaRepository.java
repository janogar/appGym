package com.entrenamiento.app_entrenamiento.repository;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.entrenamiento.app_entrenamiento.model.ClipTecnica;

// Clips de técnica del plan asignado (T89). A lo sumo uno por serie: lo
// asegura uq_clip_tecnica_serie.
public interface ClipTecnicaRepository extends JpaRepository<ClipTecnica, Integer> {

    @Query("SELECT count(c) > 0 FROM ClipTecnica c WHERE c.serie.id = :serieId")
    boolean existsBySerieId(@Param("serieId") int serieId);

    // Los clips de las series del plan, del más nuevo al más viejo.
    @Query("""
            SELECT c FROM ClipTecnica c
            WHERE c.serie.ejercicioDia.dia.semana.plan.id = :planId
            ORDER BY c.creadoEn DESC, c.id DESC
            """)
    List<ClipTecnica> findByPlanId(@Param("planId") int planId);

    List<ClipTecnica> findByJugadorId(int jugadorId);

    // Los clips del jugador de todos sus planes (con o sin serie), del más nuevo al más viejo.
    List<ClipTecnica> findByJugadorIdOrderByCreadoEnDescIdDesc(int jugadorId);

    List<ClipTecnica> findByJugadorIdAndEjercicioIdOrderByCreadoEnDescIdDesc(int jugadorId, int ejercicioId);

    // Los de más de 30 días (decisión 123).
    List<ClipTecnica> findByCreadoEnBefore(Instant limite);

    // Nombres de archivo con fila, para detectar los archivos huérfanos.
    @Query("SELECT c.archivo FROM ClipTecnica c")
    List<String> findArchivos();

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM ClipTecnica c WHERE c.jugador.id = :jugadorId")
    int borrarDelJugador(@Param("jugadorId") int jugadorId);

    // Unificación de ejercicios (decisiones 81 y 158): los clips pasan al que queda.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE clip_tecnica SET ejercicio_id = :queda "
            + "WHERE ejercicio_id = :duplicado", nativeQuery = true)
    int unificarEjercicio(@Param("duplicado") int duplicado, @Param("queda") int queda);
}
