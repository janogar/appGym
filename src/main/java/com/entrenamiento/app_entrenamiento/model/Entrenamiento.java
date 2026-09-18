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
import jakarta.persistence.OrderColumn;
import jakarta.persistence.FetchType;

@Entity
public class Entrenamiento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    private int dia;

    private String nombre;

    @ManyToOne
    private Usuario jugador;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderColumn(name = "orden")
    private List<EjercicioEntrenamiento> ejercicios;

    public Entrenamiento() {

        this.ejercicios = new ArrayList<>();
    }

    public Entrenamiento(
            int dia,
            String nombre) {

        this.dia = dia;

        this.nombre = nombre;

        this.ejercicios = new ArrayList<>();
    }

    public int getId() {
        return id;
    }

    public int getDia() {
        return dia;
    }

    public String getNombre() {
        return nombre;
    }

    public Usuario getJugador() {
        return jugador;
    }

    public void setJugador(Usuario jugador) {
        this.jugador = jugador;
    }

    public List<EjercicioEntrenamiento> getEjercicios() {

        return ejercicios;
    }

    public void agregarEjercicio(
            EjercicioEntrenamiento ejercicio) {

        ejercicios.add(ejercicio);
    }

    public EjercicioEntrenamiento obtenerEjercicio(int ejercicioEntrenamientoId) {
        for (EjercicioEntrenamiento ejercicio : ejercicios) {
            if (ejercicio.getId() == ejercicioEntrenamientoId) {
                return ejercicio;
            }
        }
        return null;
    }

    public boolean eliminarEjercicio(int ejercicioEntrenamientoId) {
        EjercicioEntrenamiento ejercicio = obtenerEjercicio(
                ejercicioEntrenamientoId);
        return ejercicio != null && ejercicios.remove(ejercicio);
    }

    // Cambia el nombre
    public void setNombre(String nombre) {
        this.nombre = nombre;
    }
}
