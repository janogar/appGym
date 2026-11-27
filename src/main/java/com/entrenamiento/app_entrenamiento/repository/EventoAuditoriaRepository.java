package com.entrenamiento.app_entrenamiento.repository;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.entrenamiento.app_entrenamiento.model.EventoAuditoria;
import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;

public interface EventoAuditoriaRepository extends JpaRepository<EventoAuditoria, Integer> {

    // Del más nuevo al más viejo; a igual fecha, el último guardado primero.
    List<EventoAuditoria> findAllByOrderByFechaDescIdDesc();

    // Borrado programado (decisión 84): los eventos de la cuenta borrada quedan
    // sin actor ni afectado; conservan tipo, fecha y detalle.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE EventoAuditoria e SET e.actor = null WHERE e.actor.id = :usuarioId")
    int anonimizarActor(@Param("usuarioId") int usuarioId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE EventoAuditoria e SET e.afectado = null WHERE e.afectado.id = :usuarioId")
    int anonimizarAfectado(@Param("usuarioId") int usuarioId);

    // Las reasignaciones cuyo detalle nombra a un entrenador ("entrenador 2 (…)").
    List<EventoAuditoria> findByTipoAndDetalleContaining(TipoEventoAuditoria tipo, String texto);

    // Retención (decisión 84): borra los eventos anteriores al límite.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM EventoAuditoria e WHERE e.fecha < :limite")
    int borrarAnterioresA(@Param("limite") Instant limite);
}
