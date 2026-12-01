package com.entrenamiento.app_entrenamiento.model;

import com.entrenamiento.app_entrenamiento.repository.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.init.*;
import com.entrenamiento.app_entrenamiento.util.*;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

@Entity
public class Ejercicio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    private String nombre;

    private String tipo;

    private String foto;

    private String video;

    // Quién lo creó (sección 5). Null en los ejercicios iniciales y en los de
    // antes de V17: esos los editan y borran solo el ADMIN (decisión 80).
    @ManyToOne(fetch = FetchType.LAZY)
    private Usuario creadoPor;

    // Desactivado: no se agrega a plantillas ni planes (decisión 21).
    private boolean activo = true;

    // Ejercicio del que toma el % por defecto al planificar (decisión 137).
    @ManyToOne(fetch = FetchType.LAZY)
    private Ejercicio rmBase;

    // Ejercicio y porcentaje desde los que se estima el RM si no tiene propio (decisión 137).
    @ManyToOne(fetch = FetchType.LAZY)
    private Ejercicio rmEstimadoDe;

    private Double rmEstimadoPorcentaje;


    public Ejercicio() {
    }


    public Ejercicio(
            int id,
            String nombre,
            String tipo) {

        this.id = id;
        this.nombre = nombre;
        this.tipo = tipo;
    }


    public Ejercicio(
            String nombre,
            String tipo) {

        this.nombre = nombre;
        this.tipo = tipo;
    }


    public Ejercicio(
            String nombre,
            String tipo,
            Usuario creadoPor) {

        this.nombre = nombre;
        this.tipo = tipo;
        this.creadoPor = creadoPor;
    }


    public int getId() {
        return id;
    }


    public String getNombre() {
        return nombre;
    }


    public String getTipo() {
        return tipo;
    }


    public String getFoto() {
        return foto;
    }


    public String getVideo() {
        return video;
    }


    public Usuario getCreadoPor() {
        return creadoPor;
    }


    public boolean isActivo() {
        return activo;
    }


    public void setActivo(boolean activo) {
        this.activo = activo;
    }


    public void setNombre(String nombre) {
        this.nombre = nombre;
    }


    public void setTipo(String tipo) {
        this.tipo = tipo;
    }


    public void setFoto(String foto) {
        this.foto = foto;
    }


    public void setVideo(String video) {
        this.video = video;
    }


    public Ejercicio getRmBase() {
        return rmBase;
    }


    public void setRmBase(Ejercicio rmBase) {
        this.rmBase = rmBase;
    }


    public Ejercicio getRmEstimadoDe() {
        return rmEstimadoDe;
    }


    public void setRmEstimadoDe(Ejercicio rmEstimadoDe) {
        this.rmEstimadoDe = rmEstimadoDe;
    }


    public Double getRmEstimadoPorcentaje() {
        return rmEstimadoPorcentaje;
    }


    public void setRmEstimadoPorcentaje(Double rmEstimadoPorcentaje) {
        this.rmEstimadoPorcentaje = rmEstimadoPorcentaje;
    }
}