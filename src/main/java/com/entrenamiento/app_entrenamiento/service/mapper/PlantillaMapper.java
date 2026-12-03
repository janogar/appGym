package com.entrenamiento.app_entrenamiento.service.mapper;

import com.entrenamiento.app_entrenamiento.dto.PlantillaResponse;
import com.entrenamiento.app_entrenamiento.dto.PlantillaResumenResponse;
import com.entrenamiento.app_entrenamiento.model.Plantilla;
import com.entrenamiento.app_entrenamiento.model.PlantillaDia;
import com.entrenamiento.app_entrenamiento.model.PlantillaEjercicio;
import com.entrenamiento.app_entrenamiento.model.PlantillaSemana;
import com.entrenamiento.app_entrenamiento.model.PlantillaSerie;

// Mapeo manual Plantilla -> DTO (decisión 39). Solo lo usan los services.
public final class PlantillaMapper {

    private PlantillaMapper() {
    }

    public static PlantillaResumenResponse aResumen(Plantilla plantilla) {
        return new PlantillaResumenResponse(
                plantilla.getId(),
                plantilla.getNombre(),
                plantilla.getEntrenador().getId(),
                plantilla.isActiva(),
                plantilla.getCreadaEn(),
                plantilla.getSemanas().size());
    }

    public static PlantillaResponse aResponse(Plantilla plantilla) {
        return new PlantillaResponse(
                plantilla.getId(),
                plantilla.getNombre(),
                plantilla.getEntrenador().getId(),
                plantilla.isActiva(),
                plantilla.getCreadaEn(),
                plantilla.getSemanas().stream().map(PlantillaMapper::semana).toList());
    }

    private static PlantillaResponse.Semana semana(PlantillaSemana semana) {
        return new PlantillaResponse.Semana(
                semana.getId(),
                semana.getNumero(),
                semana.getDias().stream().map(PlantillaMapper::dia).toList());
    }

    private static PlantillaResponse.Dia dia(PlantillaDia dia) {
        return new PlantillaResponse.Dia(
                dia.getId(),
                dia.getNumero(),
                dia.getNombre(),
                dia.getEjercicios().stream().map(PlantillaMapper::ejercicio).toList());
    }

    private static PlantillaResponse.Ejercicio ejercicio(PlantillaEjercicio delDia) {
        return new PlantillaResponse.Ejercicio(
                delDia.getId(),
                delDia.getOrden(),
                delDia.getEjercicio().getId(),
                delDia.getEjercicio().getNombre(),
                delDia.getEjercicio().getVideo(),
                delDia.getObservacion(),
                delDia.isCombinadoConAnterior(),
                delDia.isCircuito(),
                delDia.getVueltas(),
                delDia.getSeries().stream().map(PlantillaMapper::serie).toList());
    }

    private static PlantillaResponse.Serie serie(PlantillaSerie serie) {
        return new PlantillaResponse.Serie(
                serie.getId(),
                serie.getOrden(),
                serie.getTipoCarga(),
                serie.getRepeticiones(),
                serie.getRepeticionesParte2(),
                serie.getSegundos(),
                serie.isAlMaximo(),
                serie.getPorcentajeRm(),
                serie.getKilos(),
                serie.getEjercicioBase() == null ? null : serie.getEjercicioBase().getId(),
                serie.getEjercicioBase() == null ? null : serie.getEjercicioBase().getNombre());
    }
}
