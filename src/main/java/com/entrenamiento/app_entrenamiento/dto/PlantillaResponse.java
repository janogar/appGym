package com.entrenamiento.app_entrenamiento.dto;

import java.time.Instant;
import java.util.List;

import com.entrenamiento.app_entrenamiento.model.TipoCarga;

// Plantilla completa. En cada serie, los campos que no corresponden a su tipo
// de carga son null; ejercicioBaseId solo va en PORCENTAJE_RM. activa es false
// si su entrenador está dado de baja (decisión 83). combinadoConAnterior es
// true si el ejercicio va en el mismo bloque que el anterior del día
// (decisión 121); el primero del día siempre va en false. circuito es true en
// el primer ejercicio de un circuito (decisión 153), con vueltas (null si son
// libres).
public record PlantillaResponse(
        int id,
        String nombre,
        int entrenadorId,
        boolean activa,
        Instant creadaEn,
        List<Semana> semanas) {

    public record Semana(int id, int numero, List<Dia> dias) {
    }

    public record Dia(int id, int numero, String nombre, List<Ejercicio> ejercicios) {
    }

    public record Ejercicio(
            int id,
            int orden,
            int ejercicioId,
            String ejercicioNombre,
            String ejercicioVideo,
            String observacion,
            boolean combinadoConAnterior,
            boolean circuito,
            Integer vueltas,
            List<Serie> series) {
    }

    public record Serie(
            int id,
            int orden,
            TipoCarga tipoCarga,
            Integer repeticiones,
            Integer repeticionesParte2,
            Integer segundos,
            boolean alMaximo,
            Double porcentaje,
            Double kilos,
            Integer ejercicioBaseId,
            String ejercicioBaseNombre) {
    }
}
