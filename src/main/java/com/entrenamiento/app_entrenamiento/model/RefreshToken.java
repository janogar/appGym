package com.entrenamiento.app_entrenamiento.model;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

// Refresh token guardado en la base (decisión 8). Solo se guarda el hash del
// valor; revocadoEn null = activo.
@Entity
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @ManyToOne(optional = false)
    private Usuario usuario;

    private String tokenHash;

    private Instant creadoEn;

    private Instant venceEn;

    private Instant revocadoEn;

    public RefreshToken() {
    }

    public RefreshToken(
            Usuario usuario,
            String tokenHash,
            Instant creadoEn,
            Instant venceEn) {

        this.usuario = usuario;
        this.tokenHash = tokenHash;
        this.creadoEn = creadoEn;
        this.venceEn = venceEn;
    }

    public int getId() {
        return id;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public Instant getVenceEn() {
        return venceEn;
    }

    public Instant getRevocadoEn() {
        return revocadoEn;
    }

    public boolean isRevocado() {
        return revocadoEn != null;
    }
}
