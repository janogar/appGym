package com.entrenamiento.app_entrenamiento.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.entrenamiento.app_entrenamiento.model.RefreshToken;

public interface RefreshTokenRepository
        extends JpaRepository<RefreshToken, Integer> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    List<RefreshToken> findByUsuarioId(int usuarioId);

    // Revoca el token solo si sigue activo. Devuelve 0 si otro pedido ya lo
    // revocó: así la rotación es atómica.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE RefreshToken t SET t.revocadoEn = :ahora WHERE t.id = :id AND t.revocadoEn IS NULL")
    int revocarSiActivo(@Param("id") int id, @Param("ahora") Instant ahora);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE RefreshToken t SET t.revocadoEn = :ahora WHERE t.usuario.id = :usuarioId AND t.revocadoEn IS NULL")
    int revocarTodosDelUsuario(@Param("usuarioId") int usuarioId, @Param("ahora") Instant ahora);

    // Borrado programado (decisión 84): todos los refresh tokens del usuario.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM RefreshToken t WHERE t.usuario.id = :usuarioId")
    int borrarDelUsuario(@Param("usuarioId") int usuarioId);
}
