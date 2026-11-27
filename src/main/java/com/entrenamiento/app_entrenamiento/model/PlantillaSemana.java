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

// Semana de una plantilla, numerada desde 1.
@Entity
public class PlantillaSemana {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @ManyToOne(optional = false)
    private Plantilla plantilla;

    private int numero;

    @OneToMany(mappedBy = "semana", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numero")
    private List<PlantillaDia> dias = new ArrayList<>();

    public PlantillaSemana() {
    }

    PlantillaSemana(Plantilla plantilla, int numero) {
        this.plantilla = plantilla;
        this.numero = numero;
    }

    public int getId() {
        return id;
    }

    public Plantilla getPlantilla() {
        return plantilla;
    }

    public int getNumero() {
        return numero;
    }

    public List<PlantillaDia> getDias() {
        return dias;
    }

    public PlantillaDia agregarDia(int numero, String nombre) {
        PlantillaDia dia = new PlantillaDia(this, numero, nombre);
        dias.add(dia);
        return dia;
    }
}
