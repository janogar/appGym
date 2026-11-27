package com.entrenamiento.app_entrenamiento.service;

import com.entrenamiento.app_entrenamiento.model.SemanaEntrenamiento;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.SemanaEntrenamientoRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class SemanaEntrenamientoService {

    private final SemanaEntrenamientoRepository semanaRepository;
    private final Clock clock;

    @Autowired
    public SemanaEntrenamientoService(
            SemanaEntrenamientoRepository semanaRepository,
            Clock clock) {

        this.semanaRepository = semanaRepository;
        this.clock = clock;
    }

    // =========================================================
    // OBTENER SEMANAS
    // =========================================================

    // Obtiene todas las semanas de un jugador
    public List<SemanaEntrenamiento> obtenerSemanas(
            Usuario jugador) {

        return semanaRepository
                .findByJugadorIdOrderByNumeroSemanaAsc(
                        jugador.getId());
    }

    // Obtiene la semana activa del jugador
    public Optional<SemanaEntrenamiento> obtenerSemanaActiva(
            Usuario jugador) {

        return semanaRepository
                .findByJugadorIdAndActivaTrue(
                        jugador.getId());
    }

    // =========================================================
    // CREAR SEMANA
    // =========================================================

    // Crea la primera semana del jugador
    public SemanaEntrenamiento crearPrimeraSemana(
            Usuario jugador) {

        Optional<SemanaEntrenamiento> existente =
                obtenerSemanaActiva(jugador);

        if (existente.isPresent()) {
            return existente.get();
        }

        SemanaEntrenamiento semana =
                new SemanaEntrenamiento(
                        1,
                        LocalDate.now(clock),
                        LocalDate.now(clock).plusDays(6),
                        jugador);

        semana.setActiva(true);

        return semanaRepository.save(semana);
    }

    // =========================================================
    // NUEVA SEMANA
    // =========================================================

    // Cierra la semana actual y crea la siguiente
    public SemanaEntrenamiento iniciarNuevaSemana(
            Usuario jugador) {

        Optional<SemanaEntrenamiento> semanaActualOpt =
                obtenerSemanaActiva(jugador);

        int numeroNuevaSemana = 1;

        if (semanaActualOpt.isPresent()) {

            SemanaEntrenamiento semanaActual =
                    semanaActualOpt.get();

            semanaActual.setActiva(false);

            semanaRepository.save(semanaActual);

            numeroNuevaSemana =
                    semanaActual.getNumeroSemana() + 1;
        } else {

            List<SemanaEntrenamiento> semanas =
                    obtenerSemanas(jugador);

            if (!semanas.isEmpty()) {

                SemanaEntrenamiento ultima =
                        semanas.get(semanas.size() - 1);

                numeroNuevaSemana =
                        ultima.getNumeroSemana() + 1;
            }
        }

        LocalDate inicio =
                LocalDate.now(clock);

        LocalDate fin =
                inicio.plusDays(6);

        SemanaEntrenamiento nuevaSemana =
                new SemanaEntrenamiento(
                        numeroNuevaSemana,
                        inicio,
                        fin,
                        jugador);

        nuevaSemana.setActiva(true);

        return semanaRepository.save(
                nuevaSemana);
    }

    // =========================================================
    // CERRAR SEMANA
    // =========================================================

    // Cierra la semana activa sin crear otra
    public void cerrarSemana(
            Usuario jugador) {

        Optional<SemanaEntrenamiento> semanaOpt =
                obtenerSemanaActiva(jugador);

        if (semanaOpt.isEmpty()) {
            return;
        }

        SemanaEntrenamiento semana =
                semanaOpt.get();

        semana.setActiva(false);

        semanaRepository.save(semana);
    }
}