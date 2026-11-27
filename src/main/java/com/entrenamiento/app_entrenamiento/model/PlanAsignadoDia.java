package com.entrenamiento.app_entrenamiento.model;

import java.time.LocalDate;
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

// Día de una semana del plan asignado. numero va de 1 a 7 (decisión 22);
// nombre es opcional. fechaOriginal y fechaActual (decisión 23) nacen
// iguales, calculadas desde la fecha de inicio del plan.
@Entity
public class PlanAsignadoDia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @ManyToOne(optional = false)
    private PlanAsignadoSemana semana;

    private int numero;

    private String nombre;

    private LocalDate fechaOriginal;

    private LocalDate fechaActual;

    @OneToMany(mappedBy = "dia", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orden")
    private List<PlanAsignadoEjercicio> ejercicios = new ArrayList<>();

    public PlanAsignadoDia() {
    }

    PlanAsignadoDia(PlanAsignadoSemana semana, int numero, String nombre, LocalDate fecha) {
        this.semana = semana;
        this.numero = numero;
        this.nombre = nombre;
        this.fechaOriginal = fecha;
        this.fechaActual = fecha;
    }

    public int getId() {
        return id;
    }

    public PlanAsignadoSemana getSemana() {
        return semana;
    }

    public int getNumero() {
        return numero;
    }

    public String getNombre() {
        return nombre;
    }

    public LocalDate getFechaOriginal() {
        return fechaOriginal;
    }

    public LocalDate getFechaActual() {
        return fechaActual;
    }

    public List<PlanAsignadoEjercicio> getEjercicios() {
        return ejercicios;
    }

    public PlanAsignadoEjercicio agregarEjercicio(Ejercicio ejercicio, int orden, String observacion) {
        PlanAsignadoEjercicio delDia = new PlanAsignadoEjercicio(this, ejercicio, orden, observacion);
        ejercicios.add(delDia);
        return delDia;
    }
}
