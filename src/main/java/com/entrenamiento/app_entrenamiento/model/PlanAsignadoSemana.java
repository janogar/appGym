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

// Semana de un plan asignado, numerada desde 1.
@Entity
public class PlanAsignadoSemana {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @ManyToOne(optional = false)
    private PlanAsignado plan;

    private int numero;

    @OneToMany(mappedBy = "semana", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numero")
    private List<PlanAsignadoDia> dias = new ArrayList<>();

    public PlanAsignadoSemana() {
    }

    PlanAsignadoSemana(PlanAsignado plan, int numero) {
        this.plan = plan;
        this.numero = numero;
    }

    public int getId() {
        return id;
    }

    public PlanAsignado getPlan() {
        return plan;
    }

    public int getNumero() {
        return numero;
    }

    public List<PlanAsignadoDia> getDias() {
        return dias;
    }

    public PlanAsignadoDia agregarDia(int numero, String nombre, LocalDate fecha) {
        PlanAsignadoDia dia = new PlanAsignadoDia(this, numero, nombre, fecha);
        dias.add(dia);
        return dia;
    }
}
