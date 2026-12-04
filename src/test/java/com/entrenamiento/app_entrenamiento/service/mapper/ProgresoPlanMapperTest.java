package com.entrenamiento.app_entrenamiento.service.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.entrenamiento.app_entrenamiento.dto.HistorialEjercicioPlanResponse;
import com.entrenamiento.app_entrenamiento.dto.ProgresoPlanResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoEjercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSemana;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSerie;
import com.entrenamiento.app_entrenamiento.model.ResultadoCircuito;
import com.entrenamiento.app_entrenamiento.model.ResultadoSeriePlan;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoCarga;
import com.entrenamiento.app_entrenamiento.model.Usuario;

// Cumplimiento y volumen por semana ISO (decisiones 33, 34 y 76) y peso máximo
// por ejercicio (35), sin base.
class ProgresoPlanMapperTest {

    // Miércoles. El domingo 13 cierra la semana ISO del lunes 7; el lunes 14
    // abre la de hoy.
    private static final LocalDate HOY = LocalDate.of(2026, 12, 16);
    private static final LocalDate DOMINGO = LocalDate.of(2026, 12, 13);
    private static final LocalDate LUNES = LocalDate.of(2026, 12, 14);

    private Usuario jugador;
    private Ejercicio sentadilla;
    private PlanAsignado plan;
    private int siguienteId;

    // Domingo: una serie con kilos fijos y una SIN_CARGA. Lunes: dos series
    // en %. Viernes (futuro): una serie.
    private PlanAsignadoSerie domingoKilos;
    private PlanAsignadoSerie domingoSinCarga;
    private PlanAsignadoSerie lunesHecha;
    private PlanAsignadoSerie futura;

    @BeforeEach
    void preparar() {
        jugador = new Usuario("J", "j@test", "hash", Rol.JUGADOR, true);
        ReflectionTestUtils.setField(jugador, "id", 20);
        sentadilla = new Ejercicio(10, "Sentadilla", "P");
        plan = new PlanAsignado();
        ReflectionTestUtils.setField(plan, "id", 5);
        ReflectionTestUtils.setField(plan, "jugador", jugador);
        PlanAsignadoSemana semana1 = plan.agregarSemana(1);
        PlanAsignadoSemana semana2 = plan.agregarSemana(2);

        PlanAsignadoEjercicio domingo = semana1.agregarDia(7, null, DOMINGO).agregarEjercicio(sentadilla, 1, null);
        domingoKilos = conId(domingo.agregarSerie(1, TipoCarga.KILOS_FIJOS, 5, null, null, null, 50.0, null));
        domingoSinCarga = conId(domingo.agregarSerie(2, TipoCarga.SIN_CARGA, null, null, 30, null, null, null));
        PlanAsignadoEjercicio lunes = semana2.agregarDia(1, null, LUNES).agregarEjercicio(sentadilla, 1, null);
        lunesHecha = conId(lunes.agregarSerie(1, TipoCarga.PORCENTAJE_RM, 3, null, null, 80.0, null, sentadilla));
        conId(lunes.agregarSerie(2, TipoCarga.PORCENTAJE_RM, 3, null, null, 80.0, null, sentadilla));
        PlanAsignadoEjercicio viernes = semana2.agregarDia(5, null, HOY.plusDays(2))
                .agregarEjercicio(sentadilla, 1, null);
        futura = conId(viernes.agregarSerie(1, TipoCarga.KILOS_FIJOS, 5, null, null, null, 50.0, null));
    }

    private PlanAsignadoSerie conId(PlanAsignadoSerie serie) {
        ReflectionTestUtils.setField(serie, "id", ++siguienteId);
        return serie;
    }

