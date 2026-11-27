package com.entrenamiento.app_entrenamiento.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;

// Plantilla de un entrenador: Plantilla > Semana > Día > EjercicioDelDía > Serie
// (sección 5). Es privada de su entrenador (decisión 26). Las partes se guardan
// en cascada desde acá.
@Entity
public class Plantilla {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @ManyToOne(optional = false)
    private Usuario entrenador;

    private String nombre;

    private Instant creadaEn;

    @OneToMany(mappedBy = "plantilla", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numero")
    private List<PlantillaSemana> semanas = new ArrayList<>();

    public Plantilla() {
    }

    public Plantilla(Usuario entrenador, String nombre, Instant creadaEn) {
        this.entrenador = entrenador;
        this.nombre = nombre;
        this.creadaEn = creadaEn;
    }

    public int getId() {
        return id;
    }

    public Usuario getEntrenador() {
        return entrenador;
    }

    public String getNombre() {
        return nombre;
    }

    public Instant getCreadaEn() {
        return creadaEn;
    }

    public List<PlantillaSemana> getSemanas() {
        return semanas;
    }

    public PlantillaSemana agregarSemana(int numero) {
        PlantillaSemana semana = new PlantillaSemana(this, numero);
        semanas.add(semana);
        return semana;
    }
}
