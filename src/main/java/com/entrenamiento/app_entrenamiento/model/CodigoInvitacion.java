package com.entrenamiento.app_entrenamiento.model;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

// Código de invitación de un entrenador (decisión 16): un solo uso, vence a
// los 7 días y el entrenador lo puede revocar. usadoEn y revocadoEn null =
// pendiente, si no venció.
@Entity
public class CodigoInvitacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    private String codigo;

    @ManyToOne(optional = false)
    private Usuario entrenador;

    private Instant creadoEn;

    private Instant venceEn;

    @ManyToOne
    private Usuario usadoPor;

    private Instant usadoEn;

    private Instant revocadoEn;

    public CodigoInvitacion() {
    }

    public CodigoInvitacion(
            String codigo,
            Usuario entrenador,
            Instant creadoEn,
            Instant venceEn) {

        this.codigo = codigo;
        this.entrenador = entrenador;
        this.creadoEn = creadoEn;
        this.venceEn = venceEn;
    }

    public int getId() {
        return id;
    }

    public String getCodigo() {
        return codigo;
    }

    public Usuario getEntrenador() {
        return entrenador;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public Instant getVenceEn() {
        return venceEn;
    }

    public Usuario getUsadoPor() {
        return usadoPor;
    }

    public Instant getUsadoEn() {
        return usadoEn;
    }

    public Instant getRevocadoEn() {
        return revocadoEn;
    }

    public boolean isUsado() {
        return usadoEn != null;
    }

    public boolean isRevocado() {
        return revocadoEn != null;
    }

    public boolean isVencido(Instant ahora) {
        return !venceEn.isAfter(ahora);
    }

    // Se puede usar para registrarse: ni usado, ni revocado, ni vencido.
    public boolean isVigente(Instant ahora) {
        return !isUsado() && !isRevocado() && !isVencido(ahora);
    }

    public void revocar(Instant ahora) {
        this.revocadoEn = ahora;
    }
}
