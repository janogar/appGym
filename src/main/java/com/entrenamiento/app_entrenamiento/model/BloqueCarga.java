package com.entrenamiento.app_entrenamiento.model;

import com.entrenamiento.app_entrenamiento.repository.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.controller.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.init.*;
import com.entrenamiento.app_entrenamiento.util.*;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

// Bloque de carga de un ejercicio
@Entity
public class BloqueCarga {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    // Número del bloque
    private int numeroBloque;

    // Porcentaje del RM
    private double porcentajeRM;

    // Indica si usa reps combinadas
    private boolean repeticionesCombinadas;

    private boolean usaSegundos;

    // Repeticiones de cada serie
    @ElementCollection
    @CollectionTable(name = "bloque_repeticiones")
    @Column(name = "repeticion")
    private List<Integer> repeticiones;

    // Segunda parte de las reps combinadas
    @ElementCollection
    @CollectionTable(name = "bloque_repeticiones_parte2")
    @Column(name = "repeticion")
    private List<Integer> repeticionesParte2;

    @ElementCollection
    @CollectionTable(name = "bloque_segundos")
    @Column(name = "segundos")
    private List<Integer> segundos;

    // Constructor requerido por JPA
    public BloqueCarga() {

        this.repeticiones = new ArrayList<>();

        this.repeticionesParte2 = new ArrayList<>();

        this.segundos = new ArrayList<>();
    }

    // Constructor para crear un bloque
    public BloqueCarga(
            int numeroBloque,
            double porcentajeRM) {

        this.numeroBloque = numeroBloque;

        this.porcentajeRM = porcentajeRM;

        this.repeticiones = new ArrayList<>();

        this.repeticionesParte2 = new ArrayList<>();

        this.segundos = new ArrayList<>();

        this.repeticionesCombinadas = false;

        this.usaSegundos = false;
    }

    public int getId() {
        return id;
    }

    public int getNumeroBloque() {
        return numeroBloque;
    }

    public double getPorcentajeRM() {
        return porcentajeRM;
    }

    public void setPorcentajeRM(
            double porcentajeRM) {

        this.porcentajeRM = porcentajeRM;
    }

    public List<Integer> getRepeticiones() {
        return repeticiones;
    }

    public List<Integer> getRepeticionesParte2() {
        return repeticionesParte2;
    }

    public boolean isUsaSegundos() {
        return usaSegundos;
    }

    public void setUsaSegundos(boolean usaSegundos) {
        this.usaSegundos = usaSegundos;
    }

    public List<Integer> getSegundos() {
        return segundos;
    }

    public void agregarSegundos(int valor) {
        if (segundos.size() >= 5) {
            return;
        }
        segundos.add(valor);
    }

    public boolean isRepeticionesCombinadas() {
        return repeticionesCombinadas;
    }

    public void setRepeticionesCombinadas(
            boolean repeticionesCombinadas) {

        this.repeticionesCombinadas = repeticionesCombinadas;
    }

    // Agrega una repetición normal
    public void agregarRepeticiones(
            int reps) {

        if (repeticiones.size() >= 5) {
            return;
        }

        repeticiones.add(reps);
    }

    // Agrega una repetición combinada
    public void agregarRepeticionCombinada(
            int parte1,
            int parte2) {

        if (repeticiones.size() >= 5) {
            return;
        }

        repeticiones.add(parte1);

        repeticionesParte2.add(parte2);
    }

    // Limpia las series
    public void limpiarRepeticiones() {

        repeticiones.clear();

        repeticionesParte2.clear();

        segundos.clear();
    }

    // Calcula peso según RM
    public double calcularPeso(double rm) {

        double peso = CalculadoraEntrenamiento.calcularPeso(
                rm,
                porcentajeRM);

        return CalculadoraEntrenamiento.redondearPeso(
                peso);
    }
}