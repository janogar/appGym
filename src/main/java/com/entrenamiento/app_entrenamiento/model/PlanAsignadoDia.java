package com.entrenamiento.app_entrenamiento.model;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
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

    // true cuando el entrenador cambió fechaActual: el jugador ya no la mueve
    // (decisión 24, V12).
    private boolean movidoPorEntrenador;

    // Cuándo el jugador tocó "Día terminado" (T143, decisión 159, V36); null si no.
    private Instant terminadoEn;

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

    public boolean isMovidoPorEntrenador() {
        return movidoPorEntrenador;
    }

    public Instant getTerminadoEn() {
        return terminadoEn;
    }

    // Idempotente: si ya estaba terminado, conserva el primer instante.
    public void marcarTerminado(Instant instante) {
        if (this.terminadoEn == null) {
            this.terminadoEn = instante;
        }
    }

    public void quitarTerminado() {
        this.terminadoEn = null;
    }

    // Cambia solo fechaActual (decisión 23); fechaOriginal y el número quedan
    // igual. Las reglas de quién y a qué fecha las aplica el service.
    public void mover(LocalDate fecha, boolean porEntrenador) {
        this.fechaActual = fecha;
        if (porEntrenador) {
            this.movidoPorEntrenador = true;
        }
    }

    public List<PlanAsignadoEjercicio> getEjercicios() {
        return ejercicios;
    }

    public PlanAsignadoEjercicio agregarEjercicio(Ejercicio ejercicio, int orden, String observacion) {
        PlanAsignadoEjercicio delDia = new PlanAsignadoEjercicio(this, ejercicio, orden, observacion);
        ejercicios.add(delDia);
        return delDia;
    }

    // posicion va de 1 a ejercicios.size() + 1; los demás se renumeran.
    public PlanAsignadoEjercicio insertarEjercicio(Ejercicio ejercicio, int posicion, String observacion) {
        PlanAsignadoEjercicio delDia = new PlanAsignadoEjercicio(this, ejercicio, posicion, observacion);
        ejercicios.add(posicion - 1, delDia);
        renumerarEjercicios();
        return delDia;
    }

    // Reemplaza el orden sin vaciar la lista (conserva las entidades JPA).
    public void reordenarEjercicios(List<PlanAsignadoEjercicio> ordenados) {
        for (int i = 0; i < ordenados.size(); i++) {
            ejercicios.set(i, ordenados.get(i));
        }
        renumerarEjercicios();
    }

    public void renombrar(String nombre) {
        this.nombre = nombre;
    }

    // Los ejercicios que quedan se renumeran 1, 2, … sin huecos.
    public void quitarEjercicio(PlanAsignadoEjercicio delDia) {
        ejercicios.remove(delDia);
        renumerarEjercicios();
    }

    // posicion va de 1 a la cantidad de ejercicios; el service la valida.
    public void moverEjercicio(PlanAsignadoEjercicio delDia, int posicion) {
        ejercicios.remove(delDia);
        ejercicios.add(posicion - 1, delDia);
        renumerarEjercicios();
    }

    // Al renumerar su semana: fechaOriginal vuelve a la fórmula (decisión 22)
    // y fechaActual se corre los mismos días.
    void recalcularFecha() {
        LocalDate nueva = PlanAsignado.fechaDelDia(semana.getPlan().getFechaInicio(), semana.getNumero(), numero);
        long corrimiento = ChronoUnit.DAYS.between(fechaOriginal, nueva);
        this.fechaOriginal = nueva;
        this.fechaActual = fechaActual.plusDays(corrimiento);
    }

    private void renumerarEjercicios() {
        for (int i = 0; i < ejercicios.size(); i++) {
            ejercicios.get(i).ordenar(i + 1);
        }
    }
}
