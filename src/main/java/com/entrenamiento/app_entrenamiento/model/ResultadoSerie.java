package com.entrenamiento.app_entrenamiento.model;

import com.entrenamiento.app_entrenamiento.repository.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.controller.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.init.*;
import com.entrenamiento.app_entrenamiento.util.*;

import java.time.LocalDate;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

// Resultado de una serie
@Entity
public class ResultadoSerie {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    // Ejercicio realizado
    @ManyToOne
    private Ejercicio ejercicio;

    @ManyToOne
    private EjercicioEntrenamiento ejercicioEntrenamiento;

    @ManyToOne
    private Usuario jugador;

    // Semana a la que pertenece este resultado
    @ManyToOne
    private SemanaEntrenamiento semana;

    private int dia;
    private LocalDate fecha;
    private int numeroBloque;
    private int numeroSerie;
    private double peso;
    private int repeticiones;
    private int repeticionesParte2;
    private int segundos;
    private Double alturaSaltoCm;
    private double rm;

    // Constructor JPA
    public ResultadoSerie() {
    }

    // Constructor
    public ResultadoSerie(
            Ejercicio ejercicio,
            int dia,
            LocalDate fecha,
            int numeroBloque,
            int numeroSerie,
            double peso,
            int repeticiones,
            int repeticionesParte2,
            double rm) {

        this.ejercicio = ejercicio;
        this.dia = dia;
        this.fecha = fecha;
        this.numeroBloque = numeroBloque;
        this.numeroSerie = numeroSerie;
        this.peso = peso;
        this.repeticiones = repeticiones;
        this.repeticionesParte2 = repeticionesParte2;
        this.segundos = 0;
        this.alturaSaltoCm = null;
        this.rm = rm;
    }

    // Constructor con EjercicioEntrenamiento
    public ResultadoSerie(
            Ejercicio ejercicio,
            EjercicioEntrenamiento ejercicioEntrenamiento,
            int dia,
            LocalDate fecha,
            int numeroBloque,
            int numeroSerie,
            double peso,
            int repeticiones,
            int repeticionesParte2,
            double rm) {

        this.ejercicio = ejercicio;
        this.ejercicioEntrenamiento = ejercicioEntrenamiento;
        this.dia = dia;
        this.fecha = fecha;
        this.numeroBloque = numeroBloque;
        this.numeroSerie = numeroSerie;
        this.peso = peso;
        this.repeticiones = repeticiones;
        this.repeticionesParte2 = repeticionesParte2;
        this.segundos = 0;
        this.alturaSaltoCm = null;
        this.rm = rm;
    }

    public int getId() {
        return id;
    }

    public Ejercicio getEjercicio() {
        return ejercicio;
    }

    public EjercicioEntrenamiento getEjercicioEntrenamiento() {
        return ejercicioEntrenamiento;
    }

    public void setEjercicioEntrenamiento(
            EjercicioEntrenamiento ejercicioEntrenamiento) {

        this.ejercicioEntrenamiento = ejercicioEntrenamiento;
    }

    public Usuario getJugador() {
        return jugador;
    }

    public void setJugador(Usuario jugador) {
        this.jugador = jugador;
    }

    // =========================================================
    // SEMANA
    // =========================================================

    public SemanaEntrenamiento getSemana() {
        return semana;
    }

    public void setSemana(
            SemanaEntrenamiento semana) {

        this.semana = semana;
    }

    // =========================================================
    // DATOS DE LA SERIE
    // =========================================================

    public int getDia() {
        return dia;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public int getNumeroBloque() {
        return numeroBloque;
    }

    public int getNumeroSerie() {
        return numeroSerie;
    }

    public double getPeso() {
        return peso;
    }

    public int getRepeticiones() {
        return repeticiones;
    }

    public int getRepeticionesParte2() {
        return repeticionesParte2;
    }

    public int getSegundos() {
        return segundos;
    }

    public void setSegundos(int segundos) {
        this.segundos = segundos;
    }

    public Double getAlturaSaltoCm() {
        return alturaSaltoCm;
    }

    public void setAlturaSaltoCm(
            Double alturaSaltoCm) {

        this.alturaSaltoCm = alturaSaltoCm;
    }

    public double getRm() {
        return rm;
    }
}