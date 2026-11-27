package com.entrenamiento.app_entrenamiento.repository;

import com.entrenamiento.app_entrenamiento.model.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.init.*;
import com.entrenamiento.app_entrenamiento.util.*;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioRepository
        extends JpaRepository<Usuario, Integer> {

    Optional<Usuario> findByEmail(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByRol(Rol rol);

    java.util.List<Usuario> findByRolAndEntrenadorIdOrderByNombreAsc(
        Rol rol,
        int entrenadorId);

    // Baja de entrenador (decisión 83): ¿le quedan jugadores activos?
    boolean existsByRolAndEntrenadorIdAndActivoTrue(Rol rol, int entrenadorId);

    Optional<Usuario> findByIdAndRolAndEntrenadorId(
        int id,
        Rol rol,
        int entrenadorId);
}
