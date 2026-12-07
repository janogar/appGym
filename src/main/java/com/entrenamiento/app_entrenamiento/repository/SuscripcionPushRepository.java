package com.entrenamiento.app_entrenamiento.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.entrenamiento.app_entrenamiento.model.SuscripcionPush;

// Suscripciones push de los celulares (T144, decisión 159).
public interface SuscripcionPushRepository extends JpaRepository<SuscripcionPush, Integer> {

    Optional<SuscripcionPush> findByEndpoint(String endpoint);

    List<SuscripcionPush> findByUsuarioId(int usuarioId);

    // Solo la del usuario: la de otro celular con el mismo endpoint no se toca.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM SuscripcionPush s WHERE s.usuarioId = :usuarioId AND s.endpoint = :endpoint")
    int borrarDelUsuarioPorEndpoint(@Param("usuarioId") int usuarioId, @Param("endpoint") String endpoint);
}
