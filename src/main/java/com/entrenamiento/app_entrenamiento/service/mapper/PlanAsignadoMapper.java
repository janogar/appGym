package com.entrenamiento.app_entrenamiento.service.mapper;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.entrenamiento.app_entrenamiento.dto.ComentarioDiaResponse;
import com.entrenamiento.app_entrenamiento.dto.EstadoDiaResponse;
import com.entrenamiento.app_entrenamiento.dto.PlanAsignadoListaResponse;
import com.entrenamiento.app_entrenamiento.dto.PlanAsignadoResponse;
import com.entrenamiento.app_entrenamiento.dto.PlanAsignadoResumenResponse;
import com.entrenamiento.app_entrenamiento.dto.ResultadoCircuitoResponse;
import com.entrenamiento.app_entrenamiento.dto.ResultadoPlanResponse;
import com.entrenamiento.app_entrenamiento.dto.SensacionDiaResponse;
import com.entrenamiento.app_entrenamiento.model.ComentarioDia;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.EstadoDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoEjercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSemana;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSerie;
import com.entrenamiento.app_entrenamiento.model.RegistroRM;
import com.entrenamiento.app_entrenamiento.model.ResultadoCircuito;
import com.entrenamiento.app_entrenamiento.model.ResultadoSeriePlan;
import com.entrenamiento.app_entrenamiento.model.SensacionDia;
import com.entrenamiento.app_entrenamiento.model.TipoCarga;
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

    // Plan completo con los kilos de cada serie y su resultado. registros son
    // los RM del jugador; resultados, los de las series del plan (T30);
    // resultadosCircuito, los de los circuitos del plan (T129); comentarios,
    // los de sus días (T32); estados, los de sus días (T86); sensaciones, las de sus días (T149); hoy sale del
    // Clock de app.zona-horaria.
    public static PlanAsignadoResponse aResponse(
            PlanAsignado plan,
            List<RegistroRM> registros,
            List<ResultadoSeriePlan> resultados,
            List<ResultadoCircuito> resultadosCircuito,
            List<ComentarioDia> comentarios,
            List<EstadoDia> estados,
            List<SensacionDia> sensaciones,
            LocalDate hoy) {

        Map<Integer, List<RegistroRM>> rmPorEjercicio = new HashMap<>();
        for (RegistroRM registro : registros) {
            rmPorEjercicio.computeIfAbsent(registro.getEjercicio().getId(), id -> new ArrayList<>())
                    .add(registro);
        }
        Map<Integer, ResultadoSeriePlan> resultadoPorSerie = new HashMap<>();
        for (ResultadoSeriePlan resultado : resultados) {
            resultadoPorSerie.put(resultado.getSerie().getId(), resultado);
        }
        Map<Integer, ResultadoCircuito> resultadoPorCircuito = new HashMap<>();
        for (ResultadoCircuito resultado : resultadosCircuito) {
            resultadoPorCircuito.put(resultado.getEjercicioDia().getId(), resultado);
        }
        Map<Integer, ComentarioDia> comentarioPorDia = new HashMap<>();
        for (ComentarioDia comentario : comentarios) {
            comentarioPorDia.put(comentario.getDia().getId(), comentario);
        }
        Map<Integer, EstadoDia> estadoPorDia = new HashMap<>();
        for (EstadoDia estado : estados) {
            estadoPorDia.put(estado.getDia().getId(), estado);
        }
        Map<Integer, SensacionDia> sensacionPorDia = new HashMap<>();
        for (SensacionDia sensacion : sensaciones) {
            sensacionPorDia.put(sensacion.getDia().getId(), sensacion);
        }
        return new PlanAsignadoResponse(
                plan.getId(),
                plan.getJugador().getId(),
                plan.getPlantillaId(),
                plan.getNombre(),
                plan.getFechaInicio(),
                plan.isActivo(),
                plan.getAsignadoEn(),
                plan.getSemanas().stream()
                        .map(semana -> semana(
                                semana, rmPorEjercicio, resultadoPorSerie, resultadoPorCircuito,
                                comentarioPorDia, estadoPorDia, sensacionPorDia, hoy))
                        .toList());
    }

    // Resultado de una serie (T30). rmActualizado: si esta carga subió el RM.
    public static ResultadoPlanResponse aResultado(ResultadoSeriePlan resultado, boolean rmActualizado) {
        return new ResultadoPlanResponse(
                resultado.getId(),
                resultado.getSerie().getId(),
                resultado.getEjercicio().getId(),
                resultado.getFecha(),
                resultado.getRegistradoEn(),
                resultado.getPeso(),
                resultado.getRepeticiones(),
                resultado.getRepeticionesParte2(),
                resultado.getDuracionSegundos(),
                resultado.getAlturaSaltoCm(),
                resultado.getRpe(),
                rmActualizado);
    }

    // Resultado de un circuito (T129, decisión 154).
    public static ResultadoCircuitoResponse aResultadoCircuito(ResultadoCircuito resultado) {
        return new ResultadoCircuitoResponse(
                resultado.getId(),
                resultado.getEjercicioDia().getId(),
                resultado.getFecha(),
                resultado.getRegistradoEn(),
                resultado.getVueltasCompletadas(),
                resultado.getDuracionSegundos(),
                resultado.getTiemposVueltas());
    }

    // Comentario de un día (T32).
    public static ComentarioDiaResponse aComentario(ComentarioDia comentario) {
        return new ComentarioDiaResponse(
                comentario.getId(),
                comentario.getDia().getId(),
                comentario.getTexto(),
                comentario.getCreadoEn(),
                comentario.getEditadoEn(),
                comentario.getLeidoEn());
    }

    // Estado previo de un día (T86).
    public static EstadoDiaResponse aEstado(EstadoDia estado) {
        return new EstadoDiaResponse(
                estado.getId(),
                estado.getDia().getId(),
                estado.getSueno(),
                estado.getFatiga(),
                estado.getDolor(),
                estado.getCreadoEn(),
                estado.getEditadoEn());
    }

    // Sensación al terminar un día (T149).
    public static SensacionDiaResponse aSensacion(SensacionDia sensacion) {
        return new SensacionDiaResponse(
                sensacion.getId(),
                sensacion.getDia().getId(),
                sensacion.getCansancio(),
                sensacion.getEsfuerzo(),
                sensacion.getDolor(),
                sensacion.getZonas(),
                sensacion.getCreadoEn(),
                sensacion.getEditadoEn(),
                sensacion.getLeidoEn());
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
            PlanAsignadoSemana semana,
            Map<Integer, List<RegistroRM>> rmPorEjercicio,
            Map<Integer, ResultadoSeriePlan> resultadoPorSerie,
            Map<Integer, ResultadoCircuito> resultadoPorCircuito,
            Map<Integer, ComentarioDia> comentarioPorDia,
            Map<Integer, EstadoDia> estadoPorDia,
            Map<Integer, SensacionDia> sensacionPorDia,
            LocalDate hoy) {

        return new PlanAsignadoResponse.Semana(
                semana.getId(),
                semana.getNumero(),
                semana.getDias().stream()
                        .map(dia -> dia(
                                dia,
                                rmPorEjercicio,
                                resultadoPorSerie,
                                resultadoPorCircuito,
                                comentarioPorDia.get(dia.getId()),
                                estadoPorDia.get(dia.getId()),
                                sensacionPorDia.get(dia.getId()),
                                hoy))
                        .toList());
    }

    private static PlanAsignadoResponse.Dia dia(
            PlanAsignadoDia dia,
            Map<Integer, List<RegistroRM>> rmPorEjercicio,
            Map<Integer, ResultadoSeriePlan> resultadoPorSerie,
            Map<Integer, ResultadoCircuito> resultadoPorCircuito,
            ComentarioDia comentario,
            EstadoDia estado,
            SensacionDia sensacion,
            LocalDate hoy) {

        List<PlanAsignadoResponse.Ejercicio> ejercicios = new ArrayList<>(dia.getEjercicios().size());
        boolean enCircuitoHecho = false;
        for (PlanAsignadoEjercicio delDia : dia.getEjercicios()) {
            if (!delDia.isCombinadoConAnterior()) {
                enCircuitoHecho = delDia.isCircuito() && resultadoPorCircuito.containsKey(delDia.getId());
            }
            ResultadoCircuito rc = delDia.isCircuito() ? resultadoPorCircuito.get(delDia.getId()) : null;
            ejercicios.add(ejercicio(
                    delDia, dia.getFechaActual(), rmPorEjercicio, resultadoPorSerie, rc, enCircuitoHecho, hoy));
        }

        return new PlanAsignadoResponse.Dia(
                dia.getId(),
                dia.getNumero(),
                dia.getNombre(),
                dia.getFechaOriginal(),
                dia.getFechaActual(),
                dia.isMovidoPorEntrenador(),
                dia.getTerminadoEn(),
                ejercicios,
                comentario == null
                        ? null
                        : new PlanAsignadoResponse.Comentario(
                                comentario.getId(),
                                comentario.getTexto(),
                                comentario.getCreadoEn(),
                                comentario.getEditadoEn()),
                estado == null
                        ? null
                        : new PlanAsignadoResponse.EstadoDia(
                                estado.getId(),
                                estado.getSueno(),
                                estado.getFatiga(),
                                estado.getDolor(),
                                estado.getCreadoEn(),
                                estado.getEditadoEn()),
                sensacion == null
                        ? null
                        : new PlanAsignadoResponse.SensacionDia(
                                sensacion.getId(),
                                sensacion.getCansancio(),
                                sensacion.getEsfuerzo(),
                                sensacion.getDolor(),
                                sensacion.getZonas(),
                                sensacion.getCreadoEn(),
                                sensacion.getEditadoEn(),
                                sensacion.getLeidoEn()));
    }

    private static PlanAsignadoResponse.Ejercicio ejercicio(
            PlanAsignadoEjercicio delDia,
            LocalDate fechaDia,
            Map<Integer, List<RegistroRM>> rmPorEjercicio,
            Map<Integer, ResultadoSeriePlan> resultadoPorSerie,
            ResultadoCircuito resultadoCircuito,
            boolean enCircuitoHecho,
            LocalDate hoy) {

        return new PlanAsignadoResponse.Ejercicio(
                delDia.getId(),
                delDia.getOrden(),
                delDia.getEjercicio().getId(),
                delDia.getEjercicio().getNombre(),
                delDia.getEjercicio().getVideo(),
                delDia.getObservacion(),
                delDia.isCombinadoConAnterior(),
                delDia.isCircuito(),
                delDia.getVueltas(),
                resultadoCircuito == null ? null : resultadoCircuito(resultadoCircuito),
                delDia.getSeries().stream()
                        .map(serie -> serie(
                                serie, fechaDia, rmPorEjercicio, resultadoPorSerie.get(serie.getId()),
                                enCircuitoHecho, hoy))
                        .toList());
    }

    private static PlanAsignadoResponse.Serie serie(
            PlanAsignadoSerie serie,
            LocalDate fechaDia,
            Map<Integer, List<RegistroRM>> rmPorEjercicio,
            ResultadoSeriePlan resultado,
            boolean enCircuitoHecho,
            LocalDate hoy) {

        Double kilos;
        boolean kilosEstimados = false;
        if (serie.getTipoCarga() == TipoCarga.PORCENTAJE_RM && serie.getEjercicioBase() != null) {
            Ejercicio base = serie.getEjercicioBase();
            Double rmPropio = rmSegunFecha(rmPorEjercicio.get(base.getId()), fechaDia, hoy);
            if (rmPropio != null) {
                kilos = kilos(serie, rmPropio);
            } else if (base.getRmEstimadoDe() != null && base.getRmEstimadoPorcentaje() != null) {
                Double rmOrigen = rmSegunFecha(rmPorEjercicio.get(base.getRmEstimadoDe().getId()), fechaDia, hoy);
                if (rmOrigen != null) {
                    kilos = kilos(serie, rmOrigen * base.getRmEstimadoPorcentaje() / 100.0);
                    kilosEstimados = true;
                } else {
                    kilos = null;
                }
            } else {
                kilos = null;
            }
        } else {
            kilos = kilos(serie, null);
        }
        return new PlanAsignadoResponse.Serie(
                serie.getId(),
                serie.getOrden(),
                serie.getTipoCarga(),
                serie.getRepeticiones(),
                serie.getRepeticionesParte2(),
                serie.getSegundos(),
                serie.isAlMaximo(),
                serie.getPorcentajeRm(),
                serie.getEjercicioBase() == null ? null : serie.getEjercicioBase().getId(),
                serie.getEjercicioBase() == null ? null : serie.getEjercicioBase().getNombre(),
                kilos,
                kilosEstimados,
                resultado != null || enCircuitoHecho,
                resultado == null ? null : resultado(resultado));
    }

    private static PlanAsignadoResponse.Resultado resultado(ResultadoSeriePlan resultado) {
        return new PlanAsignadoResponse.Resultado(
                resultado.getId(),
                resultado.getFecha(),
                resultado.getRegistradoEn(),
                resultado.getPeso(),
                resultado.getRepeticiones(),
                resultado.getRepeticionesParte2(),
                resultado.getDuracionSegundos(),
                resultado.getAlturaSaltoCm(),
                resultado.getRpe());
    }

    private static PlanAsignadoResponse.ResultadoCircuito resultadoCircuito(ResultadoCircuito resultado) {
        return new PlanAsignadoResponse.ResultadoCircuito(
                resultado.getId(),
                resultado.getFecha(),
                resultado.getRegistradoEn(),
                resultado.getVueltasCompletadas(),
                resultado.getDuracionSegundos(),
                resultado.getTiemposVueltas());
    }
}
