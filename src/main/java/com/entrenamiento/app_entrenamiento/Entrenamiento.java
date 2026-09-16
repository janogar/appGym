package com.entrenamiento.app_entrenamiento;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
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

    // Elimina un ejercicio del entrenamiento
    public void eliminarEjercicio(int indice) {

        if (indice < 0 || indice >= ejercicios.size()) {
            return;
        }

        ejercicios.remove(indice);
    }

    // Cambia el nombre
    public void setNombre(String nombre) {
        this.nombre = nombre;
    }
}