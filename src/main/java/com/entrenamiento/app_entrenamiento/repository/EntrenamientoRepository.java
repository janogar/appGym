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

public interface EntrenamientoRepository
        extends JpaRepository<Entrenamiento, Integer> {

        List<Entrenamiento> findByJugadorIdOrderByDiaAsc(int jugadorId);

    Optional<Entrenamiento> findByJugadorIdAndDia(int jugadorId, int dia);
}
