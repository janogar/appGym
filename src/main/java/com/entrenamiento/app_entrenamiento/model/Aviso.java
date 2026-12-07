package com.entrenamiento.app_entrenamiento.model;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

// Aviso de un hecho para su destinatario (T143, decisión 159): un aviso por
// evento. jugador es el jugador al que se refiere el hecho; destinatario, quien
// lo recibe (su entrenador o el propio jugador). Los ids de referencia quedan
// en null si la base borra lo que referencian (V36). Se borra a los 90 días y
// con la cuenta (decisión 84).
@Entity
public class Aviso {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    private int destinatarioId;

    @ManyToOne(optional = false)
    private Usuario jugador;

    @Enumerated(EnumType.STRING)
    private TipoAviso tipo;

    private Integer planId;

    private Integer diaId;

    private Integer clipId;

    @ManyToOne
    private Ejercicio ejercicio;

    private Instant creadoEn;

    private Instant leidoEn;

    public Aviso() {
    }

    public Aviso(
            int destinatarioId,
            Usuario jugador,
            TipoAviso tipo,
            Integer planId,
            Integer diaId,
            Integer clipId,
            Ejercicio ejercicio,
            Instant creadoEn) {
        this.destinatarioId = destinatarioId;
        this.jugador = jugador;
        this.tipo = tipo;
        this.planId = planId;
        this.diaId = diaId;
        this.clipId = clipId;
        this.ejercicio = ejercicio;
        this.creadoEn = creadoEn;
    }

    // Idempotente: si ya estaba leído, conserva la primera fecha.
    public void marcarLeido(Instant leidoEn) {
        if (this.leidoEn == null) {
            this.leidoEn = leidoEn;
        }
    }

    public int getId() {
        return id;
    }

    public int getDestinatarioId() {
        return destinatarioId;
    }

    public Usuario getJugador() {
        return jugador;
    }

    public TipoAviso getTipo() {
        return tipo;
    }

    public Integer getPlanId() {
        return planId;
    }

    public Integer getDiaId() {
        return diaId;
    }

    public Integer getClipId() {
        return clipId;
    }

    public Ejercicio getEjercicio() {
        return ejercicio;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public Instant getLeidoEn() {
        return leidoEn;
    }
}