    private ResultadoSeriePlan resultado(PlanAsignadoSerie serie, LocalDate fecha, double peso, int repeticiones) {
        ResultadoSeriePlan resultado = new ResultadoSeriePlan(serie, jugador, sentadilla, fecha, Instant.now());
        ReflectionTestUtils.setField(resultado, "id", 100 + ++siguienteId);
        resultado.cargar(peso, repeticiones, null, null, null);
        return resultado;
    }

    // Progreso del plan

    @Test
    void elVolumenVaALaSemanaIsoDeLaFechaDelResultadoSinLasSeriesSinCarga() {
        ProgresoPlanResponse progreso = ProgresoPlanMapper.aProgreso(plan, List.of(
                resultado(domingoKilos, DOMINGO, 50, 5),
                resultado(domingoSinCarga, DOMINGO, 10, 3),
                resultado(lunesHecha, LUNES, 80, 3)), List.of(), HOY);

        assertThat(progreso.semanas()).extracting(ProgresoPlanResponse.Semana::inicio)
                .containsExactly(LocalDate.of(2026, 12, 7), LUNES);
        assertThat(progreso.semanas()).extracting(ProgresoPlanResponse.Semana::fin)
                .containsExactly(DOMINGO, LocalDate.of(2026, 12, 20));
        assertThat(progreso.semanas()).extracting(ProgresoPlanResponse.Semana::volumen)
                .containsExactly(250.0, 240.0);
    }

    @Test
    void elCumplimientoCuentaLasSinCargaYSoloLosDiasHastaHoy() {
        ProgresoPlanResponse progreso = ProgresoPlanMapper.aProgreso(plan, List.of(
                resultado(domingoKilos, DOMINGO, 50, 5),
                resultado(domingoSinCarga, DOMINGO, 10, 3),
                resultado(lunesHecha, LUNES, 80, 3)), List.of(), HOY);

        assertThat(progreso.planId()).isEqualTo(5);
        assertThat(progreso.seriesPlanificadas()).isEqualTo(4);
        assertThat(progreso.seriesHechas()).isEqualTo(3);
        assertThat(progreso.porcentaje()).isEqualTo(75.0);
        ProgresoPlanResponse.Semana anterior = progreso.semanas().get(0);
        assertThat(anterior.seriesPlanificadas()).isEqualTo(2);
        assertThat(anterior.seriesHechas()).isEqualTo(2);
        assertThat(anterior.porcentaje()).isEqualTo(100.0);
        ProgresoPlanResponse.Semana actual = progreso.semanas().get(1);
        assertThat(actual.seriesPlanificadas()).isEqualTo(2);
        assertThat(actual.seriesHechas()).isEqualTo(1);
        assertThat(actual.porcentaje()).isEqualTo(50.0);
    }

    @Test
    void unaSemanaSinResultadosTieneVolumen0() {
        ProgresoPlanResponse progreso = ProgresoPlanMapper.aProgreso(plan, List.of(), List.of(), HOY);

        assertThat(progreso.seriesHechas()).isZero();
        assertThat(progreso.porcentaje()).isEqualTo(0.0);
        assertThat(progreso.semanas()).extracting(ProgresoPlanResponse.Semana::volumen).containsExactly(0.0, 0.0);
    }

    @Test
    void antesDelPrimerDiaNoHaySeriesPlanificadasYElPorcentajeEsNull() {
        ProgresoPlanResponse progreso = ProgresoPlanMapper.aProgreso(plan, List.of(), List.of(), DOMINGO.minusDays(1));

        assertThat(progreso.seriesPlanificadas()).isZero();
        assertThat(progreso.porcentaje()).isNull();
        assertThat(progreso.semanas()).isEmpty();
    }

    @Test
    void unDiaMovidoCuentaEnLaSemanaDeSuFechaActual() {
        futura.getEjercicioDia().getDia().mover(DOMINGO, true);

        ProgresoPlanResponse progreso = ProgresoPlanMapper.aProgreso(plan, List.of(), List.of(), HOY);

        assertThat(progreso.seriesPlanificadas()).isEqualTo(5);
        assertThat(progreso.semanas().get(0).seriesPlanificadas()).isEqualTo(3);
    }

