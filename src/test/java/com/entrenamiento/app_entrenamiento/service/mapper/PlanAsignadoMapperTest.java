package com.entrenamiento.app_entrenamiento.service.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.entrenamiento.app_entrenamiento.dto.PlanAsignadoResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.EstadoDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoEjercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSerie;
import com.entrenamiento.app_entrenamiento.model.RegistroRM;
import com.entrenamiento.app_entrenamiento.model.ResultadoCircuito;
import com.entrenamiento.app_entrenamiento.model.ResultadoSeriePlan;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.SensacionDia;
import com.entrenamiento.app_entrenamiento.model.TipoCarga;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.model.ZonaDolor;

// Kilos de cada serie según su tipo de carga, RM según la fecha del día
// (decisiones 28, 29 y 30) y serie hecha (33), sin base.
class PlanAsignadoMapperTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 15);

    private Ejercicio sentadilla;
    private Ejercicio prensa;
    private PlanAsignadoEjercicio delDia;

    @BeforeEach
    void preparar() {
        sentadilla = new Ejercicio(10, "Sentadilla", "P");
        prensa = new Ejercicio(11, "Prensa", "P");
        delDia = new PlanAsignado().agregarSemana(1).agregarDia(1, null, HOY).agregarEjercicio(sentadilla, 1, null);
    }

    private PlanAsignadoSerie enPorcentaje(double porcentaje) {
        return delDia.agregarSerie(1, TipoCarga.PORCENTAJE_RM, 5, null, null, porcentaje, null, sentadilla);
    }

    private static RegistroRM rm(int id, Ejercicio ejercicio, double peso, LocalDate fecha) {
        RegistroRM registro = new RegistroRM(ejercicio, peso, fecha);
        ReflectionTestUtils.setField(registro, "id", id);
        return registro;
    }

    // Kilos según el tipo de carga

    @Test
    void enPorcentajeSonElPorcentajeDelRm() {
        assertThat(PlanAsignadoMapper.kilos(enPorcentaje(75), 100.0)).isEqualTo(75.0);
    }

    @Test
    void enPorcentajeSeRedondeanAlMedioKiloYLosPuntoVeinticincoSuben() {
        assertThat(PlanAsignadoMapper.kilos(enPorcentaje(72.6), 100.0)).isEqualTo(72.5);
        assertThat(PlanAsignadoMapper.kilos(enPorcentaje(72.8), 100.0)).isEqualTo(73.0);
        assertThat(PlanAsignadoMapper.kilos(enPorcentaje(75), 105.0)).isEqualTo(79.0);
        assertThat(PlanAsignadoMapper.kilos(enPorcentaje(85), 95.0)).isEqualTo(81.0);
    }

    // 82,5 × 0,7 en double da 57,7499…; con el % entero da 57,75 y sube.
    @Test
    void elRedondeoNoPierdePrecisionConElPorcentaje() {
        assertThat(PlanAsignadoMapper.kilos(enPorcentaje(70), 82.5)).isEqualTo(58.0);
    }

    @Test
    void enPorcentajeSinRmSonNull() {
        assertThat(PlanAsignadoMapper.kilos(enPorcentaje(75), null)).isNull();
    }

    @Test
    void enKilosFijosSonLosKilosConOSinRm() {
        PlanAsignadoSerie serie = delDia.agregarSerie(1, TipoCarga.KILOS_FIJOS, 5, null, null, null, 42.5, null);

        assertThat(PlanAsignadoMapper.kilos(serie, null)).isEqualTo(42.5);
        assertThat(PlanAsignadoMapper.kilos(serie, 200.0)).isEqualTo(42.5);
    }

    @Test
    void sinCargaSonNull() {
        PlanAsignadoSerie serie = delDia.agregarSerie(1, TipoCarga.SIN_CARGA, null, null, 30, null, null, null);

        assertThat(PlanAsignadoMapper.kilos(serie, 100.0)).isNull();
    }

    @Test
    void alMaximoCalculaKilosYSeMapeaEnLaRespuesta() {
        PlanAsignado plan = delDia.getDia().getSemana().getPlan();
        ReflectionTestUtils.setField(plan, "jugador", new Usuario("J", "j@test", "x", Rol.JUGADOR, true));
        delDia.agregarSerie(1, TipoCarga.PORCENTAJE_RM, null, null, null, true, 75.0, null, sentadilla);

        PlanAsignadoResponse response = PlanAsignadoMapper.aResponse(
                plan,
                List.of(rm(1, sentadilla, 100, HOY)),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                HOY);
        PlanAsignadoResponse.Serie mapeada = response.semanas().get(0).dias().get(0).ejercicios().get(0).series().get(0);
        assertThat(mapeada.alMaximo()).isTrue();
        assertThat(mapeada.repeticiones()).isNull();
        assertThat(mapeada.kilos()).isEqualTo(75.0);
    }

    // RM según la fecha

    @Test
    void unDiaPasadoUsaElRmVigenteEnSuFechaYNoUnoPosterior() {
        List<RegistroRM> registros = List.of(
                rm(1, sentadilla, 100, LocalDate.of(2026, 12, 1)),
                rm(2, sentadilla, 120, LocalDate.of(2026, 12, 10)));

        assertThat(PlanAsignadoMapper.rmSegunFecha(registros, LocalDate.of(2026, 12, 5), HOY)).isEqualTo(100.0);
        assertThat(PlanAsignadoMapper.rmSegunFecha(registros, LocalDate.of(2026, 12, 10), HOY)).isEqualTo(120.0);
    }

    @Test
    void unDiaPasadoAnteriorATodosLosRmNoTieneRm() {
        List<RegistroRM> registros = List.of(rm(1, sentadilla, 100, LocalDate.of(2026, 12, 1)));

        assertThat(PlanAsignadoMapper.rmSegunFecha(registros, LocalDate.of(2026, 11, 30), HOY)).isNull();
    }

    @Test
    void hoyYUnDiaFuturoUsanElRmActual() {
        List<RegistroRM> registros = List.of(
                rm(1, sentadilla, 100, LocalDate.of(2026, 12, 1)),
                rm(2, sentadilla, 120, LocalDate.of(2026, 12, 14)));

        assertThat(PlanAsignadoMapper.rmSegunFecha(registros, HOY, HOY)).isEqualTo(120.0);
        assertThat(PlanAsignadoMapper.rmSegunFecha(registros, HOY.plusDays(20), HOY)).isEqualTo(120.0);
    }

    @Test
    void conDosRmDelMismoDiaGanaElDeIdMayor() {
        LocalDate fecha = LocalDate.of(2026, 12, 1);
        List<RegistroRM> registros = List.of(rm(7, sentadilla, 105, fecha), rm(5, sentadilla, 110, fecha));

        assertThat(PlanAsignadoMapper.rmSegunFecha(registros, LocalDate.of(2026, 12, 3), HOY)).isEqualTo(105.0);
        assertThat(PlanAsignadoMapper.rmSegunFecha(registros, HOY, HOY)).isEqualTo(105.0);
    }

    @Test
    void sinRegistrosNoHayRm() {
        assertThat(PlanAsignadoMapper.rmSegunFecha(null, HOY, HOY)).isNull();
        assertThat(PlanAsignadoMapper.rmSegunFecha(List.of(), HOY, HOY)).isNull();
    }

    // Plan completo

    @Test
    void elPlanCompletoLlevaLasFechasYLosKilosConElRmDelEjercicioBaseSegunLaFecha() {
        Usuario jugador = new Usuario("J", "j@test", "hash", Rol.JUGADOR, true);
        ReflectionTestUtils.setField(jugador, "id", 20);
        PlanAsignado plan = new PlanAsignado();
        ReflectionTestUtils.setField(plan, "id", 5);
        ReflectionTestUtils.setField(plan, "jugador", jugador);
        ReflectionTestUtils.setField(plan, "nombre", "Pretemporada");
        ReflectionTestUtils.setField(plan, "fechaInicio", LocalDate.of(2026, 12, 7));
        ReflectionTestUtils.setField(plan, "activo", true);
        ReflectionTestUtils.setField(plan, "asignadoEn", Instant.parse("2026-12-01T10:00:00Z"));

        // Día pasado (8/12) y día futuro (16/12), con la misma serie: 75 % de
        // la prensa como base de la sentadilla.
        sentadilla.setVideo("https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=10");
        for (LocalDate fecha : List.of(LocalDate.of(2026, 12, 8), LocalDate.of(2026, 12, 16))) {
            PlanAsignadoDia dia = plan.agregarSemana(1).agregarDia(2, "Fuerza", fecha);
            PlanAsignadoEjercicio ejercicio = dia.agregarEjercicio(sentadilla, 1, "Bajar lento");
            ejercicio.agregarSerie(1, TipoCarga.PORCENTAJE_RM, 8, null, null, 75.0, null, prensa);
            ejercicio.agregarSerie(2, TipoCarga.PORCENTAJE_RM, 3, null, null, 80.0, null, sentadilla);
            ejercicio.agregarSerie(3, TipoCarga.KILOS_FIJOS, 5, 3, null, null, 40.0, null);
            ejercicio.agregarSerie(4, TipoCarga.SIN_CARGA, null, null, 30, null, null, null);
        }
        List<RegistroRM> registros = List.of(
                rm(1, prensa, 100, LocalDate.of(2026, 12, 1)),
                rm(2, prensa, 120, LocalDate.of(2026, 12, 10)));

        PlanAsignadoResponse respuesta =
                PlanAsignadoMapper.aResponse(plan, registros, List.of(), List.of(), List.of(), List.of(), List.of(), HOY);

        assertThat(respuesta.id()).isEqualTo(5);
        assertThat(respuesta.jugadorId()).isEqualTo(20);
        assertThat(respuesta.plantillaId()).isNull();
        assertThat(respuesta.activo()).isTrue();
        PlanAsignadoResponse.Dia pasado = respuesta.semanas().get(0).dias().get(0);
        assertThat(pasado.fechaOriginal()).isEqualTo(LocalDate.of(2026, 12, 8));
        assertThat(pasado.fechaActual()).isEqualTo(LocalDate.of(2026, 12, 8));
        PlanAsignadoResponse.Ejercicio ejercicio = pasado.ejercicios().get(0);
        assertThat(ejercicio.ejercicioNombre()).isEqualTo("Sentadilla");
        assertThat(ejercicio.ejercicioVideo()).isEqualTo("https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=10");
        assertThat(ejercicio.observacion()).isEqualTo("Bajar lento");
        assertThat(ejercicio.series()).extracting(PlanAsignadoResponse.Serie::kilos)
                .containsExactly(75.0, null, 40.0, null);
        assertThat(ejercicio.series()).extracting(PlanAsignadoResponse.Serie::ejercicioBaseId)
                .containsExactly(11, 10, null, null);
        assertThat(ejercicio.series()).extracting(PlanAsignadoResponse.Serie::porcentaje)
                .containsExactly(75.0, 80.0, null, null);
        assertThat(ejercicio.series().get(2).repeticionesParte2()).isEqualTo(3);
        assertThat(ejercicio.series().get(3).segundos()).isEqualTo(30);

        PlanAsignadoResponse.Dia futuro = respuesta.semanas().get(1).dias().get(0);
        assertThat(futuro.ejercicios().get(0).series()).extracting(PlanAsignadoResponse.Serie::kilos)
                .containsExactly(90.0, null, 40.0, null);
    }

    // Serie hecha (decisión 33, T30)

    @Test
    void unaSerieConResultadoEstaHechaYLlevaSuResultado() {
        Usuario jugador = new Usuario("J", "j@test", "hash", Rol.JUGADOR, true);
        ReflectionTestUtils.setField(jugador, "id", 20);
        PlanAsignado plan = delDia.getDia().getSemana().getPlan();
        ReflectionTestUtils.setField(plan, "jugador", jugador);
        PlanAsignadoSerie hecha = enPorcentaje(75);
        PlanAsignadoSerie pendiente = enPorcentaje(80);
        ReflectionTestUtils.setField(hecha, "id", 1);
        ReflectionTestUtils.setField(pendiente, "id", 2);
        Instant cargado = Instant.parse("2026-12-15T15:00:00Z");
        ResultadoSeriePlan resultado = new ResultadoSeriePlan(hecha, jugador, sentadilla, HOY, cargado);
        ReflectionTestUtils.setField(resultado, "id", 7);
        resultado.cargar(80, 5, null, null, 42.5, 8);
        PlanAsignadoDia dia = delDia.getDia();
        ReflectionTestUtils.setField(dia, "id", 10);
        EstadoDia estado = new EstadoDia(dia, 4, 2, 1, cargado);
        ReflectionTestUtils.setField(estado, "id", 3);

        PlanAsignadoResponse respuesta = PlanAsignadoMapper.aResponse(
                plan, List.of(), List.of(resultado), List.of(), List.of(), List.of(estado), List.of(), HOY);

        PlanAsignadoResponse.Dia diaResp = respuesta.semanas().get(0).dias().get(0);
        assertThat(diaResp.estado()).isEqualTo(
                new PlanAsignadoResponse.EstadoDia(3, 4, 2, 1, cargado, null));
        List<PlanAsignadoResponse.Serie> series = diaResp.ejercicios().get(0).series();
        assertThat(series).extracting(PlanAsignadoResponse.Serie::hecha).containsExactly(true, false);
        assertThat(series.get(0).resultado()).isEqualTo(
                new PlanAsignadoResponse.Resultado(7, HOY, cargado, 80, 5, null, null, 42.5, 8));
        assertThat(series.get(1).resultado()).isNull();
    }

    // T149: la sensación va en su día con las zonas ordenadas; el otro día, null.
    @Test
    void laSensacionLlegaAlDiaConSusZonas() {
        Usuario jugador = new Usuario("J", "j@test", "hash", Rol.JUGADOR, true);
        PlanAsignado plan = delDia.getDia().getSemana().getPlan();
        ReflectionTestUtils.setField(plan, "jugador", jugador);
        PlanAsignadoDia dia = delDia.getDia();
        ReflectionTestUtils.setField(dia, "id", 10);
        Instant cargado = Instant.parse("2026-12-15T15:00:00Z");
        SensacionDia sensacion = new SensacionDia(
                dia, 4, 7, 3, List.of(ZonaDolor.RODILLA, ZonaDolor.CUELLO), cargado);
        ReflectionTestUtils.setField(sensacion, "id", 9);

        PlanAsignadoResponse respuesta = PlanAsignadoMapper.aResponse(
                plan, List.of(), List.of(), List.of(), List.of(), List.of(), List.of(sensacion), HOY);

        assertThat(respuesta.semanas().get(0).dias().get(0).sensacion()).isEqualTo(
                new PlanAsignadoResponse.SensacionDia(
                        9, 4, 7, 3, List.of(ZonaDolor.CUELLO, ZonaDolor.RODILLA), cargado, null, null));
        assertThat(PlanAsignadoMapper.aSensacion(sensacion).diaId()).isEqualTo(10);
        // Un día sin sensación queda en null.
        PlanAsignadoResponse otro = PlanAsignadoMapper.aResponse(
                plan, List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), HOY);
        assertThat(otro.semanas().get(0).dias().get(0).sensacion()).isNull();
    }

    // RM estimado en un salto (decisión 137)

    @Test
    void calculaKilosEstimadosEnUnSaltoYLoReemplazaAlCargarRmPropio() {
        Usuario jugador = new Usuario("J", "j@test", "hash", Rol.JUGADOR, true);
        PlanAsignado plan = delDia.getDia().getSemana().getPlan();
        ReflectionTestUtils.setField(plan, "jugador", jugador);

        Ejercicio frontal = new Ejercicio(12, "Sentadilla frontal", "P");
        frontal.setRmEstimadoDe(sentadilla);
        frontal.setRmEstimadoPorcentaje(80.0);

        // Cadena de 2 saltos: bulgara -> frontal -> sentadilla (no debe recursar).
        Ejercicio bulgara = new Ejercicio(13, "Búlgara", "P");
        bulgara.setRmEstimadoDe(frontal);
        bulgara.setRmEstimadoPorcentaje(50.0);

        PlanAsignadoEjercicio ejFrontal = delDia.getDia().agregarEjercicio(frontal, 2, null);
        ejFrontal.agregarSerie(1, TipoCarga.PORCENTAJE_RM, 5, null, null, 75.0, null, frontal);
        PlanAsignadoEjercicio ejBulgara = delDia.getDia().agregarEjercicio(bulgara, 3, null);
        ejBulgara.agregarSerie(1, TipoCarga.PORCENTAJE_RM, 8, null, null, 70.0, null, bulgara);

        // Sentadilla RM = 100 -> frontal estimado = 80 -> 75 % = 60.0 kg (estimado).
        // Búlgara apunta a frontal (sin RM propio) -> no recursa -> null, kilosEstimados = false.
        PlanAsignadoResponse sinPropio = PlanAsignadoMapper.aResponse(
                plan, List.of(rm(1, sentadilla, 100, HOY)), List.of(), List.of(), List.of(), List.of(), List.of(), HOY);
        List<PlanAsignadoResponse.Ejercicio> ejercicios = sinPropio.semanas().get(0).dias().get(0).ejercicios();
        PlanAsignadoResponse.Serie serieFrontal = ejercicios.get(1).series().get(0);
        assertThat(serieFrontal.kilos()).isEqualTo(60.0);
        assertThat(serieFrontal.kilosEstimados()).isTrue();
        PlanAsignadoResponse.Serie serieBulgara = ejercicios.get(2).series().get(0);
        assertThat(serieBulgara.kilos()).isNull();
        assertThat(serieBulgara.kilosEstimados()).isFalse();

        // Al cargar RM propio en Sentadilla frontal (90 kg), usa el propio (90 * 75 % = 67.5 kg) con kilosEstimados = false.
        PlanAsignadoResponse conPropio = PlanAsignadoMapper.aResponse(
                plan,
                List.of(rm(1, sentadilla, 100, HOY), rm(2, frontal, 90, HOY)),
                List.of(), List.of(), List.of(), List.of(), List.of(), HOY);
        PlanAsignadoResponse.Serie serieFrontalConPropio = conPropio.semanas().get(0).dias().get(0).ejercicios()
                .get(1).series().get(0);
        assertThat(serieFrontalConPropio.kilos()).isEqualTo(67.5);
        assertThat(serieFrontalConPropio.kilosEstimados()).isFalse();
    }

    // Circuito hecho (decisión 154)

    @Test
    void unCircuitoConResultadoMarcaTodasSusSeriesHechasYNoLasDeFuera() {
        Usuario jugador = new Usuario("J", "j@test", "hash", Rol.JUGADOR, true);
        PlanAsignadoDia dia = delDia.getDia();
        PlanAsignado plan = dia.getSemana().getPlan();
        ReflectionTestUtils.setField(plan, "jugador", jugador);

        delDia.configurarCircuito(true, 4);
        ReflectionTestUtils.setField(delDia, "id", 10);
        delDia.agregarSerie(1, TipoCarga.SIN_CARGA, 10, null, null, null, null, null);

        PlanAsignadoEjercicio segundo = dia.agregarEjercicio(prensa, 2, null);
        segundo.combinarConAnterior(true);
        ReflectionTestUtils.setField(segundo, "id", 11);
        segundo.agregarSerie(1, TipoCarga.KILOS_FIJOS, 8, null, null, null, 60.0, null);

        PlanAsignadoEjercicio suelto = dia.agregarEjercicio(sentadilla, 3, null);
        ReflectionTestUtils.setField(suelto, "id", 12);
        suelto.agregarSerie(1, TipoCarga.SIN_CARGA, 5, null, null, null, null, null);

        PlanAsignadoEjercicio otroCircuito = dia.agregarEjercicio(prensa, 4, null);
        otroCircuito.configurarCircuito(true, null);
        ReflectionTestUtils.setField(otroCircuito, "id", 13);
        otroCircuito.agregarSerie(1, TipoCarga.SIN_CARGA, 10, null, null, null, null, null);

        Instant cargado = Instant.parse("2026-12-15T16:00:00Z");
        ResultadoCircuito rc = new ResultadoCircuito(delDia, jugador, HOY, cargado);
        ReflectionTestUtils.setField(rc, "id", 88);
        rc.cargar(4, 900, List.of(220, 225, 225, 230));

        PlanAsignadoResponse respuesta = PlanAsignadoMapper.aResponse(
                plan, List.of(), List.of(), List.of(rc), List.of(), List.of(), List.of(), HOY);

        List<PlanAsignadoResponse.Ejercicio> ejercicios = respuesta.semanas().get(0).dias().get(0).ejercicios();
        assertThat(ejercicios.get(0).resultadoCircuito()).isEqualTo(
                new PlanAsignadoResponse.ResultadoCircuito(88, HOY, cargado, 4, 900, List.of(220, 225, 225, 230)));
        assertThat(ejercicios.get(0).series().get(0).hecha()).isTrue();
        assertThat(ejercicios.get(0).series().get(0).resultado()).isNull();
        assertThat(ejercicios.get(1).resultadoCircuito()).isNull();
        assertThat(ejercicios.get(1).series().get(0).hecha()).isTrue();
        assertThat(ejercicios.get(2).series().get(0).hecha()).isFalse();
        assertThat(ejercicios.get(3).resultadoCircuito()).isNull();
        assertThat(ejercicios.get(3).series().get(0).hecha()).isFalse();
    }
}
