package com.entrenamiento.app_entrenamiento.model;

import java.time.Instant;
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

// Plan asignado a un jugador: copia independiente de una plantilla (sección 5,
// decisión 26), con la misma estructura PlanAsignado > Semana > Día >
// EjercicioDelDía > Serie. Las partes se guardan en cascada desde acá.
// plantillaId es solo la referencia a la plantilla de origen: no es una
// asociación y queda en NULL si se borra (V11). Un solo plan activo por
// jugador (decisión 25).
@Entity
public class PlanAsignado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @ManyToOne(optional = false)
    private Usuario jugador;

    private Integer plantillaId;

    private String nombre;

    private LocalDate fechaInicio;

    private boolean activo;

    private Instant asignadoEn;

    @OneToMany(mappedBy = "plan", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numero")
    private List<PlanAsignadoSemana> semanas = new ArrayList<>();

    public PlanAsignado() {
    }

    PlanAsignado(Usuario jugador, Integer plantillaId, String nombre, LocalDate fechaInicio, Instant asignadoEn) {
        this.jugador = jugador;
        this.plantillaId = plantillaId;
        this.nombre = nombre;
        this.fechaInicio = fechaInicio;
        this.activo = true;
        this.asignadoEn = asignadoEn;
    }

    // Copia completa de la plantilla para el jugador, activa: semanas, días
    // con su número y sus fechas, ejercicios y series con su tipo de carga.
    public static PlanAsignado desde(Plantilla plantilla, Usuario jugador, LocalDate fechaInicio, Instant ahora) {
        PlanAsignado plan = new PlanAsignado(jugador, plantilla.getId(), plantilla.getNombre(), fechaInicio, ahora);
        for (PlantillaSemana semanaOrigen : plantilla.getSemanas()) {
            PlanAsignadoSemana semana = plan.agregarSemana(semanaOrigen.getNumero());
            for (PlantillaDia diaOrigen : semanaOrigen.getDias()) {
                PlanAsignadoDia dia = semana.agregarDia(diaOrigen.getNumero(), diaOrigen.getNombre(),
                        fechaDelDia(fechaInicio, semanaOrigen.getNumero(), diaOrigen.getNumero()));
                for (PlantillaEjercicio ejercicioOrigen : diaOrigen.getEjercicios()) {
                    PlanAsignadoEjercicio delDia = dia.agregarEjercicio(ejercicioOrigen.getEjercicio(),
                            ejercicioOrigen.getOrden(), ejercicioOrigen.getObservacion());
                    delDia.combinarConAnterior(ejercicioOrigen.isCombinadoConAnterior());
                    delDia.configurarCircuito(ejercicioOrigen.isCircuito(), ejercicioOrigen.getVueltas());
                    for (PlantillaSerie serie : ejercicioOrigen.getSeries()) {
                        delDia.agregarSerie(serie.getOrden(), serie.getTipoCarga(), serie.getRepeticiones(),
                                serie.getRepeticionesParte2(), serie.getSegundos(), serie.isAlMaximo(),
                                serie.getPorcentajeRm(), serie.getKilos(), serie.getEjercicioBase());
                    }
                }
            }
        }
        return plan;
    }

    // fecha = fechaInicio + (semana - 1) * 7 + (día - 1) (decisión 22).
    static LocalDate fechaDelDia(LocalDate fechaInicio, int semana, int dia) {
        return fechaInicio.plusDays((semana - 1) * 7L + (dia - 1));
    }

    public int getId() {
        return id;
    }

    public Usuario getJugador() {
        return jugador;
    }

    public Integer getPlantillaId() {
        return plantillaId;
    }

    public String getNombre() {
        return nombre;
    }

    public LocalDate getFechaInicio() {
        return fechaInicio;
    }

    public boolean isActivo() {
        return activo;
    }

    public Instant getAsignadoEn() {
        return asignadoEn;
    }

    public List<PlanAsignadoSemana> getSemanas() {
        return semanas;
    }

    public PlanAsignadoSemana agregarSemana(int numero) {
        PlanAsignadoSemana semana = new PlanAsignadoSemana(this, numero);
        semanas.add(semana);
        return semana;
    }

    // Al asignarle otro plan al jugador, este deja de ser el activo y se
    // conserva.
    public void desactivar() {
        this.activo = false;
    }

    public void renombrar(String nombre) {
        this.nombre = nombre;
    }

    // Las semanas que quedan se renumeran 1, 2, … sin huecos, y sus días
    // toman la fecha de su número nuevo (decisión 22).
    public void quitarSemana(PlanAsignadoSemana semana) {
        semanas.remove(semana);
        renumerarSemanas();
    }

    // posicion va de 1 a la cantidad de semanas; el service la valida.
    public void moverSemana(PlanAsignadoSemana semana, int posicion) {
        semanas.remove(semana);
        semanas.add(posicion - 1, semana);
        renumerarSemanas();
    }

    private void renumerarSemanas() {
        for (int i = 0; i < semanas.size(); i++) {
            semanas.get(i).numerar(i + 1);
        }
    }
}
