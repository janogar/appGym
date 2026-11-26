package com.entrenamiento.app_entrenamiento.service.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.entrenamiento.app_entrenamiento.dto.DiaDetalleResponse;
import com.entrenamiento.app_entrenamiento.model.BloqueCarga;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.EjercicioEntrenamiento;
import com.entrenamiento.app_entrenamiento.model.Entrenamiento;
import com.entrenamiento.app_entrenamiento.model.RegistroRM;

class DiaMapperTest {

    private final Ejercicio sentadilla = new Ejercicio(1, "Sentadilla", "P");
    private final Ejercicio saltos = new Ejercicio(2, "Saltos", "PLIO");

    private static BloqueCarga bloque(int numero, double porcentaje, int... repeticiones) {
        BloqueCarga bloque = new BloqueCarga(numero, porcentaje);
        for (int reps : repeticiones) {
            bloque.agregarRepeticiones(reps);
        }
        return bloque;
    }

    private static RegistroRM rm(int id, Ejercicio ejercicio, double peso, LocalDate fecha) {
        RegistroRM registro = new RegistroRM(ejercicio, peso, fecha);
        ReflectionTestUtils.setField(registro, "id", id);
        return registro;
    }

    // ---------- kilos ----------

    @Test
    void sinRmLosKilosSonNull() {
        assertThat(DiaMapper.kilos(sentadilla, bloque(1, 0.8, 5), null)).isNull();
    }

    @Test
    void unTipoDistintoDePNoLlevaKilosAunqueHayaRm() {
        assertThat(DiaMapper.kilos(saltos, bloque(1, 0.8, 5), 100.0)).isNull();
    }

    @Test
    void unaSeriePorTiempoNoLlevaKilos() {
        BloqueCarga porTiempo = new BloqueCarga(1, 0.8);
        porTiempo.setUsaSegundos(true);
        porTiempo.agregarSegundos(30);

        assertThat(DiaMapper.kilos(sentadilla, porTiempo, 100.0)).isNull();
    }

    @Test
    void unBloqueSinPorcentajeNoLlevaKilos() {
        assertThat(DiaMapper.kilos(sentadilla, bloque(1, 0, 5), 100.0)).isNull();
    }

    @Test
    void redondeaAlMedioKiloYLosPuntoVeinticincoYSetentaYCincoSuben() {
        assertThat(DiaMapper.kilos(sentadilla, bloque(1, 0.5, 5), 100.5)).isEqualTo(50.5);
        assertThat(DiaMapper.kilos(sentadilla, bloque(1, 0.5, 5), 101.5)).isEqualTo(51.0);
        assertThat(DiaMapper.kilos(sentadilla, bloque(1, 0.8, 5), 100.0)).isEqualTo(80.0);
    }

    // ---------- RM vigente ----------

    @Test
    void conLaMismaFechaGanaElRmDeIdMayor() {
        LocalDate fecha = LocalDate.of(2026, 11, 1);
        Map<Integer, Double> rms = DiaMapper.rmVigentePorEjercicio(List.of(
                rm(7, sentadilla, 120, fecha),
                rm(5, sentadilla, 100, fecha)));

        assertThat(rms).containsEntry(1, 120.0);
    }

    @Test
    void unaFechaMasRecienteLeGanaAUnIdMayor() {
        Map<Integer, Double> rms = DiaMapper.rmVigentePorEjercicio(List.of(
                rm(9, sentadilla, 100, LocalDate.of(2026, 10, 1)),
                rm(3, sentadilla, 110, LocalDate.of(2026, 11, 1)),
                rm(4, saltos, 50, LocalDate.of(2026, 9, 1))));

        assertThat(rms).containsEntry(1, 110.0).containsEntry(2, 50.0);
    }

    // ---------- detalle ----------

    @Test
    void elDetalleCuentaSeriesYMarcaLasCompletadas() {
        EjercicioEntrenamiento delDia = new EjercicioEntrenamiento(sentadilla);
        ReflectionTestUtils.setField(delDia, "id", 40);
        delDia.agregarBloque(bloque(1, 0.8, 5, 5));
        BloqueCarga combinado = new BloqueCarga(2, 0.5);
        combinado.setRepeticionesCombinadas(true);
        combinado.agregarRepeticionCombinada(3, 2);
        delDia.agregarBloque(combinado);

        Entrenamiento dia = new Entrenamiento(1, "Fuerza");
        dia.agregarEjercicio(delDia);

        DiaDetalleResponse detalle = DiaMapper.aDetalle(
                dia,
                Map.of(1, 100.0),
                (ejercicioDelDia, numeroBloque, numeroSerie) -> numeroBloque == 1 && numeroSerie == 2);

        assertThat(detalle.seriesTotales()).isEqualTo(3);
        assertThat(detalle.seriesCompletadas()).isEqualTo(1);
        var bloques = detalle.ejercicios().get(0).bloques();
        assertThat(bloques.get(0).modo()).isEqualTo("REPETICIONES");
        assertThat(bloques.get(0).series().get(0).completada()).isFalse();
        assertThat(bloques.get(0).series().get(1).completada()).isTrue();
        assertThat(bloques.get(0).series().get(1).kilos()).isEqualTo(80.0);
        assertThat(bloques.get(1).modo()).isEqualTo("COMBINADAS");
        assertThat(bloques.get(1).series().get(0).repeticionesParte2()).isEqualTo(2);
        assertThat(bloques.get(1).series().get(0).kilos()).isEqualTo(50.0);
    }
}
