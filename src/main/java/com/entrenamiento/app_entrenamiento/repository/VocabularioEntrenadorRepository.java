package com.entrenamiento.app_entrenamiento.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.entrenamiento.app_entrenamiento.model.VocabularioEntrenador;

public interface VocabularioEntrenadorRepository extends JpaRepository<VocabularioEntrenador, Integer> {

    @Query("""
            SELECT v FROM VocabularioEntrenador v
            JOIN FETCH v.ejercicio e
            WHERE v.entrenador.id = :entrenadorId
            ORDER BY v.texto ASC, v.confirmaciones DESC, LOWER(e.nombre) ASC, v.id ASC
            """)
    List<VocabularioEntrenador> listarDelEntrenador(@Param("entrenadorId") int entrenadorId);

    Optional<VocabularioEntrenador> findByIdAndEntrenadorId(int id, int entrenadorId);

    List<VocabularioEntrenador> findByEntrenadorIdAndTexto(int entrenadorId, String texto);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE vocabulario_entrenador q
            SET confirmaciones = q.confirmaciones + d.confirmaciones,
                actualizado_en = GREATEST(q.actualizado_en, d.actualizado_en)
            FROM vocabulario_entrenador d
            WHERE d.ejercicio_id = :duplicado
              AND q.ejercicio_id = :queda
              AND q.entrenador_id = d.entrenador_id
              AND q.texto = d.texto
            """, nativeQuery = true)
    int sumarAlUnificar(@Param("duplicado") int duplicado, @Param("queda") int queda);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            DELETE FROM vocabulario_entrenador d
            WHERE d.ejercicio_id = :duplicado
              AND EXISTS (
                  SELECT 1 FROM vocabulario_entrenador q
                  WHERE q.ejercicio_id = :queda
                    AND q.entrenador_id = d.entrenador_id
                    AND q.texto = d.texto
              )
            """, nativeQuery = true)
    int borrarDuplicadosAlUnificar(@Param("duplicado") int duplicado, @Param("queda") int queda);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE vocabulario_entrenador
            SET ejercicio_id = :queda
            WHERE ejercicio_id = :duplicado
            """, nativeQuery = true)
    int unificarEjercicio(@Param("duplicado") int duplicado, @Param("queda") int queda);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            DELETE FROM vocabulario_entrenador
            WHERE ejercicio_id = :queda AND texto = :textoExacto
            """, nativeQuery = true)
    int borrarExactosAlUnificar(@Param("queda") int queda, @Param("textoExacto") String textoExacto);
}
