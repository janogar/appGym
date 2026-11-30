package com.entrenamiento.app_entrenamiento.repository;

import com.entrenamiento.app_entrenamiento.model.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.init.*;
import com.entrenamiento.app_entrenamiento.util.*;

import java.time.Instant;
import java.util.List;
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

    // Panel del entrenador (T83, decisión 125): sus jugadores activos ordenados.
    List<Usuario> findByRolAndEntrenadorIdAndActivoTrueOrderByNombreAscApellidoAscIdAsc(
            Rol rol,
            int entrenadorId);

    // Baja de entrenador (decisión 83): ¿le quedan jugadores activos?
    boolean existsByRolAndEntrenadorIdAndActivoTrue(Rol rol, int entrenadorId);

    // Borrado programado (decisión 84): ¿le queda algún jugador, activo o no?
    boolean existsByRolAndEntrenadorId(Rol rol, int entrenadorId);

    // Borrado programado (decisión 84): cuentas de ese rol desactivadas antes
    // del límite. Sin fechaDesactivacion no entran.
    List<Usuario> findByRolAndActivoFalseAndFechaDesactivacionBeforeOrderByIdAsc(Rol rol, Instant limite);

    Optional<Usuario> findByIdAndRolAndEntrenadorId(
        int id,
        Rol rol,
        int entrenadorId);
}
