package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import com.entrenamiento.app_entrenamiento.dto.EstadisticasJugadorResponse;
import com.entrenamiento.app_entrenamiento.dto.HistorialEjercicioResponse;
import com.entrenamiento.app_entrenamiento.dto.ResultadoHistorialResponse;
import com.entrenamiento.app_entrenamiento.dto.ResumenDiaResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.EjercicioEntrenamiento;
import com.entrenamiento.app_entrenamiento.model.Entrenamiento;
import com.entrenamiento.app_entrenamiento.model.ResultadoSerie;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.EntrenamientoRepository;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSerieRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

// Unitarios de ProgresoService. Los cálculos (volumen, peso máximo, conteos)
// corren en un ResultadoSerieService real con el repository mockeado.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ProgresoServiceTest {

    // Reloj fijo (T24): "hoy" no depende de la hora ni de la zona de la máquina.
    private static final ZoneId ARGENTINA = ZoneId.of("America/Argentina/Buenos_Aires");
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-11-27T15:00:00Z"), ARGENTINA);
    private static final LocalDate HOY = LocalDate.now(RELOJ);

    private static final int JUGADOR_ID = 10;

    @Mock
    private AccesoJugadorService accesoJugadorService;

    @Mock
    private EntrenamientoService entrenamientoService;

    @Mock
    private ResultadoSerieRepository resultadoSerieRepository;

    @Mock
    private RegistroRMRepository registroRMRepository;

    @Mock
    private EntrenamientoRepository entrenamientoRepository;

    @Mock
    private EjercicioRepository ejercicioRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    private ProgresoService service;

    private final UsuarioAutenticado jugadorAutenticado = new UsuarioAutenticado(JUGADOR_ID, Rol.JUGADOR);
    private final Ejercicio sentadilla = new Ejercicio(5, "Sentadilla", "P");
    private final Entrenamiento dia1 = new Entrenamiento(1, "Piernas");
    private Usuario jugador;

    @BeforeEach
    void preparar() {
        service = new ProgresoService(
                accesoJugadorService,
                entrenamientoService,
                new ResultadoSerieService(resultadoSerieRepository, registroRMRepository),
                entrenamientoRepository,
                ejercicioRepository,
                usuarioRepository,
                RELOJ);

        jugador = new Usuario("jugador", "jugador@test", "x", Rol.JUGADOR, true);
        ReflectionTestUtils.setField(jugador, "id", JUGADOR_ID);
        when(usuarioRepository.findById(JUGADOR_ID)).thenReturn(Optional.of(jugador));
        when(entrenamientoRepository.findByJugadorIdAndDia(JUGADOR_ID, 1)).thenReturn(Optional.of(dia1));
        when(ejercicioRepository.findById(sentadilla.getId())).thenReturn(Optional.of(sentadilla));
    }

    private ResultadoSerie resultado(double peso, int repeticiones, int repeticionesParte2) {
        ResultadoSerie resultado = new ResultadoSerie(
                sentadilla, 1, HOY, 1, 1, peso, repeticiones, repeticionesParte2, 0);
        resultado.setJugador(jugador);
        return resultado;
    }

    private void seriesDelDia(int totales, long completadas) {
        when(entrenamientoService.obtenerTotalSeries(dia1)).thenReturn(totales);
        when(entrenamientoService.obtenerSeriesCompletadasHoy(jugador, dia1)).thenReturn(completadas);
    }

    // ---------- Resumen del día ----------

    @Test
    void unDiaSinSeriesDaCeroPorCiento() {
        seriesDelDia(0, 0);

        ResumenDiaResponse resumen = service.resumenDelDia(jugadorAutenticado, JUGADOR_ID, 1);

        assertThat(resumen.seriesTotales()).isZero();
        assertThat(resumen.porcentajeCompletado()).isZero();
        assertThat(resumen.seriesPendientes()).isZero();
    }

    @Test
    void lasPendientesNoBajanDeCero() {
        seriesDelDia(2, 3);

        ResumenDiaResponse resumen = service.resumenDelDia(jugadorAutenticado, JUGADOR_ID, 1);

        assertThat(resumen.seriesPendientes()).isZero();
    }

    @Test
    void elResumenCalculaPorcentajePendientesYDatosDeHoy() {
        seriesDelDia(4, 1);
        when(resultadoSerieRepository.findByJugadorIdAndDiaAndFecha(JUGADOR_ID, 1, HOY))
                .thenReturn(List.of(resultado(50, 5, 3), resultado(60, 2, 0)));

        ResumenDiaResponse resumen = service.resumenDelDia(jugadorAutenticado, JUGADOR_ID, 1);

        assertThat(resumen.dia()).isEqualTo(1);
        assertThat(resumen.nombre()).isEqualTo("Piernas");
        assertThat(resumen.fecha()).isEqualTo(HOY);
        assertThat(resumen.seriesCompletadas()).isEqualTo(1);
        assertThat(resumen.seriesPendientes()).isEqualTo(3);
        assertThat(resumen.porcentajeCompletado()).isEqualTo(25.0);
        assertThat(resumen.ejerciciosRealizados()).isEqualTo(1);
        assertThat(resumen.volumenTotal()).isEqualTo(50 * 8 + 60 * 2);
        assertThat(resumen.pesoMaximo()).isEqualTo(60.0);
    }

    @Test
    void elVolumenIncluyeLaParte2() {
        when(resultadoSerieRepository.findByJugadorIdOrderByFechaDesc(JUGADOR_ID))
                .thenReturn(List.of(resultado(50, 5, 3)));

        EstadisticasJugadorResponse estadisticas = service.estadisticas(jugadorAutenticado, JUGADOR_ID);

        assertThat(estadisticas.volumenTotal()).isEqualTo(400.0);
    }

    @Test
    void diaInexistenteDa404() {
        when(entrenamientoRepository.findByJugadorIdAndDia(JUGADOR_ID, 9)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.resumenDelDia(jugadorAutenticado, JUGADOR_ID, 9))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    // ---------- Estadísticas ----------

    @Test
    void lasEstadisticasCuentanSeriesEjerciciosYPesoMaximo() {
        Ejercicio banco = new Ejercicio(6, "Banco", "P");
        ResultadoSerie deBanco = new ResultadoSerie(banco, 2, HOY, 1, 1, 70, 3, 0, 0);
        when(resultadoSerieRepository.findByJugadorIdOrderByFechaDesc(JUGADOR_ID))
                .thenReturn(List.of(resultado(50, 5, 0), resultado(80, 2, 0), deBanco));

        EstadisticasJugadorResponse estadisticas = service.estadisticas(jugadorAutenticado, JUGADOR_ID);

        assertThat(estadisticas.cantidadSeries()).isEqualTo(3);
        assertThat(estadisticas.cantidadEjercicios()).isEqualTo(2);
        assertThat(estadisticas.pesoMaximo()).isEqualTo(80.0);
        assertThat(estadisticas.volumenTotal()).isEqualTo(250 + 160 + 210);
    }

    @Test
    void sinResultadosLasEstadisticasDanCero() {
        when(resultadoSerieRepository.findByJugadorIdOrderByFechaDesc(JUGADOR_ID)).thenReturn(List.of());

        EstadisticasJugadorResponse estadisticas = service.estadisticas(jugadorAutenticado, JUGADOR_ID);

        assertThat(estadisticas).isEqualTo(new EstadisticasJugadorResponse(0, 0, 0, 0));
    }

    // ---------- Historial ----------

    @Test
    void unResultadoSinEjercicioDelDiaConservaEjercicioPesoYRepeticiones() {
        when(resultadoSerieRepository.findByJugadorIdOrderByFechaDesc(JUGADOR_ID))
                .thenReturn(List.of(resultado(50, 5, 0)));

        List<ResultadoHistorialResponse> historial = service.historial(jugadorAutenticado, JUGADOR_ID);

        assertThat(historial).hasSize(1);
        ResultadoHistorialResponse item = historial.get(0);
        assertThat(item.ejercicioDelDiaId()).isNull();
        assertThat(item.ejercicioId()).isEqualTo(sentadilla.getId());
        assertThat(item.ejercicioNombre()).isEqualTo("Sentadilla");
        assertThat(item.peso()).isEqualTo(50.0);
        assertThat(item.repeticiones()).isEqualTo(5);
    }

    @Test
    void unResultadoConEjercicioDelDiaLlevaSuId() {
        EjercicioEntrenamiento delDia = new EjercicioEntrenamiento(sentadilla);
        ReflectionTestUtils.setField(delDia, "id", 77);
        ResultadoSerie conDelDia = resultado(50, 5, 0);
        conDelDia.setEjercicioEntrenamiento(delDia);
        when(resultadoSerieRepository.findByJugadorIdOrderByFechaDesc(JUGADOR_ID)).thenReturn(List.of(conDelDia));

        assertThat(service.historial(jugadorAutenticado, JUGADOR_ID).get(0).ejercicioDelDiaId()).isEqualTo(77);
    }

    @Test
    void elHistorialDeEjercicioResumeSusResultados() {
        when(resultadoSerieRepository.findByJugadorIdAndEjercicioIdOrderByFechaDesc(JUGADOR_ID, sentadilla.getId()))
                .thenReturn(List.of(resultado(80, 5, 0), resultado(60, 4, 1)));

        HistorialEjercicioResponse historial = service.historialDeEjercicio(
                jugadorAutenticado, JUGADOR_ID, sentadilla.getId());

        assertThat(historial.ejercicioId()).isEqualTo(sentadilla.getId());
        assertThat(historial.ejercicioNombre()).isEqualTo("Sentadilla");
        assertThat(historial.cantidadSeries()).isEqualTo(2);
        assertThat(historial.pesoMaximo()).isEqualTo(80.0);
        assertThat(historial.volumenTotal()).isEqualTo(400 + 300);
        assertThat(historial.resultados()).hasSize(2);
    }

    @Test
    void ejercicioInexistenteDa404() {
        when(ejercicioRepository.findById(anyInt())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.historialDeEjercicio(jugadorAutenticado, JUGADOR_ID, 999))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    // ---------- Acceso ----------

    @Test
    void sinAccesoNoSeConsultaNada() {
        doThrow(new AccesoDenegadoException("No"))
                .when(accesoJugadorService).verificarLectura(any(), anyInt());

        assertThatThrownBy(() -> service.resumenDelDia(jugadorAutenticado, JUGADOR_ID, 1))
                .isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> service.historial(jugadorAutenticado, JUGADOR_ID))
                .isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> service.estadisticas(jugadorAutenticado, JUGADOR_ID))
                .isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> service.historialDeEjercicio(jugadorAutenticado, JUGADOR_ID, sentadilla.getId()))
                .isInstanceOf(AccesoDenegadoException.class);

        verifyNoInteractions(resultadoSerieRepository, entrenamientoService, entrenamientoRepository,
                ejercicioRepository, usuarioRepository);
    }
}
