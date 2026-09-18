package com.entrenamiento.app_entrenamiento.model;

import com.entrenamiento.app_entrenamiento.repository.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.controller.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.init.*;
import com.entrenamiento.app_entrenamiento.util.*;

import java.util.ArrayList;
import java.util.List;

public class Jugador {

    private String nombre;
    private List<RegistroRM> registrosRM;

    public Jugador(String nombre) {
        this.nombre = nombre;
        this.registrosRM = new ArrayList<>();
    }

    public void agregarRM(RegistroRM registro) {
        registrosRM.add(registro);
    }

    public String getNombre() {
        return nombre;
    }

    public double obtenerRM(Ejercicio ejercicio) {

        for (int i = registrosRM.size() - 1; i >= 0; i--) {

            RegistroRM registro = registrosRM.get(i);

            if (registro.getEjercicio()
                    .getNombre()
                    .equalsIgnoreCase(ejercicio.getNombre())) {

                return registro.getPeso();
            }
        }

        return 0;
    }
}