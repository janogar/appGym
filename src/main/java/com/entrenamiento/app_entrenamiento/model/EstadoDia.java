package com.entrenamiento.app_entrenamiento.model;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;

// Estado del jugador antes del día del plan asignado ("cómo llega": sueño,
// fatiga y dolor de 1 a 5; T86, decisión 128). Uno por día (UNIQUE de V27);
// si el entrenador quita el día, la base lo borra con él.
@Entity
public class EstadoDia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @OneToOne(optional = false)
    @JoinColumn(name = "dia_id")
    private PlanAsignadoDia dia;

    private int sueno;

    private int fatiga;

    private int dolor;

    private Instant creadoEn;

    private Instant editadoEn;

    public EstadoDia() {
    }

    public EstadoDia(PlanAsignadoDia dia, int sueno, int fatiga, int dolor, Instant creadoEn) {
        this.dia = dia;
        this.sueno = sueno;
        this.fatiga = fatiga;
        this.dolor = dolor;
        this.creadoEn = creadoEn;
    }

    // Reemplaza los valores y guarda el instante de la edición (decisión 128).
    public void editar(int sueno, int fatiga, int dolor, Instant editadoEn) {
        this.sueno = sueno;
        this.fatiga = fatiga;
        this.dolor = dolor;
        this.editadoEn = editadoEn;
    }

    public int getId() {
        return id;
    }

    public PlanAsignadoDia getDia() {
        return dia;
    }

    public int getSueno() {
        return sueno;
    }

    public int getFatiga() {
        return fatiga;
    }

    public int getDolor() {
        return dolor;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public Instant getEditadoEn() {
        return editadoEn;
    }
}
