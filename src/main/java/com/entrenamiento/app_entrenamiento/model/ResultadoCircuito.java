package com.entrenamiento.app_entrenamiento.model;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderColumn;

// Resultado de un circuito del plan asignado (T129, decisión 154). Ligado al
// primer ejercicio del circuito (UNIQUE de V33); si el entrenador quita el
// ejercicio, el día o la semana, la base lo borra en cascada. fecha es la
// fechaActual del día; registradoEn, el instante de la carga (plazo de 7
// días de edición/borrado, decisión 75).
@Entity
public class ResultadoCircuito {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @OneToOne(optional = false)
    @JoinColumn(name = "ejercicio_dia_id")
    private PlanAsignadoEjercicio ejercicioDia;

    @ManyToOne(optional = false)
    private Usuario jugador;

    private LocalDate fecha;

    private Instant registradoEn;

    private int vueltasCompletadas;

    private int duracionSegundos;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "resultado_circuito_vuelta", joinColumns = @JoinColumn(name = "resultado_circuito_id"))
    @OrderColumn(name = "orden")
    @Column(name = "duracion_segundos", nullable = false)
    private List<Integer> tiemposVueltas = new ArrayList<>();

    public ResultadoCircuito() {
    }

    public ResultadoCircuito(
            PlanAsignadoEjercicio ejercicioDia, Usuario jugador, LocalDate fecha, Instant registradoEn) {
        this.ejercicioDia = ejercicioDia;
        this.jugador = jugador;
        this.fecha = fecha;
        this.registradoEn = registradoEn;
    }

    // Reemplaza los valores registrados del circuito; el ejercicio, el jugador y las fechas no cambian.
    public void cargar(int vueltasCompletadas, int duracionSegundos, List<Integer> tiemposVueltas) {
        this.vueltasCompletadas = vueltasCompletadas;
        this.duracionSegundos = duracionSegundos;
        this.tiemposVueltas.clear();
        if (tiemposVueltas != null) {
            this.tiemposVueltas.addAll(tiemposVueltas);
        }
    }

    public int getId() {
        return id;
    }

    public PlanAsignadoEjercicio getEjercicioDia() {
        return ejercicioDia;
    }

    public Usuario getJugador() {
        return jugador;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public Instant getRegistradoEn() {
        return registradoEn;
    }

    public int getVueltasCompletadas() {
        return vueltasCompletadas;
    }

    public int getDuracionSegundos() {
        return duracionSegundos;
    }

    public List<Integer> getTiemposVueltas() {
        return List.copyOf(tiemposVueltas);
    }
}
