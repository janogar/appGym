package com.entrenamiento.app_entrenamiento.dto;

import java.util.List;

import com.entrenamiento.app_entrenamiento.model.TipoCarga;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

// Cuerpo de POST /api/plantillas: la plantilla completa. Las semanas se
// numeran por su posición (1, 2, …); los días llevan su número de 1 a 7
// (decisión 22), sin repetir en la semana; ejercicios y series toman el orden
// de la lista. Las listas pueden estar vacías.
// Cada serie usa los campos de su tipo de carga: PORCENTAJE_RM {porcentaje,
// ejercicioBaseId?} (base null = el mismo ejercicio, decisión 27);
// KILOS_FIJOS {kilos}; SIN_CARGA ninguno. Repeticiones, segundos o alMaximo,
// uno solo (decisión 136); repeticionesParte2 solo con repeticiones.
public record CrearPlantillaRequest(
        @NotBlank String nombre,
        @NotNull @Valid List<Semana> semanas) {

    public record Semana(
            @NotNull @Valid List<Dia> dias) {
    }

    public record Dia(
            @NotNull @Min(1) @Max(7) Integer numero,
            String nombre,
            @NotNull @Valid List<Ejercicio> ejercicios) {
    }

    // combinadoConAnterior es opcional (null = false): true lo une al bloque
    // del ejercicio anterior del día (decisión 121). En el primero del día se
    // ignora. textoConfirmado es opcional (decisión 140): si el entrenador
    // eligió el ejercicio para un texto distinto, se guarda en su vocabulario.
    // circuito es opcional (null = false): true marca el inicio de un circuito
    // (decisión 153), con vueltas (>= 1 o null si son libres).
    public record Ejercicio(
            @NotNull Integer ejercicioId,
            String observacion,
            @NotNull @Valid List<Serie> series,
            Boolean combinadoConAnterior,
            String textoConfirmado,
            Boolean circuito,
            @Positive Integer vueltas) {

        public Ejercicio(Integer ejercicioId, String observacion, List<Serie> series) {
            this(ejercicioId, observacion, series, null, null, null, null);
        }

        public Ejercicio(Integer ejercicioId, String observacion, List<Serie> series, Boolean combinadoConAnterior) {
            this(ejercicioId, observacion, series, combinadoConAnterior, null, null, null);
        }

        public Ejercicio(
                Integer ejercicioId,
                String observacion,
                List<Serie> series,
                Boolean combinadoConAnterior,
                String textoConfirmado) {
            this(ejercicioId, observacion, series, combinadoConAnterior, textoConfirmado, null, null);
        }
    }

    // alMaximo es opcional (null = false): repeticiones máximas ("calidad",
    // decisión 136); en true no lleva repeticiones, parte 2 ni segundos.
    public record Serie(
            @NotNull TipoCarga tipoCarga,
            @Positive Integer repeticiones,
            @Positive Integer repeticionesParte2,
            @Positive Integer segundos,
            @DecimalMin(value = "0", inclusive = false) @DecimalMax("115") Double porcentaje,
            @Positive Double kilos,
            Integer ejercicioBaseId,
            Boolean alMaximo) {

        public Serie(
                TipoCarga tipoCarga,
                Integer repeticiones,
                Integer repeticionesParte2,
                Integer segundos,
                Double porcentaje,
                Double kilos,
                Integer ejercicioBaseId) {
            this(tipoCarga, repeticiones, repeticionesParte2, segundos, porcentaje, kilos, ejercicioBaseId, null);
        }
    }
}
