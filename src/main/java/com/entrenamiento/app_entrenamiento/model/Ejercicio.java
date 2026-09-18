package com.entrenamiento.app_entrenamiento.model;

import com.entrenamiento.app_entrenamiento.repository.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.controller.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.init.*;
import com.entrenamiento.app_entrenamiento.util.*;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class Ejercicio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    private String nombre;

    private String tipo;

    private String foto;

    private String video;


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
}