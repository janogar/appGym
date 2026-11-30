package com.entrenamiento.app_entrenamiento.model;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

// Resultado de una serie del plan asignado (T30, decisión 75). Una serie se
// registra una sola vez (UNIQUE de V13). Si el entrenador quita la serie, la
// base deja serie en NULL y el resultado queda como historial del jugador y
// del ejercicio. fecha es la fecha actual del día (cuándo entrenó);
// registradoEn, el instante de la carga, desde el que corren los 7 días de
// edición (32).
@Entity
public class ResultadoSeriePlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @ManyToOne
    private PlanAsignadoSerie serie;

    @ManyToOne(optional = false)
    private Usuario jugador;

    @ManyToOne(optional = false)
    private Ejercicio ejercicio;

    private LocalDate fecha;

    private Instant registradoEn;

    private double peso;

    private int repeticiones;

    @Column(name = "repeticiones_parte2")
    private Integer repeticionesParte2;

    private Integer duracionSegundos;

    private Double alturaSaltoCm;

    private Integer rpe;

    public ResultadoSeriePlan() {
    }

    public ResultadoSeriePlan(
            PlanAsignadoSerie serie, Usuario jugador, Ejercicio ejercicio, LocalDate fecha, Instant registradoEn) {
        this.serie = serie;
        this.jugador = jugador;
        this.ejercicio = ejercicio;
        this.fecha = fecha;
        this.registradoEn = registradoEn;
    }

    // Reemplaza los valores reales; la serie, el jugador y las fechas no cambian.
    public void cargar(
            double peso,
            int repeticiones,
            Integer repeticionesParte2,
            Integer duracionSegundos,
            Double alturaSaltoCm) {
        cargar(peso, repeticiones, repeticionesParte2, duracionSegundos, alturaSaltoCm, null);
    }

    // Reemplaza los valores reales incluyendo el RPE opcional (T86, decisión 128).
    public void cargar(
            double peso,
            int repeticiones,
            Integer repeticionesParte2,
            Integer duracionSegundos,
            Double alturaSaltoCm,
            Integer rpe) {

        this.peso = peso;
        this.repeticiones = repeticiones;
        this.repeticionesParte2 = repeticionesParte2;
        this.duracionSegundos = duracionSegundos;
        this.alturaSaltoCm = alturaSaltoCm;
        this.rpe = rpe;
    }

    public int getId() {
        return id;
    }

    public PlanAsignadoSerie getSerie() {
        return serie;
    }

    public Usuario getJugador() {
        return jugador;
    }

    public Ejercicio getEjercicio() {
        return ejercicio;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public Instant getRegistradoEn() {
        return registradoEn;
    }

    public double getPeso() {
        return peso;
    }

    public int getRepeticiones() {
        return repeticiones;
    }

    public Integer getRepeticionesParte2() {
        return repeticionesParte2;
    }

    public Integer getDuracionSegundos() {
        return duracionSegundos;
    }

    public Double getAlturaSaltoCm() {
        return alturaSaltoCm;
    }

    public Integer getRpe() {
        return rpe;
    }
}
