package com.entrenamiento.app_entrenamiento.model;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

// Suscripción push de un celular (T144, decisión 159). El endpoint identifica
// al celular y es único: si entra con otro usuario, la fila se reasigna. Se
// borra con la cuenta (V37) y cuando el servicio de push responde 404 o 410.
@Entity
public class SuscripcionPush {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    private int usuarioId;

    private String endpoint;

    private String p256dh;

    private String auth;

    private Instant creadoEn;

    public SuscripcionPush() {
    }

    public SuscripcionPush(int usuarioId, String endpoint, String p256dh, String auth, Instant creadoEn) {
        this.usuarioId = usuarioId;
        this.endpoint = endpoint;
        this.p256dh = p256dh;
        this.auth = auth;
        this.creadoEn = creadoEn;
    }

    // Mismo celular con otro login o con claves nuevas.
    public void reasignar(int usuarioId, String p256dh, String auth) {
        this.usuarioId = usuarioId;
        this.p256dh = p256dh;
        this.auth = auth;
    }

    public int getId() {
        return id;
    }

    public int getUsuarioId() {
        return usuarioId;
    }

    public String getEndpoint() {
        return endpoint;
    }

    public String getP256dh() {
        return p256dh;
    }

    public String getAuth() {
        return auth;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }
}
