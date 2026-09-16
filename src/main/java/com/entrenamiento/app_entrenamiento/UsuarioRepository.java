package com.entrenamiento.app_entrenamiento;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioRepository
        extends JpaRepository<Usuario, Integer> {

    Optional<Usuario> findByEmail(String email);

    boolean existsByEmailIgnoreCase(String email);

    java.util.List<Usuario> findByRolAndEntrenadorIdOrderByNombreAsc(
        Rol rol,
        int entrenadorId);

    Optional<Usuario> findByIdAndRolAndEntrenadorId(
        int id,
        Rol rol,
        int entrenadorId);
}
