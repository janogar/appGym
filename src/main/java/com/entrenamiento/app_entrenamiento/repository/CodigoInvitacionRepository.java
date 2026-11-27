package com.entrenamiento.app_entrenamiento.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.entrenamiento.app_entrenamiento.model.CodigoInvitacion;
import com.entrenamiento.app_entrenamiento.model.Usuario;

public interface CodigoInvitacionRepository
        extends JpaRepository<CodigoInvitacion, Integer> {

    Optional<CodigoInvitacion> findByCodigo(String codigo);

    boolean existsByCodigo(String codigo);

    List<CodigoInvitacion> findByEntrenadorIdOrderByCreadoEnDescIdDesc(int entrenadorId);

    Optional<CodigoInvitacion> findByIdAndEntrenadorId(int id, int entrenadorId);

    // Baja de entrenador (decisión 83): revoca sus códigos pendientes (no usados
    // ni revocados). Devuelve cuántos revocó.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE CodigoInvitacion c SET c.revocadoEn = :ahora
            WHERE c.entrenador.id = :entrenadorId AND c.usadoEn IS NULL AND c.revocadoEn IS NULL""")
    int revocarPendientes(@Param("entrenadorId") int entrenadorId, @Param("ahora") Instant ahora);

    // Marca el código como usado solo si sigue vigente. Devuelve 0 si otro
    // registro lo usó primero, o si venció o se revocó entre la lectura y este
    // update: así un código no registra a dos personas.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE CodigoInvitacion c SET c.usadoPor = :usuario, c.usadoEn = :ahora
            WHERE c.id = :id AND c.usadoEn IS NULL AND c.revocadoEn IS NULL AND c.venceEn > :ahora""")
    int marcarUsadoSiVigente(
            @Param("id") int id,
            @Param("usuario") Usuario usuario,
            @Param("ahora") Instant ahora);

    // Borrado programado (decisión 84): el código que usó el jugador.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM CodigoInvitacion c WHERE c.usadoPor.id = :jugadorId")
    int borrarUsadoPor(@Param("jugadorId") int jugadorId);

    // Borrado programado (decisión 84): todos los códigos del entrenador, usados o no.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM CodigoInvitacion c WHERE c.entrenador.id = :entrenadorId")
    int borrarDelEntrenador(@Param("entrenadorId") int entrenadorId);
}
