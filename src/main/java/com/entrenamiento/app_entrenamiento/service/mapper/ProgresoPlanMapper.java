package com.entrenamiento.app_entrenamiento.service.mapper;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import com.entrenamiento.app_entrenamiento.dto.HistorialEjercicioPlanResponse;
import com.entrenamiento.app_entrenamiento.dto.ProgresoPlanResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoEjercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSerie;
import com.entrenamiento.app_entrenamiento.model.ResultadoCircuito;
import com.entrenamiento.app_entrenamiento.model.ResultadoSeriePlan;
import com.entrenamiento.app_entrenamiento.model.TipoCarga;

// Progreso sobre el plan asignado (T31, decisión 76). Mapeo manual (decisión
// 39); solo lo usan los services.
public final class ProgresoPlanMapper {

    private ProgresoPlanMapper() {
    }

    // resultados son los de las series del plan y resultadosCircuito los de sus
    // circuitos (T129, decisión 154); hoy sale del Clock de app.zona-horaria.
    // - Cumplimiento (33, 34, 154): series de los días con fechaActual hasta hoy,
    //   también las SIN_CARGA; hechas, las que tienen resultado o pertenecen a
    //   un circuito con resultado. Cada día cuenta en la semana ISO de su
    //   fechaActual.
    // - Volumen (34, 154): peso × repeticiones de cada resultado de serie en la
    //   semana ISO de su fecha, sin las series SIN_CARGA y sin circuitos.
    public static ProgresoPlanResponse aProgreso(
            PlanAsignado plan,
            List<ResultadoSeriePlan> resultados,
            List<ResultadoCircuito> resultadosCircuito,
            LocalDate hoy) {

        Set<Integer> hechas = new HashSet<>();
        for (ResultadoSeriePlan resultado : resultados) {
            hechas.add(resultado.getSerie().getId());
        }
        Set<Integer> circuitosHechos = new HashSet<>();
        for (ResultadoCircuito resultado : resultadosCircuito) {
            circuitosHechos.add(resultado.getEjercicioDia().getId());
        }

        Map<LocalDate, Semana> semanas = new TreeMap<>();
        Semana total = new Semana();
        for (PlanAsignadoDia dia : diasHasta(plan, hoy)) {
            Semana semana = semanas.computeIfAbsent(lunes(dia.getFechaActual()), lunes -> new Semana());
            boolean enCircuitoHecho = false;
            for (PlanAsignadoEjercicio ejercicio : dia.getEjercicios()) {
                if (!ejercicio.isCombinadoConAnterior()) {
                    enCircuitoHecho = ejercicio.isCircuito() && circuitosHechos.contains(ejercicio.getId());
                }
                for (PlanAsignadoSerie serie : ejercicio.getSeries()) {
                    boolean hecha = enCircuitoHecho || hechas.contains(serie.getId());
                    semana.contar(hecha);
                    total.contar(hecha);
                }
            }
        }
        for (ResultadoSeriePlan resultado : resultados) {
            if (resultado.getSerie().getTipoCarga() != TipoCarga.SIN_CARGA) {
                semanas.computeIfAbsent(lunes(resultado.getFecha()), lunes -> new Semana()).volumen +=
                        resultado.getPeso() * resultado.getRepeticiones();
            }
        }

        return new ProgresoPlanResponse(
                plan.getId(),
                total.planificadas,
                total.hechas,
                total.porcentaje(),
                semanas.entrySet().stream()
                        .map(entrada -> new ProgresoPlanResponse.Semana(
                                entrada.getKey(),
                                entrada.getKey().plusDays(6),
                                entrada.getValue().planificadas,
                                entrada.getValue().hechas,
                                entrada.getValue().porcentaje(),
                                entrada.getValue().volumen))
                        .toList());
    }

    // resultados vienen del más nuevo al más viejo. pesoMaximo, el mayor peso
    // registrado (decisión 35), o null sin resultados.
    public static HistorialEjercicioPlanResponse aHistorial(Ejercicio ejercicio, List<ResultadoSeriePlan> resultados) {
        return new HistorialEjercicioPlanResponse(
                ejercicio.getId(),
                ejercicio.getNombre(),
                resultados.size(),
                resultados.stream().map(ResultadoSeriePlan::getPeso).max(Double::compare).orElse(null),
                resultados.stream().map(ProgresoPlanMapper::aResultado).toList());
    }

    private static HistorialEjercicioPlanResponse.Resultado aResultado(ResultadoSeriePlan resultado) {
        PlanAsignadoSerie serie = resultado.getSerie();
        return new HistorialEjercicioPlanResponse.Resultado(
                resultado.getId(),
                serie == null ? null : serie.getId(),
                serie == null ? null : serie.getEjercicioDia().getDia().getSemana().getPlan().getId(),
                resultado.getFecha(),
                resultado.getPeso(),
                resultado.getRepeticiones(),
                resultado.getRepeticionesParte2(),
                resultado.getDuracionSegundos(),
                resultado.getAlturaSaltoCm());
    }

    // Lunes de la semana ISO de la fecha.
    static LocalDate lunes(LocalDate fecha) {
        return fecha.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private static List<PlanAsignadoDia> diasHasta(PlanAsignado plan, LocalDate hoy) {
        return plan.getSemanas().stream()
                .flatMap(semana -> semana.getDias().stream())
                .filter(dia -> !dia.getFechaActual().isAfter(hoy))
                .toList();
    }

    // Acumulador de una semana (o del plan entero).
    private static final class Semana {

        private int planificadas;
        private int hechas;
        private double volumen;

        void contar(boolean hecha) {
            planificadas++;
            if (hecha) {
                hechas++;
            }
        }

        Double porcentaje() {
            return planificadas == 0 ? null : hechas * 100.0 / planificadas;
        }
    }
}
