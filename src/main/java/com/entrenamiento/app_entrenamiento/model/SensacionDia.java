package com.entrenamiento.app_entrenamiento.model;

import java.time.Instant;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;

// Sensación del jugador al terminar el día del plan asignado (cansancio de 1 a
// 5, esfuerzo de la sesión de 1 a 5 (V40), dolor de 1 a 5 y sus zonas; T149,
// decisión 160). Una por día (UNIQUE de V38); si el entrenador quita el día,
// la base la borra con él. leidoEn lo marca el entrenador (T151).
@Entity
public class SensacionDia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @OneToOne(optional = false)
    @JoinColumn(name = "dia_id")
    private PlanAsignadoDia dia;

    private int cansancio;

    private int esfuerzo;

    private int dolor;

    @ElementCollection
    @CollectionTable(name = "sensacion_dia_zona", joinColumns = @JoinColumn(name = "sensacion_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "zona")
    private Set<ZonaDolor> zonas = EnumSet.noneOf(ZonaDolor.class);

    private Instant creadoEn;

    private Instant editadoEn;

    private Instant leidoEn;

    public SensacionDia() {
    }

    public SensacionDia(
            PlanAsignadoDia dia, int cansancio, int esfuerzo, int dolor, Collection<ZonaDolor> zonas,
            Instant creadoEn) {
        this.dia = dia;
        this.cansancio = cansancio;
        this.esfuerzo = esfuerzo;
        this.dolor = dolor;
        this.zonas.addAll(zonas);
        this.creadoEn = creadoEn;
    }

    // Reemplaza los valores y las zonas y guarda el instante de la edición
    // (decisión 160).
    public void editar(
            int cansancio, int esfuerzo, int dolor, Collection<ZonaDolor> zonas, Instant editadoEn) {
        this.cansancio = cansancio;
        this.esfuerzo = esfuerzo;
        this.dolor = dolor;
        this.zonas.clear();
        this.zonas.addAll(zonas);
        this.editadoEn = editadoEn;
    }

    // Marca la sensación como leída; idempotente (si ya estaba leída, conserva la fecha).
    public void marcarLeido(Instant leidoEn) {
        if (this.leidoEn == null) {
            this.leidoEn = leidoEn;
        }
    }

    // Vuelve a dejarla sin leer.
    public void quitarLeido() {
        this.leidoEn = null;
    }

    public int getId() {
        return id;
    }

    public PlanAsignadoDia getDia() {
        return dia;
    }

    public int getCansancio() {
        return cansancio;
    }

    public int getEsfuerzo() {
        return esfuerzo;
    }

    public int getDolor() {
        return dolor;
    }

    // Las zonas en el orden del enum.
    public List<ZonaDolor> getZonas() {
        return zonas.stream().sorted().toList();
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public Instant getEditadoEn() {
        return editadoEn;
    }

    public Instant getLeidoEn() {
        return leidoEn;
    }
}
