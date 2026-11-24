package com.entrenamiento.app_entrenamiento.service;

import com.entrenamiento.app_entrenamiento.model.*;
import com.entrenamiento.app_entrenamiento.repository.*;
import com.entrenamiento.app_entrenamiento.controller.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.init.*;
import com.entrenamiento.app_entrenamiento.util.*;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Service del historial
@Service
@Transactional(readOnly = true)
public class ResultadoSerieService {

    private final ResultadoSerieRepository repository;
    private final RegistroRMRepository registroRMRepository;

    // Constructor e inyección
    public ResultadoSerieService(
            ResultadoSerieRepository repository,
            RegistroRMRepository registroRMRepository) {

        this.repository = repository;
        this.registroRMRepository = registroRMRepository;
    }


    // Obtiene resultados del jugador
    public List<ResultadoSerie> obtenerTodas(Usuario jugador) {
        return repository.findByJugadorIdOrderByFechaDesc(
                jugador.getId());
    }


    // Obtiene resultados del jugador por ejercicio
    public List<ResultadoSerie> obtenerPorEjercicio(
            Usuario jugador,
            int ejercicioId) {

        return repository.findByJugadorIdAndEjercicioIdOrderByFechaDesc(
                jugador.getId(),
                ejercicioId);
    }


    // Obtiene resultados del jugador por día
    public List<ResultadoSerie> obtenerPorDiaYFecha(
            Usuario jugador,
            int dia,
            LocalDate fecha) {

        return repository.findByJugadorIdAndDiaAndFecha(
                jugador.getId(),
                dia,
                fecha);
    }

    // Calcula el volumen de una sesión
    public double calcularVolumen(
            List<ResultadoSerie> resultados) {

        double volumen = 0;

        for (ResultadoSerie resultado : resultados) {

            int repeticiones = resultado.getRepeticiones()
                    + resultado.getRepeticionesParte2();

            volumen += resultado.getPeso() * repeticiones;
        }

        return volumen;
    }

    // Obtiene el peso máximo de una sesión
    public double calcularPesoMaximo(
            List<ResultadoSerie> resultados) {

        double maximo = 0;

        for (ResultadoSerie resultado : resultados) {

            if (resultado.getPeso() > maximo) {
                maximo = resultado.getPeso();
            }
        }

        return maximo;
    }

    // Cuenta ejercicios distintos
    public int contarEjerciciosDistintos(
            List<ResultadoSerie> resultados) {

        Set<Integer> ejercicios = new HashSet<>();

        for (ResultadoSerie resultado : resultados) {
            ejercicios.add(resultado.getEjercicio().getId());
        }

        return ejercicios.size();
    }


    // Obtiene RM del jugador
    public List<RegistroRM> obtenerRM(
            Usuario jugador,
            int ejercicioId) {

        return registroRMRepository.findByJugadorIdAndEjercicioId(
                jugador.getId(),
                ejercicioId);
    }


// Peso máximo del jugador
public double obtenerPesoMaximo(
        Usuario jugador,
        int ejercicioId) {

    List<ResultadoSerie> resultados =
            obtenerPorEjercicio(jugador, ejercicioId);

    double maximo = 0;

    for (ResultadoSerie resultado : resultados) {
        if (resultado.getPeso() > maximo) {
            maximo = resultado.getPeso();
        }
    }

    return maximo;
}


// Cantidad de series del jugador
public int obtenerCantidadSeries(
        Usuario jugador,
        int ejercicioId) {

    return obtenerPorEjercicio(jugador, ejercicioId).size();
}


// Volumen total del jugador
public double obtenerVolumenTotal(
        Usuario jugador,
        int ejercicioId) {

    List<ResultadoSerie> resultados =
            obtenerPorEjercicio(jugador, ejercicioId);

    double volumen = 0;

    for (ResultadoSerie resultado : resultados) {

        int repeticiones = resultado.getRepeticiones()
                + resultado.getRepeticionesParte2();

        volumen += resultado.getPeso() * repeticiones;
    }

    return volumen;
}
    public java.util.List<RegistroRM> obtenerUltimosRMs(Usuario jugador) {
        java.util.LinkedHashMap<Integer, RegistroRM> ultimos = new java.util.LinkedHashMap<>();
        for (RegistroRM registro : registroRMRepository.findByJugadorIdOrderByFechaDescIdDesc(jugador.getId())) {
            if (!ultimos.containsKey(registro.getEjercicio().getId())) {
                ultimos.put(registro.getEjercicio().getId(), registro);
            }
        }
        return new java.util.ArrayList<>(ultimos.values());
    }

}