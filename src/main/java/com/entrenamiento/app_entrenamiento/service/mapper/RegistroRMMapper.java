package com.entrenamiento.app_entrenamiento.service.mapper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.entrenamiento.app_entrenamiento.dto.RMEjercicioResponse;
import com.entrenamiento.app_entrenamiento.dto.RegistroRMResponse;
import com.entrenamiento.app_entrenamiento.model.RegistroRM;

// Mapeo manual RegistroRM -> DTO (decisión 39). Solo lo usan los services.
public final class RegistroRMMapper {

    // RM vigente: fecha más reciente, desempate por id (decisión 28).
    // El mayor según este orden es el vigente.
    public static final Comparator<RegistroRM> VIGENCIA = Comparator
            .comparing(RegistroRM::getFecha)
            .thenComparing(RegistroRM::getId);

    private RegistroRMMapper() {
    }

    public static RegistroRMResponse aResponse(RegistroRM registro) {
        return new RegistroRMResponse(
                registro.getId(),
                registro.getEjercicio().getId(),
                registro.getEjercicio().getNombre(),
                registro.getPeso(),
                registro.getFecha());
    }

    // Una entrada por ejercicio, ordenadas por nombre. El historial va del
    // más reciente al más viejo y el vigente es el primero.
    public static List<RMEjercicioResponse> aListaPorEjercicio(List<RegistroRM> registros) {
        Map<Integer, List<RegistroRM>> porEjercicio = new LinkedHashMap<>();
        registros.stream()
                .sorted(VIGENCIA.reversed())
                .forEach(r -> porEjercicio
                        .computeIfAbsent(r.getEjercicio().getId(), k -> new ArrayList<>())
                        .add(r));

        return porEjercicio.values().stream()
                .map(RegistroRMMapper::aRMEjercicio)
                .sorted(Comparator.comparing(RMEjercicioResponse::ejercicioNombre,
                        String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static RMEjercicioResponse aRMEjercicio(List<RegistroRM> historial) {
        RegistroRM vigente = historial.get(0);
        List<RMEjercicioResponse.Item> items = historial.stream()
                .map(RegistroRMMapper::aItem)
                .toList();
        return new RMEjercicioResponse(
                vigente.getEjercicio().getId(),
                vigente.getEjercicio().getNombre(),
                items.get(0),
                items);
    }

    private static RMEjercicioResponse.Item aItem(RegistroRM registro) {
        return new RMEjercicioResponse.Item(registro.getId(), registro.getPeso(), registro.getFecha());
    }
}
