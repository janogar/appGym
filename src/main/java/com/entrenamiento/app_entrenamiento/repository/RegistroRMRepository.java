package com.entrenamiento.app_entrenamiento.repository;

import com.entrenamiento.app_entrenamiento.model.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.controller.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.init.*;
import com.entrenamiento.app_entrenamiento.util.*;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RegistroRMRepository
        extends JpaRepository<RegistroRM, Integer> {

    List<RegistroRM> findByEjercicioId(int ejercicioId);

    List<RegistroRM> findByJugadorId(int jugadorId);

    List<RegistroRM> findByJugadorIdOrderByFechaDescIdDesc(int jugadorId);

    Optional<RegistroRM> findFirstByJugadorIdAndEjercicioIdOrderByFechaDescIdDesc(
            int jugadorId,
            int ejercicioId);

    List<RegistroRM> findByJugadorIdOrderByFechaAscIdAsc(int jugadorId);

    List<RegistroRM> findByJugadorIdAndEjercicioId(
            int jugadorId,
            int ejercicioId);
}