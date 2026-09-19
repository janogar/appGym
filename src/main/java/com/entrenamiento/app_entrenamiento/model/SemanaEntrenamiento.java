package com.entrenamiento.app_entrenamiento.model;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
public class SemanaEntrenamiento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    private int numeroSemana;

    private LocalDate fechaInicio;

    private LocalDate fechaFin;

    private boolean activa;

    @ManyToOne
    @JoinColumn(name = "jugador_id")
    private Usuario jugador;

    public SemanaEntrenamiento() {
    }

    public SemanaEntrenamiento(
            int numeroSemana,
            LocalDate fechaInicio,
            LocalDate fechaFin,
            Usuario jugador) {

        this.numeroSemana = numeroSemana;
        this.fechaInicio = fechaInicio;
        this.fechaFin = fechaFin;
        this.jugador = jugador;
        this.activa = true;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getNumeroSemana() {
        return numeroSemana;
    }

    public void setNumeroSemana(int numeroSemana) {
        this.numeroSemana = numeroSemana;
    }

    public LocalDate getFechaInicio() {
        return fechaInicio;
    }

    public void setFechaInicio(LocalDate fechaInicio) {
        this.fechaInicio = fechaInicio;
    }

    public LocalDate getFechaFin() {
        return fechaFin;
    }

    public void setFechaFin(LocalDate fechaFin) {
        this.fechaFin = fechaFin;
    }

    public boolean isActiva() {
        return activa;
    }

    public void setActiva(boolean activa) {
        this.activa = activa;
    }

    public Usuario getJugador() {
        return jugador;
    }

    public void setJugador(Usuario jugador) {
        this.jugador = jugador;
    }
}