    @Test
    void unCircuitoConResultadoCuentaEnCumplimientoSinSumarVolumen() {
        PlanAsignadoDia martes = plan.getSemanas().get(1).agregarDia(2, null, HOY);
        PlanAsignadoEjercicio c1 = martes.agregarEjercicio(sentadilla, 1, null);
        c1.configurarCircuito(true, 4);
        ReflectionTestUtils.setField(c1, "id", 301);
        c1.agregarSerie(1, TipoCarga.KILOS_FIJOS, 10, null, null, null, 40.0, null);
        PlanAsignadoEjercicio c2 = martes.agregarEjercicio(sentadilla, 2, null);
        c2.combinarConAnterior(true);
        ReflectionTestUtils.setField(c2, "id", 302);
        c2.agregarSerie(1, TipoCarga.KILOS_FIJOS, 10, null, null, null, 50.0, null);

        ResultadoCircuito rc = new ResultadoCircuito(c1, jugador, HOY, Instant.now());
        rc.cargar(4, 720, List.of(180, 180, 180, 180));

        ProgresoPlanResponse conCircuito = ProgresoPlanMapper.aProgreso(plan, List.of(), List.of(rc), HOY);
        assertThat(conCircuito.seriesPlanificadas()).isEqualTo(6);
        assertThat(conCircuito.seriesHechas()).isEqualTo(2);
        assertThat(conCircuito.semanas().get(1).seriesPlanificadas()).isEqualTo(4);
        assertThat(conCircuito.semanas().get(1).seriesHechas()).isEqualTo(2);
        assertThat(conCircuito.semanas().get(1).porcentaje()).isEqualTo(50.0);
        assertThat(conCircuito.semanas().get(1).volumen()).isEqualTo(0.0);

        ProgresoPlanResponse sinCircuito = ProgresoPlanMapper.aProgreso(plan, List.of(), List.of(), HOY);
        assertThat(sinCircuito.seriesHechas()).isZero();
    }

    // Historial de un ejercicio

    @Test
    void elHistorialLlevaElPesoMaximoYLosResultadosSinSerie() {
        ResultadoSeriePlan sinSerie = new ResultadoSeriePlan(null, jugador, sentadilla, DOMINGO, Instant.now());
        ReflectionTestUtils.setField(sinSerie, "id", 90);
        sinSerie.cargar(120, 1, null, null, null);
        ResultadoSeriePlan conSerie = resultado(lunesHecha, LUNES, 80, 3);

        HistorialEjercicioPlanResponse historial = ProgresoPlanMapper.aHistorial(sentadilla, List.of(conSerie, sinSerie));

        assertThat(historial.ejercicioId()).isEqualTo(10);
        assertThat(historial.ejercicioNombre()).isEqualTo("Sentadilla");
        assertThat(historial.cantidadSeries()).isEqualTo(2);
        assertThat(historial.pesoMaximo()).isEqualTo(120.0);
        assertThat(historial.resultados()).extracting(HistorialEjercicioPlanResponse.Resultado::serieId)
                .containsExactly(lunesHecha.getId(), null);
        assertThat(historial.resultados()).extracting(HistorialEjercicioPlanResponse.Resultado::planId)
                .containsExactly(5, null);
        assertThat(historial.resultados().get(0).fecha()).isEqualTo(LUNES);
        assertThat(historial.resultados().get(0).repeticiones()).isEqualTo(3);
    }

    @Test
    void sinResultadosElPesoMaximoEsNull() {
        HistorialEjercicioPlanResponse historial = ProgresoPlanMapper.aHistorial(sentadilla, List.of());

        assertThat(historial.cantidadSeries()).isZero();
        assertThat(historial.pesoMaximo()).isNull();
        assertThat(historial.resultados()).isEmpty();
    }
}
