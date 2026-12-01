package com.entrenamiento.app_entrenamiento.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

// Pareja (texto normalizado, ejercicio) aprendida por un entrenador al elegir
// ejercicios desde texto libre o desde el buscador (decisión 140).
@Entity
@Table(name = "vocabulario_entrenador")
public class VocabularioEntrenador {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "entrenador_id", nullable = false)
    private Usuario entrenador;

    @Column(nullable = false)
    private String texto;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ejercicio_id", nullable = false)
    private Ejercicio ejercicio;

    @Column(nullable = false)
    private int confirmaciones;

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    protected VocabularioEntrenador() {
    }

    public VocabularioEntrenador(Usuario entrenador, String texto, Ejercicio ejercicio, Instant actualizadoEn) {
        this.entrenador = entrenador;
        this.texto = texto;
        this.ejercicio = ejercicio;
        this.confirmaciones = 1;
        this.actualizadoEn = actualizadoEn;
    }

    public void confirmar(Instant instante) {
        this.confirmaciones++;
        this.actualizadoEn = instante;
    }

    public Integer getId() {
        return id;
    }

    public Usuario getEntrenador() {
        return entrenador;
    }

    public String getTexto() {
        return texto;
    }

    public Ejercicio getEjercicio() {
        return ejercicio;
    }

    public int getConfirmaciones() {
        return confirmaciones;
    }

    public Instant getActualizadoEn() {
        return actualizadoEn;
    }
}
