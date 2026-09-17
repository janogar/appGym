package com.entrenamiento.app_entrenamiento;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RegistroRMRepository
        extends JpaRepository<RegistroRM, Integer> {

    List<RegistroRM> findByEjercicioId(int ejercicioId);

        List<RegistroRM> findByJugadorId(int jugadorId);

    List<RegistroRM> findByJugadorIdOrderByFechaDescIdDesc(int jugadorId);

    List<RegistroRM> findByJugadorIdAndEjercicioId(
            int jugadorId,
            int ejercicioId);
}