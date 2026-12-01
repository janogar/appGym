package com.entrenamiento.app_entrenamiento.model;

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

// Día de una semana de plantilla. numero va de 1 a 7 dentro de la semana
// (decisión 22); nombre es opcional.
@Entity
public class PlantillaDia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @ManyToOne(optional = false)
    private PlantillaSemana semana;

    private int numero;

    private String nombre;

    @OneToMany(mappedBy = "dia", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orden")
    private List<PlantillaEjercicio> ejercicios = new ArrayList<>();

    public PlantillaDia() {
    }

    PlantillaDia(PlantillaSemana semana, int numero, String nombre) {
        this.semana = semana;
        this.numero = numero;
        this.nombre = nombre;
    }

    public int getId() {
        return id;
    }

    public PlantillaSemana getSemana() {
        return semana;
    }

    public int getNumero() {
        return numero;
    }

    public String getNombre() {
        return nombre;
    }

    public List<PlantillaEjercicio> getEjercicios() {
        return ejercicios;
    }

    public PlantillaEjercicio agregarEjercicio(Ejercicio ejercicio, int orden, String observacion) {
        PlantillaEjercicio delDia = new PlantillaEjercicio(this, ejercicio, orden, observacion);
        ejercicios.add(delDia);
        return delDia;
    }

    // posicion va de 1 a ejercicios.size() + 1; los demás se renumeran.
    public PlantillaEjercicio insertarEjercicio(Ejercicio ejercicio, int posicion, String observacion) {
        PlantillaEjercicio delDia = new PlantillaEjercicio(this, ejercicio, posicion, observacion);
        ejercicios.add(posicion - 1, delDia);
        renumerarEjercicios();
        return delDia;
    }

    // Reemplaza el orden sin vaciar la lista (conserva las entidades JPA).
    public void reordenarEjercicios(List<PlantillaEjercicio> ordenados) {
        for (int i = 0; i < ordenados.size(); i++) {
            ejercicios.set(i, ordenados.get(i));
        }
        renumerarEjercicios();
    }

    public void renombrar(String nombre) {
        this.nombre = nombre;
    }

    // Los ejercicios que quedan se renumeran 1, 2, … sin huecos.
    public void quitarEjercicio(PlantillaEjercicio delDia) {
        ejercicios.remove(delDia);
        renumerarEjercicios();
    }

    // posicion va de 1 a la cantidad de ejercicios; el service la valida.
    public void moverEjercicio(PlantillaEjercicio delDia, int posicion) {
        ejercicios.remove(delDia);
        ejercicios.add(posicion - 1, delDia);
        renumerarEjercicios();
    }

    void numerar(int numero) {
        this.numero = numero;
    }

    private void renumerarEjercicios() {
        for (int i = 0; i < ejercicios.size(); i++) {
            ejercicios.get(i).ordenar(i + 1);
        }
    }
}
