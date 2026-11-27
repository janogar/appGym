package com.entrenamiento.app_entrenamiento.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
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

    // Día nuevo (edición), en su lugar según el número y con la fecha que le
    // da la fórmula (decisión 22): fechaOriginal y fechaActual iguales.
    public PlanAsignadoDia insertarDia(int numero, String nombre) {
        PlanAsignadoDia dia = agregarDia(numero, nombre,
                PlanAsignado.fechaDelDia(plan.getFechaInicio(), this.numero, numero));
        dias.sort(Comparator.comparingInt(PlanAsignadoDia::getNumero));
        return dia;
    }

    // Los demás días conservan su número (decisión 22).
    public void quitarDia(PlanAsignadoDia dia) {
        dias.remove(dia);
    }

    // Con el número nuevo, sus días se corren a la fecha que les toca.
    void numerar(int numero) {
        this.numero = numero;
        for (PlanAsignadoDia dia : dias) {
            dia.recalcularFecha();
        }
    }
}
