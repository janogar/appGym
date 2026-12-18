package com.entrenamiento.app_entrenamiento.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.entrenamiento.app_entrenamiento.model.Aviso;
import com.entrenamiento.app_entrenamiento.model.TipoAviso;

// Avisos de entrenadores y jugadores (T143, decisión 159).
public interface AvisoRepository extends JpaRepository<Aviso, Integer> {

    // Del más nuevo al más viejo.
    @Query("""
            SELECT a FROM Aviso a
            JOIN FETCH a.jugador
            LEFT JOIN FETCH a.ejercicio
            WHERE a.destinatarioId = :destinatarioId
            ORDER BY a.creadoEn DESC, a.id DESC
            """)
    List<Aviso> findByDestinatarioIdOrderByCreadoEnDescIdDesc(@Param("destinatarioId") int destinatarioId);

    // Los que el destinatario todavía no leyó.
    List<Aviso> findByDestinatarioIdAndLeidoEnIsNull(int destinatarioId);

    // ENTRENAMIENTO_EMPEZADO, DIA_TERMINADO y DOLOR_ALTO van una sola vez por día:
    // el WHERE del ON CONFLICT tiene que coincidir con el índice parcial
    // uq_aviso_tipo_dia (V39). Devuelve las filas insertadas (0 si el día ya tenía ese aviso).
    @Modifying(flushAutomatically = true)
    @Query(value = """
            INSERT INTO aviso (destinatario_id, jugador_id, tipo, plan_id, dia_id, creado_en)
            VALUES (:destinatarioId, :jugadorId, :tipo, :planId, :diaId, :creadoEn)
            ON CONFLICT (tipo, dia_id) WHERE tipo IN ('ENTRENAMIENTO_EMPEZADO', 'DIA_TERMINADO', 'DOLOR_ALTO')
            DO NOTHING
            """, nativeQuery = true)
    int insertarUnaVezPorDia(
            @Param("destinatarioId") int destinatarioId,
            @Param("jugadorId") int jugadorId,
            @Param("tipo") String tipo,
            @Param("planId") int planId,
            @Param("diaId") int diaId,
            @Param("creadoEn") Instant creadoEn);

    // Id del aviso de una sola vez por día, para publicarlo después de insertarlo (T144).
    @Query("SELECT a.id FROM Aviso a WHERE a.tipo = :tipo AND a.diaId = :diaId")
    Optional<Integer> idPorTipoYDia(@Param("tipo") TipoAviso tipo, @Param("diaId") int diaId);

    // Retención (decisión 84): borra los avisos anteriores al límite.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Aviso a WHERE a.creadoEn < :limite")
    int borrarAnterioresA(@Param("limite") Instant limite);

    // Borrado de la cuenta (decisión 84): los avisos que recibió y los que hablan de él.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Aviso a WHERE a.destinatarioId = :id OR a.jugador.id = :id")
    int borrarDelUsuario(@Param("id") int id);
}
