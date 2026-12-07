package com.entrenamiento.app_entrenamiento.model;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;

// Clip de técnica de una serie del plan asignado (T89, decisión 123). La base
// guarda solo sus datos: el MP4 y la portada están en la carpeta de videos del
// servidor, con el nombre al azar de `archivo`. Uno por serie (UNIQUE de V28).
// Guarda también el ejercicio, la fecha del día y la descripción de la serie
// (V35, decisión 158): si el entrenador quita la serie, `serie` queda en null
// (ON DELETE SET NULL) y el clip dura sus 30 días. Si se borra la cuenta, la
// base borra la fila en cascada y el archivo lo borra el borrado programado
// (84). El comentario del entrenador va en la misma fila: uno por clip, con su
// fecha (comentadoEn).
@Entity
public class ClipTecnica {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    // Null cuando el entrenador quitó la serie del plan.
    @OneToOne
    @JoinColumn(name = "serie_id")
    private PlanAsignadoSerie serie;

    @ManyToOne(optional = false)
    @JoinColumn(name = "ejercicio_id")
    private Ejercicio ejercicio;

    private LocalDate fecha;

    private String serieTexto;

    @ManyToOne(optional = false)
    private Usuario jugador;

    private String archivo;

    private int duracionSegundos;

    private long tamanoBytes;

    private Instant creadoEn;

    private String comentario;

    private Instant comentadoEn;

    public ClipTecnica() {
    }

    public ClipTecnica(
            PlanAsignadoSerie serie,
            Ejercicio ejercicio,
            LocalDate fecha,
            String serieTexto,
            Usuario jugador,
            String archivo,
            int duracionSegundos,
            long tamanoBytes,
            Instant creadoEn) {
        this.serie = serie;
        this.ejercicio = ejercicio;
        this.fecha = fecha;
        this.serieTexto = serieTexto;
        this.jugador = jugador;
        this.archivo = archivo;
        this.duracionSegundos = duracionSegundos;
        this.tamanoBytes = tamanoBytes;
        this.creadoEn = creadoEn;
    }

    // Deja o reemplaza el comentario del entrenador.
    public void comentar(String texto, Instant comentadoEn) {
        this.comentario = texto;
        this.comentadoEn = comentadoEn;
    }

    public void quitarComentario() {
        this.comentario = null;
        this.comentadoEn = null;
    }

    public int getId() {
        return id;
    }

    public PlanAsignadoSerie getSerie() {
        return serie;
    }

    public Ejercicio getEjercicio() {
        return ejercicio;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public String getSerieTexto() {
        return serieTexto;
    }

    public Usuario getJugador() {
        return jugador;
    }

    public String getArchivo() {
        return archivo;
    }

    public int getDuracionSegundos() {
        return duracionSegundos;
    }

    public long getTamanoBytes() {
        return tamanoBytes;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public String getComentario() {
        return comentario;
    }

    public Instant getComentadoEn() {
        return comentadoEn;
    }
}
