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

// Ejercicio del día de una plantilla, en el orden indicado (1, 2, …).
@Entity
public class PlantillaEjercicio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @ManyToOne(optional = false)
    private PlantillaDia dia;

    @ManyToOne(optional = false)
    private Ejercicio ejercicio;

    private int orden;

    private String observacion;

    // true si va en el mismo bloque que el ejercicio anterior del día
    // (decisión 121, V23). Las reglas las aplica el service.
    private boolean combinadoConAnterior;

    // true si es el primer ejercicio de un circuito (decisión 153, V32);
    // vueltas es null si son libres.
    private boolean circuito;

    private Integer vueltas;

    @OneToMany(mappedBy = "ejercicioDia", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orden")
    private List<PlantillaSerie> series = new ArrayList<>();

    public PlantillaEjercicio() {
    }

    PlantillaEjercicio(PlantillaDia dia, Ejercicio ejercicio, int orden, String observacion) {
        this.dia = dia;
        this.ejercicio = ejercicio;
        this.orden = orden;
        this.observacion = observacion;
    }

    public int getId() {
        return id;
    }

    public PlantillaDia getDia() {
        return dia;
    }

    public Ejercicio getEjercicio() {
        return ejercicio;
    }

    public int getOrden() {
        return orden;
    }

    public String getObservacion() {
        return observacion;
    }

    public boolean isCombinadoConAnterior() {
        return combinadoConAnterior;
    }

    public void combinarConAnterior(boolean combinado) {
        this.combinadoConAnterior = combinado;
    }

    public boolean isCircuito() {
        return circuito;
    }

    public Integer getVueltas() {
        return vueltas;
    }

    public void configurarCircuito(boolean circuito, Integer vueltas) {
        this.circuito = circuito;
        this.vueltas = circuito ? vueltas : null;
    }

    public List<PlantillaSerie> getSeries() {
        return series;
    }

    public PlantillaSerie agregarSerie(
            int orden,
            TipoCarga tipoCarga,
            Integer repeticiones,
            Integer repeticionesParte2,
            Integer segundos,
            Double porcentajeRm,
            Double kilos,
            Ejercicio ejercicioBase) {

        return agregarSerie(orden, tipoCarga, repeticiones, repeticionesParte2, segundos, false,
                porcentajeRm, kilos, ejercicioBase);
    }

    public PlantillaSerie agregarSerie(
            int orden,
            TipoCarga tipoCarga,
            Integer repeticiones,
            Integer repeticionesParte2,
            Integer segundos,
            boolean alMaximo,
            Double porcentajeRm,
            Double kilos,
            Ejercicio ejercicioBase) {

        PlantillaSerie serie = new PlantillaSerie(this, orden, tipoCarga, repeticiones, repeticionesParte2,
                segundos, alMaximo, porcentajeRm, kilos, ejercicioBase);
        series.add(serie);
        return serie;
    }

    // Otro ejercicio del catálogo en el mismo lugar; el service decide qué
    // pasa con las series.
    public void cambiarEjercicio(Ejercicio ejercicio) {
        this.ejercicio = ejercicio;
    }

    public void cambiarObservacion(String observacion) {
        this.observacion = observacion;
    }

    // Las series que quedan se renumeran 1, 2, … sin huecos.
    public void quitarSerie(PlantillaSerie serie) {
        series.remove(serie);
        renumerarSeries();
    }

    // posicion va de 1 a la cantidad de series; el service la valida.
    public void moverSerie(PlantillaSerie serie, int posicion) {
        series.remove(serie);
        series.add(posicion - 1, serie);
        renumerarSeries();
    }

    void ordenar(int orden) {
        this.orden = orden;
    }

    private void renumerarSeries() {
        for (int i = 0; i < series.size(); i++) {
            series.get(i).ordenar(i + 1);
        }
    }
}
