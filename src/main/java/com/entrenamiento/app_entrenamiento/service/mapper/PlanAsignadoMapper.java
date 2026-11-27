package com.entrenamiento.app_entrenamiento.service.mapper;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.entrenamiento.app_entrenamiento.dto.PlanAsignadoListaResponse;
import com.entrenamiento.app_entrenamiento.dto.PlanAsignadoResponse;
import com.entrenamiento.app_entrenamiento.dto.PlanAsignadoResumenResponse;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoEjercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSemana;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSerie;
import com.entrenamiento.app_entrenamiento.model.RegistroRM;
import com.entrenamiento.app_entrenamiento.util.CalculadoraEntrenamiento;

// Mapeo manual PlanAsignado -> DTO (decisión 39). Solo lo usan los services.
public final class PlanAsignadoMapper {

    // RM vigente: el de fecha más reciente, desempate por id (decisión 28).
    private static final Comparator<RegistroRM> VIGENCIA = Comparator
            .comparing(RegistroRM::getFecha)
            .thenComparing(RegistroRM::getId);

    private PlanAsignadoMapper() {
    }

    public static PlanAsignadoResumenResponse aResumen(PlanAsignado plan) {
        return new PlanAsignadoResumenResponse(
                plan.getId(),
                plan.getJugador().getId(),
                plan.getPlantillaId(),
                plan.getNombre(),
                plan.getFechaInicio(),
                plan.getSemanas().size());
    }

    public static PlanAsignadoListaResponse aLista(PlanAsignado plan) {
        return new PlanAsignadoListaResponse(
                plan.getId(),
                plan.getPlantillaId(),
                plan.getNombre(),
                plan.getFechaInicio(),
                plan.isActivo(),
                plan.getAsignadoEn(),
                plan.getSemanas().size());
    }

    // Plan completo con los kilos de cada serie. registros son los RM del
    // jugador; hoy sale del Clock de app.zona-horaria.
    public static PlanAsignadoResponse aResponse(PlanAsignado plan, List<RegistroRM> registros, LocalDate hoy) {
        Map<Integer, List<RegistroRM>> rmPorEjercicio = new HashMap<>();
        for (RegistroRM registro : registros) {
            rmPorEjercicio.computeIfAbsent(registro.getEjercicio().getId(), id -> new ArrayList<>())
                    .add(registro);
        }
        return new PlanAsignadoResponse(
                plan.getId(),
                plan.getJugador().getId(),
                plan.getPlantillaId(),
                plan.getNombre(),
                plan.getFechaInicio(),
                plan.isActivo(),
                plan.getAsignadoEn(),
                plan.getSemanas().stream().map(semana -> semana(semana, rmPorEjercicio, hoy)).toList());
    }

    // RM según la fecha del día (decisión 29): un día pasado usa el RM vigente
    // en su fecha; uno de hoy o futuro, el RM actual. null si no hay. Todavía
    // no hay resultados sobre el plan (T30): todos los días cuentan como sin
    // resultados.
    public static Double rmSegunFecha(List<RegistroRM> delEjercicio, LocalDate fechaDia, LocalDate hoy) {
        if (delEjercicio == null) {
            return null;
        }
        boolean pasado = fechaDia.isBefore(hoy);
        return delEjercicio.stream()
                .filter(registro -> !pasado || !registro.getFecha().isAfter(fechaDia))
                .max(VIGENCIA)
                .map(RegistroRM::getPeso)
                .orElse(null);
    }

    // Kilos de la serie según su tipo de carga. En PORCENTAJE_RM, el % (75 =
    // 75 %) del RM del ejercicio base con el redondeo de la decisión 30, o
    // null sin RM (como la decisión 51).
    public static Double kilos(PlanAsignadoSerie serie, Double rmBase) {
        return switch (serie.getTipoCarga()) {
            case PORCENTAJE_RM -> rmBase == null
                    ? null
                    // Primero se multiplica: rm * 0,7 pierde precisión y puede
                    // caer del lado equivocado de un .25 o un .75.
                    : CalculadoraEntrenamiento.redondearPeso(rmBase * serie.getPorcentajeRm() / 100);
            case KILOS_FIJOS -> serie.getKilos();
            case SIN_CARGA -> null;
        };
    }

    private static PlanAsignadoResponse.Semana semana(
            PlanAsignadoSemana semana, Map<Integer, List<RegistroRM>> rmPorEjercicio, LocalDate hoy) {

        return new PlanAsignadoResponse.Semana(
                semana.getId(),
                semana.getNumero(),
                semana.getDias().stream().map(dia -> dia(dia, rmPorEjercicio, hoy)).toList());
    }

    private static PlanAsignadoResponse.Dia dia(
            PlanAsignadoDia dia, Map<Integer, List<RegistroRM>> rmPorEjercicio, LocalDate hoy) {

        return new PlanAsignadoResponse.Dia(
                dia.getId(),
                dia.getNumero(),
                dia.getNombre(),
                dia.getFechaOriginal(),
                dia.getFechaActual(),
                dia.getEjercicios().stream()
                        .map(delDia -> ejercicio(delDia, dia.getFechaActual(), rmPorEjercicio, hoy))
                        .toList());
    }

    private static PlanAsignadoResponse.Ejercicio ejercicio(
            PlanAsignadoEjercicio delDia,
            LocalDate fechaDia,
            Map<Integer, List<RegistroRM>> rmPorEjercicio,
            LocalDate hoy) {

        return new PlanAsignadoResponse.Ejercicio(
                delDia.getId(),
                delDia.getOrden(),
                delDia.getEjercicio().getId(),
                delDia.getEjercicio().getNombre(),
                delDia.getObservacion(),
                delDia.getSeries().stream().map(serie -> serie(serie, fechaDia, rmPorEjercicio, hoy)).toList());
    }

    private static PlanAsignadoResponse.Serie serie(
            PlanAsignadoSerie serie,
            LocalDate fechaDia,
            Map<Integer, List<RegistroRM>> rmPorEjercicio,
            LocalDate hoy) {

        Double rmBase = serie.getEjercicioBase() == null
                ? null
                : rmSegunFecha(rmPorEjercicio.get(serie.getEjercicioBase().getId()), fechaDia, hoy);
        return new PlanAsignadoResponse.Serie(
                serie.getId(),
                serie.getOrden(),
                serie.getTipoCarga(),
                serie.getRepeticiones(),
                serie.getRepeticionesParte2(),
                serie.getSegundos(),
                serie.getPorcentajeRm(),
                serie.getEjercicioBase() == null ? null : serie.getEjercicioBase().getId(),
                serie.getEjercicioBase() == null ? null : serie.getEjercicioBase().getNombre(),
                kilos(serie, rmBase));
    }
}
