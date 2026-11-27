package com.entrenamiento.app_entrenamiento.repository;

import com.entrenamiento.app_entrenamiento.model.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.init.*;
import com.entrenamiento.app_entrenamiento.util.*;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RegistroRMRepository
        extends JpaRepository<RegistroRM, Integer> {

    List<RegistroRM> findByJugadorId(int jugadorId);

    Optional<RegistroRM> findByIdAndJugadorId(int id, int jugadorId);

    List<RegistroRM> findByJugadorIdOrderByFechaDescIdDesc(int jugadorId);

    Optional<RegistroRM> findFirstByJugadorIdAndEjercicioIdOrderByFechaDescIdDesc(
            int jugadorId,
            int ejercicioId);

    List<RegistroRM> findByJugadorIdOrderByFechaAscIdAsc(int jugadorId);

    List<RegistroRM> findByJugadorIdAndEjercicioId(
            int jugadorId,
            int ejercicioId);

    // Unificar (decisión 81): los dos historiales se juntan; el vigente sigue la decisión 28.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE registrorm SET ejercicio_id = :queda "
            + "WHERE ejercicio_id = :duplicado", nativeQuery = true)
    int unificarEjercicio(@Param("duplicado") int duplicado, @Param("queda") int queda);

    // Borrado programado (decisión 84): todos los RM del jugador.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM RegistroRM r WHERE r.jugador.id = :jugadorId")
    int borrarDelJugador(@Param("jugadorId") int jugadorId);
}
