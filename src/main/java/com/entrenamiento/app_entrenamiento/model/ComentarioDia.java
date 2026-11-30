package com.entrenamiento.app_entrenamiento.model;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;

// Comentario del jugador sobre un día del plan asignado (T32, decisión 36).
// Uno por día (UNIQUE de V14); si el entrenador quita el día, la base lo
// borra con él. creadoEn es el instante del alta; editadoEn, el de la última
// edición (null si nunca se editó).
@Entity
public class ComentarioDia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @OneToOne(optional = false)
    @JoinColumn(name = "dia_id")
    private PlanAsignadoDia dia;

    private String texto;

    private Instant creadoEn;

    private Instant editadoEn;

    private Instant leidoEn;

    public ComentarioDia() {
    }

    public ComentarioDia(PlanAsignadoDia dia, String texto, Instant creadoEn) {
        this.dia = dia;
        this.texto = texto;
        this.creadoEn = creadoEn;
    }

    // Reemplaza el texto y guarda el instante de la edición (decisión 36).
    // Al editarlo vuelve a sin leer para que el entrenador lo vea en el panel (decisión 125).
    public void editar(String texto, Instant editadoEn) {
        this.texto = texto;
        this.editadoEn = editadoEn;
        this.leidoEn = null;
    }

    // Marca el comentario como leído; idempotente (si ya estaba leído, conserva la fecha).
    public void marcarLeido(Instant leidoEn) {
        if (this.leidoEn == null) {
            this.leidoEn = leidoEn;
        }
    }

    public int getId() {
        return id;
    }

    public PlanAsignadoDia getDia() {
        return dia;
    }

    public String getTexto() {
        return texto;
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
