package com.entrenamiento.app_entrenamiento.model;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

// Registro de peso corporal del jugador (T85, decisión 127).
@Entity
@Table(name = "registro_peso_corporal")
public class RegistroPesoCorporal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "jugador_id")
    private Usuario jugador;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(nullable = false)
    private double peso;

    @Column(nullable = false)
    private Instant creadoEn;

    public RegistroPesoCorporal() {
    }

    public RegistroPesoCorporal(Usuario jugador, double peso, LocalDate fecha, Instant creadoEn) {
        this.jugador = jugador;
        this.peso = peso;
        this.fecha = fecha;
        this.creadoEn = creadoEn;
    }

    public void editar(double peso, LocalDate fecha) {
        this.peso = peso;
        this.fecha = fecha;
    }

    public int getId() {
        return id;
    }

    public Usuario getJugador() {
        return jugador;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public double getPeso() {
        return peso;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }
}
