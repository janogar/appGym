package com.entrenamiento.app_entrenamiento.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.entrenamiento.app_entrenamiento.model.EventoAuditoria;

public interface EventoAuditoriaRepository extends JpaRepository<EventoAuditoria, Integer> {

    // Del más nuevo al más viejo; a igual fecha, el último guardado primero.
    List<EventoAuditoria> findAllByOrderByFechaDescIdDesc();
}
