package com.entrenamiento.app_entrenamiento.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;

// Plantilla de un entrenador: Plantilla > Semana > Día > EjercicioDelDía > Serie
// (sección 5). Es privada de su entrenador (decisión 26). Las partes se guardan
// en cascada desde acá.
@Entity
public class Plantilla {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @ManyToOne(optional = false)
    private Usuario entrenador;

    private String nombre;

    private Instant creadaEn;

    @OneToMany(mappedBy = "plantilla", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numero")
    private List<PlantillaSemana> semanas = new ArrayList<>();

    public Plantilla() {
    }

    public Plantilla(Usuario entrenador, String nombre, Instant creadaEn) {
        this.entrenador = entrenador;
        this.nombre = nombre;
        this.creadaEn = creadaEn;
    }

    public int getId() {
        return id;
    }

    public Usuario getEntrenador() {
        return entrenador;
    }

    // Inactiva mientras su entrenador está dado de baja (decisión 83); si se
    // reactiva, vuelve sola.
    public boolean isActiva() {
        return entrenador.isActivo();
    }

    // El ADMIN la pasa a otro entrenador (decisiones 11 y 83).
    public void transferir(Usuario entrenador) {
        this.entrenador = entrenador;
    }

    public String getNombre() {
        return nombre;
    }

    public Instant getCreadaEn() {
        return creadaEn;
    }

    public List<PlantillaSemana> getSemanas() {
        return semanas;
    }

    public PlantillaSemana agregarSemana(int numero) {
        PlantillaSemana semana = new PlantillaSemana(this, numero);
        semanas.add(semana);
        return semana;
    }

    public void renombrar(String nombre) {
        this.nombre = nombre;
    }

    // Las semanas que quedan se renumeran 1, 2, … sin huecos.
    public void quitarSemana(PlantillaSemana semana) {
        semanas.remove(semana);
        renumerarSemanas();
    }

    // posicion va de 1 a la cantidad de semanas; el service la valida.
    public void moverSemana(PlantillaSemana semana, int posicion) {
        semanas.remove(semana);
        semanas.add(posicion - 1, semana);
        renumerarSemanas();
    }

    private void renumerarSemanas() {
        for (int i = 0; i < semanas.size(); i++) {
            semanas.get(i).numerar(i + 1);
        }
    }
}
