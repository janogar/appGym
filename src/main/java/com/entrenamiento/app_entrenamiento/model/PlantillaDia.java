package com.entrenamiento.app_entrenamiento.model;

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

// Día de una semana de plantilla. numero va de 1 a 7 dentro de la semana
// (decisión 22); nombre es opcional.
@Entity
public class PlantillaDia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @ManyToOne(optional = false)
    private PlantillaSemana semana;

    private int numero;

    private String nombre;

    @OneToMany(mappedBy = "dia", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orden")
    private List<PlantillaEjercicio> ejercicios = new ArrayList<>();

    public PlantillaDia() {
    }

    PlantillaDia(PlantillaSemana semana, int numero, String nombre) {
        this.semana = semana;
        this.numero = numero;
        this.nombre = nombre;
    }

    public int getId() {
        return id;
    }

    public PlantillaSemana getSemana() {
        return semana;
    }

    public int getNumero() {
        return numero;
    }

    public String getNombre() {
        return nombre;
    }

    public List<PlantillaEjercicio> getEjercicios() {
        return ejercicios;
    }

    public PlantillaEjercicio agregarEjercicio(Ejercicio ejercicio, int orden, String observacion) {
        PlantillaEjercicio delDia = new PlantillaEjercicio(this, ejercicio, orden, observacion);
        ejercicios.add(delDia);
        return delDia;
    }
}
