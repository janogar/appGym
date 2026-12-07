package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.entrenamiento.app_entrenamiento.model.TipoCarga;

// Texto de la serie que guarda el clip (T139, decisión 158). Los mismos ejemplos
// que MigracionClipsV35Test, para que el relleno SQL y Java coincidan.
class ClipTecnicaServiceTextoSerieTest {

    @Test
    void volumenPorRepeticionesTiempoOAlMaximo() {
        assertThat(texto(TipoCarga.SIN_CARGA, 1, null, null, false, null, null)).isEqualTo("1 rep");
        assertThat(texto(TipoCarga.SIN_CARGA, 5, null, null, false, null, null)).isEqualTo("5 reps");
        assertThat(texto(TipoCarga.SIN_CARGA, null, null, 30, false, null, null)).isEqualTo("30 s");
        assertThat(texto(TipoCarga.SIN_CARGA, null, null, 90, false, null, null)).isEqualTo("1 min 30 s");
        assertThat(texto(TipoCarga.SIN_CARGA, null, null, 120, false, null, null)).isEqualTo("2 min");
    }

    @Test
    void cargaPorKilosOPorcentaje() {
        assertThat(texto(TipoCarga.PORCENTAJE_RM, 5, null, null, false, 80.0, null)).isEqualTo("5 reps · 80 %");
        assertThat(texto(TipoCarga.KILOS_FIJOS, 5, 3, null, false, null, 82.5)).isEqualTo("5+3 reps · 82,5 kg");
        assertThat(texto(TipoCarga.PORCENTAJE_RM, null, null, null, true, 75.0, null))
                .isEqualTo("máx. reps · 75 %");
        assertThat(texto(TipoCarga.PORCENTAJE_RM, 3, null, null, false, 72.25, null)).isEqualTo("3 reps · 72,25 %");
    }

    private static String texto(
            TipoCarga tipo, Integer reps, Integer reps2, Integer segundos, boolean alMaximo, Double pct,
            Double kilos) {
        return ClipTecnicaService.textoSerie(tipo, reps, reps2, segundos, alMaximo, pct, kilos);
    }
}
