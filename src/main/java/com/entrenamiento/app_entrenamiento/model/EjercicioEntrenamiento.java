package com.entrenamiento.app_entrenamiento.model;

import com.entrenamiento.app_entrenamiento.repository.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.controller.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.init.*;
import com.entrenamiento.app_entrenamiento.util.*;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;


// Ejercicio dentro de un entrenamiento
@Entity
public class EjercicioEntrenamiento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;


    // Ejercicio de la lista general
    @ManyToOne
    private Ejercicio ejercicio;

    private String observacion;


    // Bloques del ejercicio
    @OneToMany(
        cascade = CascadeType.ALL,
        orphanRemoval = true
    )
    private List<BloqueCarga> bloques;


    // Constructor requerido por JPA
    public EjercicioEntrenamiento() {

        this.bloques =
                new ArrayList<>();
    }


    // Constructor para crear el ejercicio
    public EjercicioEntrenamiento(
            Ejercicio ejercicio) {

        this.ejercicio =
                ejercicio;

        this.bloques =
                new ArrayList<>();
    }


    public int getId() {
        return id;
    }


    public Ejercicio getEjercicio() {
        return ejercicio;
    }

    public String getObservacion() {
        return observacion;
    }

    public void setObservacion(String observacion) {
        this.observacion = observacion;
    }


    public List<BloqueCarga> getBloques() {
        return bloques;
    }


    // Agrega un bloque, máximo 5
    public void agregarBloque(
            BloqueCarga bloque) {

        if (bloques.size() >= 5) {
            return;
        }

        bloques.add(bloque);
    }


    // Elimina todos los bloques
    public void limpiarBloques() {

        bloques.clear();
    }
}