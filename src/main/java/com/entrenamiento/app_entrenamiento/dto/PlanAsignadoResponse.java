package com.entrenamiento.app_entrenamiento.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.entrenamiento.app_entrenamiento.model.TipoCarga;
import com.entrenamiento.app_entrenamiento.model.ZonaDolor;

// Plan asignado completo. plantillaId es la plantilla de origen (null si se
// borró). Cada día lleva fechaOriginal y fechaActual (decisión 23). En cada
// serie, los campos que no corresponden a su tipo de carga son null;
// ejercicioBaseId solo va en PORCENTAJE_RM. kilos son los de la serie:
// PORCENTAJE_RM, el % del RM del ejercicio base según la fecha del día
// (decisión 29), redondeado (decisión 30), o null sin RM; KILOS_FIJOS, los
// kilos; SIN_CARGA, null. hecha es true si la serie tiene un resultado
// registrado (decisión 33), que va en resultado (null si no lo tiene, con rpe
// opcional de 1 a 10 desde T86). Cada día lleva el comentario del jugador
// (T32, decisión 36) y su estado previo (T86, decisión 128), ambos null si no
// tienen, y movidoPorEntrenador: true si lo movió el entrenador y el jugador ya
// no lo puede mover (decisión 74). combinadoConAnterior es true si el ejercicio
// va en el mismo bloque que el anterior del día (decisión 121). circuito es
// true en el primer ejercicio de un circuito (decisión 153), con vueltas
// (null si son libres) y su resultadoCircuito (null si no está registrado,
// decisión 154). terminadoEn es cuándo el jugador tocó "Día terminado"
// (decisión 159), null si no. Cada día lleva también su sensación al terminar
// (T149, decisión 160), null si no la tiene.
public record PlanAsignadoResponse(
        int id,
        int jugadorId,
        Integer plantillaId,
        String nombre,
        LocalDate fechaInicio,
        boolean activo,
        Instant asignadoEn,
        List<Semana> semanas) {

    public record Semana(int id, int numero, List<Dia> dias) {
    }

    public record Dia(
            int id,
            int numero,
            String nombre,
            LocalDate fechaOriginal,
            LocalDate fechaActual,
            boolean movidoPorEntrenador,
            Instant terminadoEn,
            List<Ejercicio> ejercicios,
            Comentario comentario,
            EstadoDia estado,
            SensacionDia sensacion) {
    }

    public record Comentario(int id, String texto, Instant creadoEn, Instant editadoEn) {
    }

    public record EstadoDia(int id, int sueno, int fatiga, int dolor, Instant creadoEn, Instant editadoEn) {
    }

    public record SensacionDia(
            int id,
            int cansancio,
            int esfuerzo,
            int dolor,
            List<ZonaDolor> zonas,
            Instant creadoEn,
            Instant editadoEn,
            Instant leidoEn) {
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
            ResultadoCircuito resultadoCircuito,
            List<Serie> series) {
    }

    public record ResultadoCircuito(
            int id,
            LocalDate fecha,
            Instant registradoEn,
            int vueltasCompletadas,
            int duracionSegundos,
            List<Integer> tiemposVueltas) {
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
            Integer ejercicioBaseId,
            String ejercicioBaseNombre,
            Double kilos,
            boolean kilosEstimados,
            boolean hecha,
            Resultado resultado) {
    }

    public record Resultado(
            int id,
            LocalDate fecha,
            Instant registradoEn,
            double peso,
            int repeticiones,
            Integer repeticionesParte2,
            Integer duracionSegundos,
            Double alturaSaltoCm,
            Integer rpe) {
    }
}
