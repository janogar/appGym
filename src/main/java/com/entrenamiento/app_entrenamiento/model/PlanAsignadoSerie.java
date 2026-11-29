package com.entrenamiento.app_entrenamiento.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

// Serie de un ejercicio del día de un plan asignado, con las mismas reglas
// que PlantillaSerie: PORCENTAJE_RM lleva porcentajeRm (en %) y ejercicioBase
// (decisión 27); KILOS_FIJOS lleva kilos; SIN_CARGA, ninguno. Repeticiones o
// segundos, uno solo; repeticionesParte2 solo con repeticiones. Los CHECK de
// V11 lo exigen.
@Entity
public class PlanAsignadoSerie {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @ManyToOne(optional = false)
    private PlanAsignadoEjercicio ejercicioDia;

    private int orden;

    @Enumerated(EnumType.STRING)
    private TipoCarga tipoCarga;

    private Integer repeticiones;

    @Column(name = "repeticiones_parte2")
    private Integer repeticionesParte2;

    private Integer segundos;

    @Column(name = "porcentaje_rm")
    private Double porcentajeRm;

    private Double kilos;

    @ManyToOne
    private Ejercicio ejercicioBase;

    public PlanAsignadoSerie() {
    }

    PlanAsignadoSerie(
            PlanAsignadoEjercicio ejercicioDia,
            int orden,
            TipoCarga tipoCarga,
            Integer repeticiones,
            Integer repeticionesParte2,
            Integer segundos,
            Double porcentajeRm,
            Double kilos,
            Ejercicio ejercicioBase) {

        this.ejercicioDia = ejercicioDia;
        this.orden = orden;
        this.tipoCarga = tipoCarga;
        this.repeticiones = repeticiones;
        this.repeticionesParte2 = repeticionesParte2;
        this.segundos = segundos;
        this.porcentajeRm = porcentajeRm;
        this.kilos = kilos;
        this.ejercicioBase = ejercicioBase;
    }

    public int getId() {
        return id;
    }

    public PlanAsignadoEjercicio getEjercicioDia() {
        return ejercicioDia;
    }

    public int getOrden() {
        return orden;
    }

    public TipoCarga getTipoCarga() {
        return tipoCarga;
    }

    public Integer getRepeticiones() {
        return repeticiones;
    }

    public Integer getRepeticionesParte2() {
        return repeticionesParte2;
    }

    public Integer getSegundos() {
        return segundos;
    }

    public Double getPorcentajeRm() {
        return porcentajeRm;
    }

    public Double getKilos() {
        return kilos;
    }

    public Ejercicio getEjercicioBase() {
        return ejercicioBase;
    }

    // Reemplaza la carga y el volumen; conserva el orden. El service valida
    // las reglas del tipo de carga.
    public void reemplazar(
            TipoCarga tipoCarga,
            Integer repeticiones,
            Integer repeticionesParte2,
            Integer segundos,
            Double porcentajeRm,
            Double kilos,
            Ejercicio ejercicioBase) {

        this.tipoCarga = tipoCarga;
        this.repeticiones = repeticiones;
        this.repeticionesParte2 = repeticionesParte2;
        this.segundos = segundos;
        this.porcentajeRm = porcentajeRm;
        this.kilos = kilos;
        this.ejercicioBase = ejercicioBase;
    }

    public void cambiarBase(Ejercicio ejercicioBase) {
        this.ejercicioBase = ejercicioBase;
    }

    void ordenar(int orden) {
        this.orden = orden;
    }
}
