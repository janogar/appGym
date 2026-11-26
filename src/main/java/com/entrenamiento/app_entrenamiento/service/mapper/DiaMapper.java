package com.entrenamiento.app_entrenamiento.service.mapper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.entrenamiento.app_entrenamiento.dto.BloqueResponse;
import com.entrenamiento.app_entrenamiento.dto.DiaDetalleResponse;
import com.entrenamiento.app_entrenamiento.dto.DiaResumenResponse;
import com.entrenamiento.app_entrenamiento.dto.EjercicioDelDiaResponse;
import com.entrenamiento.app_entrenamiento.dto.SerieResponse;
import com.entrenamiento.app_entrenamiento.model.BloqueCarga;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.EjercicioEntrenamiento;
import com.entrenamiento.app_entrenamiento.model.Entrenamiento;
import com.entrenamiento.app_entrenamiento.model.RegistroRM;
import com.entrenamiento.app_entrenamiento.util.CalculadoraEntrenamiento;

// Mapeo manual del día del plan -> DTO (decisión 39). Solo lo usan los services.
public final class DiaMapper {

    // Indica si el jugador ya registró esa serie.
    @FunctionalInterface
    public interface SerieCompletada {
        boolean es(int ejercicioEntrenamientoId, int numeroBloque, int numeroSerie);
    }

    private static final Comparator<RegistroRM> VIGENCIA = Comparator
            .comparing(RegistroRM::getFecha)
            .thenComparing(RegistroRM::getId);

    private DiaMapper() {
    }

    // RM vigente por id de ejercicio: fecha más reciente, desempate por id (decisión 28).
    public static Map<Integer, Double> rmVigentePorEjercicio(List<RegistroRM> registros) {
        Map<Integer, RegistroRM> vigentes = new HashMap<>();
        for (RegistroRM registro : registros) {
            vigentes.merge(
                    registro.getEjercicio().getId(),
                    registro,
                    (actual, nuevo) -> VIGENCIA.compare(nuevo, actual) > 0 ? nuevo : actual);
        }
        Map<Integer, Double> rms = new HashMap<>();
        vigentes.forEach((ejercicioId, registro) -> rms.put(ejercicioId, registro.getPeso()));
        return rms;
    }

    // Kilos de una serie del bloque con el redondeo de la decisión 30.
    // null si el ejercicio no es de tipo P, el bloque es por tiempo,
    // no tiene porcentaje o falta el RM.
    public static Double kilos(Ejercicio ejercicio, BloqueCarga bloque, Double rm) {
        if (!"P".equalsIgnoreCase(ejercicio.getTipo())
                || bloque.isUsaSegundos()
                || bloque.getPorcentajeRM() <= 0
                || rm == null) {
            return null;
        }
        return CalculadoraEntrenamiento.redondearPeso(
                CalculadoraEntrenamiento.calcularPeso(rm, bloque.getPorcentajeRM()));
    }

    public static DiaResumenResponse aResumen(Entrenamiento entrenamiento) {
        return new DiaResumenResponse(
                entrenamiento.getDia(),
                entrenamiento.getNombre(),
                entrenamiento.getEjercicios().size());
    }

    public static DiaDetalleResponse aDetalle(
            Entrenamiento entrenamiento,
            Map<Integer, Double> rmPorEjercicio,
            SerieCompletada completada) {

        List<EjercicioDelDiaResponse> ejercicios = new ArrayList<>();
        int totales = 0;
        int completadas = 0;

        for (EjercicioEntrenamiento ejercicioDelDia : entrenamiento.getEjercicios()) {
            Ejercicio ejercicio = ejercicioDelDia.getEjercicio();
            Double rm = rmPorEjercicio.get(ejercicio.getId());
            List<BloqueResponse> bloques = new ArrayList<>();

            for (BloqueCarga bloque : ejercicioDelDia.getBloques()) {
                Double kilos = kilos(ejercicio, bloque, rm);
                List<SerieResponse> series = new ArrayList<>();
                int cantidad = bloque.isUsaSegundos()
                        ? bloque.getSegundos().size()
                        : bloque.getRepeticiones().size();

                for (int i = 0; i < cantidad; i++) {
                    int numero = i + 1;
                    boolean hecha = completada.es(ejercicioDelDia.getId(), bloque.getNumeroBloque(), numero);
                    series.add(serie(bloque, i, numero, kilos, hecha));
                    totales++;
                    if (hecha) {
                        completadas++;
                    }
                }

                bloques.add(new BloqueResponse(
                        bloque.getNumeroBloque(),
                        modo(bloque),
                        bloque.getPorcentajeRM(),
                        series));
            }

            ejercicios.add(new EjercicioDelDiaResponse(
                    ejercicioDelDia.getId(),
                    EjercicioMapper.aResponse(ejercicio),
                    ejercicioDelDia.getObservacion(),
                    bloques));
        }

        return new DiaDetalleResponse(
                entrenamiento.getDia(),
                entrenamiento.getNombre(),
                ejercicios,
                completadas,
                totales);
    }

    private static SerieResponse serie(BloqueCarga bloque, int indice, int numero, Double kilos, boolean hecha) {
        if (bloque.isUsaSegundos()) {
            return new SerieResponse(numero, null, null, bloque.getSegundos().get(indice), null, hecha);
        }
        Integer parte2 = bloque.isRepeticionesCombinadas()
                ? bloque.getRepeticionesParte2().get(indice)
                : null;
        return new SerieResponse(numero, bloque.getRepeticiones().get(indice), parte2, null, kilos, hecha);
    }

    private static String modo(BloqueCarga bloque) {
        if (bloque.isUsaSegundos()) {
            return "SEGUNDOS";
        }
        return bloque.isRepeticionesCombinadas() ? "COMBINADAS" : "REPETICIONES";
    }
}
