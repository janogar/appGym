package com.entrenamiento.app_entrenamiento.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.entrenamiento.app_entrenamiento.model.AvisoApagado;
import com.entrenamiento.app_entrenamiento.model.TipoAviso;

// Tipos de aviso apagados por cada usuario (T144, decisión 159).
public interface AvisoApagadoRepository extends JpaRepository<AvisoApagado, AvisoApagado.Clave> {

    List<AvisoApagado> findByUsuarioId(int usuarioId);

    boolean existsByUsuarioIdAndTipo(int usuarioId, TipoAviso tipo);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM AvisoApagado a WHERE a.usuarioId = :usuarioId")
    int borrarDelUsuario(@Param("usuarioId") int usuarioId);
}
