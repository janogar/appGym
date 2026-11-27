package com.entrenamiento.app_entrenamiento.model;

import com.entrenamiento.app_entrenamiento.repository.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.init.*;
import com.entrenamiento.app_entrenamiento.util.*;

import java.time.LocalDate;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

@Entity
public class RegistroRM {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @ManyToOne
    private Ejercicio ejercicio;

    @ManyToOne
    private Usuario jugador;

    private double peso;

    private LocalDate fecha;


    public RegistroRM() {
    }


    public RegistroRM(
            Ejercicio ejercicio,
            double peso,
            LocalDate fecha) {

        this.ejercicio = ejercicio;
        this.peso = peso;
        this.fecha = fecha;
    }


    public int getId() {
        return id;
    }


    public Ejercicio getEjercicio() {
        return ejercicio;
    }

    public Usuario getJugador() {
        return jugador;
    }

    public void setJugador(Usuario jugador) {
        this.jugador = jugador;
    }


    public double getPeso() {
        return peso;
    }


    public LocalDate getFecha() {
        return fecha;
    }


    // Edición del jugador (decisión 79): el ejercicio no cambia.
    public void editar(double peso, LocalDate fecha) {
        this.peso = peso;
        this.fecha = fecha;
    }
}