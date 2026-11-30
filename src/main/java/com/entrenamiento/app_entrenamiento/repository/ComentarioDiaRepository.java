package com.entrenamiento.app_entrenamiento.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.entrenamiento.app_entrenamiento.model.ComentarioDia;

// Comentarios de los días del plan asignado (T32). A lo sumo uno por día: lo
// asegura uq_comentario_dia_dia.
public interface ComentarioDiaRepository extends JpaRepository<ComentarioDia, Integer> {

    Optional<ComentarioDia> findByDiaId(int diaId);

    boolean existsByDiaId(int diaId);

    // Los comentarios de los días del plan, para la lectura del plan (73).
    @Query("SELECT c FROM ComentarioDia c WHERE c.dia.semana.plan.id = :planId")
    List<ComentarioDia> findByPlanId(@Param("planId") int planId);

    // Comentarios sin leer de un conjunto de jugadores (T83, decisión 125).
    @Query("""
            SELECT c FROM ComentarioDia c
            JOIN FETCH c.dia d
            JOIN FETCH d.semana s
            JOIN FETCH s.plan p
            WHERE p.jugador.id IN :jugadorIds
              AND c.leidoEn IS NULL
            ORDER BY COALESCE(c.editadoEn, c.creadoEn) DESC, c.id DESC
            """)
    List<ComentarioDia> findSinLeerDeJugadores(@Param("jugadorIds") List<Integer> jugadorIds);
}
