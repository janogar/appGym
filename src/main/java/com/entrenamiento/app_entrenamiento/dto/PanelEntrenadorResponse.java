package com.entrenamiento.app_entrenamiento.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.entrenamiento.app_entrenamiento.model.ZonaDolor;

// Panel del entrenador "Hoy / esta semana" (T83, decisión 125).
// hoy, inicioSemana y finSemana son los de la semana ISO en app.zona-horaria.
// En cada jugador activo: si tiene día hoy y si lo entrenó (al menos una serie
// hecha), días entrenados y planificados de la semana ISO hasta hoy,
// cumplimiento de la semana (decisión 76; null sin series planificadas) y si
// es bajo (< 70 %), RM nuevos de la semana, comentarios sin leer y días de la
// semana con dolor 4 o 5 sin leer (T151).
public record PanelEntrenadorResponse(
        LocalDate hoy,
        LocalDate inicioSemana,
        LocalDate finSemana,
        List<Jugador> jugadores) {

    public record Jugador(
            int id,
            String nombre,
            String apellido,
            Integer planActivoId,
            String planActivoNombre,
            boolean tieneDiaHoy,
            boolean entrenoHoy,
            int diasPlanificadosSemana,
            int diasEntrenadosSemana,
            int seriesPlanificadasSemana,
            int seriesHechasSemana,
            Double cumplimientoSemana,
            boolean cumplimientoBajo,
            List<RmNuevo> rmNuevos,
            List<ComentarioSinLeer> comentariosSinLeer,
            List<DolorAlto> dolorAlto) {
    }

    public record RmNuevo(
            int id,
            int ejercicioId,
            String ejercicioNombre,
            double peso,
            LocalDate fecha) {
    }

    public record ComentarioSinLeer(
            int id,
            int planId,
            int diaId,
            LocalDate fechaDia,
            String nombreDia,
            String texto,
            Instant creadoEn,
            Instant editadoEn) {
    }

    public record DolorAlto(
            int id,
            int planId,
            int diaId,
            LocalDate fechaDia,
            String nombreDia,
            int dolor,
            List<ZonaDolor> zonas) {
    }
}
