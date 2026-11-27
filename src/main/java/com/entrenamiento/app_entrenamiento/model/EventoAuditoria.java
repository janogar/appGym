package com.entrenamiento.app_entrenamiento.model;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

// Evento de auditoría (decisiones 17 y 58): quién (actor; null = el sistema),
// qué (tipo), sobre quién (afectado) y cuándo (fecha, UTC), con un detalle opcional.
// Al borrar una cuenta (decisión 84) sus eventos quedan con actor y afectado en null.
@Entity
public class EventoAuditoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @Enumerated(EnumType.STRING)
    private TipoEventoAuditoria tipo;

    @ManyToOne(fetch = FetchType.LAZY)
    private Usuario actor;

    @ManyToOne(fetch = FetchType.LAZY)
    private Usuario afectado;

    private Instant fecha;

    private String detalle;

    public EventoAuditoria() {
    }

    public EventoAuditoria(
            TipoEventoAuditoria tipo,
            Usuario actor,
            Usuario afectado,
            Instant fecha,
            String detalle) {

        this.tipo = tipo;
        this.actor = actor;
        this.afectado = afectado;
        this.fecha = fecha;
        this.detalle = detalle;
    }

    public int getId() {
        return id;
    }

    public TipoEventoAuditoria getTipo() {
        return tipo;
    }

    public Usuario getActor() {
        return actor;
    }

    public Usuario getAfectado() {
        return afectado;
    }

    public Instant getFecha() {
        return fecha;
    }

    public String getDetalle() {
        return detalle;
    }

    // Borrado programado (decisión 84): la reasignación pierde los nombres.
    public void setDetalle(String detalle) {
        this.detalle = detalle;
    }
}
