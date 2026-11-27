package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import com.entrenamiento.app_entrenamiento.dto.ResultadoSerieRequest;
import com.entrenamiento.app_entrenamiento.dto.ResultadoSerieResponse;
import com.entrenamiento.app_entrenamiento.model.BloqueCarga;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.EjercicioEntrenamiento;
import com.entrenamiento.app_entrenamiento.model.Entrenamiento;
import com.entrenamiento.app_entrenamiento.model.RegistroRM;
import com.entrenamiento.app_entrenamiento.model.ResultadoSerie;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.SemanaEntrenamiento;
import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.EntrenamientoRepository;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSerieRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ResultadoServiceTest {

    private static final int JUGADOR_ID = 10;
    private static final int EJERCICIO_ID = 5;
    private static final int DEL_DIA_ID = 101;
    private static final int POR_TIEMPO_ID = 102;
    private static final int SEMANA_ID = 7;

    // Reloj fijo (T24): "hoy" no depende de la hora ni de la zona de la máquina.
    private static final ZoneId ARGENTINA = ZoneId.of("America/Argentina/Buenos_Aires");
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-11-27T15:00:00Z"), ARGENTINA);
    private static final LocalDate HOY = LocalDate.now(RELOJ);

    @Mock
    private AccesoJugadorService accesoJugadorService;

    @Mock
    private SemanaEntrenamientoService semanaEntrenamientoService;

    @Mock
    private EntrenamientoRepository entrenamientoRepository;

    @Mock
    private ResultadoSerieRepository resultadoSerieRepository;

    @Mock
    private RegistroRMRepository registroRMRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private AuditoriaService auditoriaService;

    private ResultadoService service;

    private final UsuarioAutenticado jugadorAutenticado = new UsuarioAutenticado(JUGADOR_ID, Rol.JUGADOR);
    private Ejercicio ejercicio;

    // Día 1: ejercicio 101 con un bloque de 3 series por repeticiones y
    // ejercicio 102 con un bloque de 2 series por tiempo.
    @BeforeEach
    void preparar() {
        service = new ResultadoService(accesoJugadorService, semanaEntrenamientoService,
                entrenamientoRepository, resultadoSerieRepository, registroRMRepository,
                usuarioRepository, auditoriaService, RELOJ);

        ejercicio = new Ejercicio(EJERCICIO_ID, "Sentadilla", "P");

        BloqueCarga porReps = new BloqueCarga(1, 0.8);
        porReps.agregarRepeticiones(5);
        porReps.agregarRepeticiones(5);
        porReps.agregarRepeticiones(5);
        EjercicioEntrenamiento delDia = delDia(DEL_DIA_ID, ejercicio, porReps);

        BloqueCarga porTiempo = new BloqueCarga(1, 0);
        porTiempo.setUsaSegundos(true);
        porTiempo.agregarSegundos(30);
        porTiempo.agregarSegundos(30);
        EjercicioEntrenamiento plancha = delDia(POR_TIEMPO_ID, new Ejercicio(6, "Plancha", "S"), porTiempo);

        Entrenamiento dia1 = new Entrenamiento(1, "Día 1");
        dia1.agregarEjercicio(delDia);
        dia1.agregarEjercicio(plancha);

        Usuario jugador = new Usuario("jugador", "j@test", "x", Rol.JUGADOR, true);
        ReflectionTestUtils.setField(jugador, "id", JUGADOR_ID);
        SemanaEntrenamiento semana = new SemanaEntrenamiento(1, HOY, HOY.plusDays(6), jugador);
        ReflectionTestUtils.setField(semana, "id", SEMANA_ID);

        when(entrenamientoRepository.findByJugadorIdAndDia(JUGADOR_ID, 1)).thenReturn(Optional.of(dia1));
        when(entrenamientoRepository.findByJugadorIdAndDia(JUGADOR_ID, 9)).thenReturn(Optional.empty());
        when(usuarioRepository.findById(JUGADOR_ID)).thenReturn(Optional.of(jugador));
        when(semanaEntrenamientoService.crearPrimeraSemana(jugador)).thenReturn(semana);
        when(registroRMRepository.findByJugadorIdAndEjercicioId(anyInt(), anyInt())).thenReturn(List.of());
        when(resultadoSerieRepository.save(any(ResultadoSerie.class))).thenAnswer(i -> i.getArgument(0));
    }

    private static EjercicioEntrenamiento delDia(int id, Ejercicio ejercicio, BloqueCarga bloque) {
        EjercicioEntrenamiento delDia = new EjercicioEntrenamiento(ejercicio);
        ReflectionTestUtils.setField(delDia, "id", id);
        delDia.agregarBloque(bloque);
        return delDia;
    }

    private static ResultadoSerieRequest request(int bloque, int serie, double peso, int repeticiones) {
        return new ResultadoSerieRequest(DEL_DIA_ID, bloque, serie, peso, repeticiones, null, null, null);
    }

    private ResultadoSerieResponse registrar(ResultadoSerieRequest request) {
        return service.registrar(jugadorAutenticado, JUGADOR_ID, 1, request);
    }

    private void conRMs(RegistroRM... registros) {
        when(registroRMRepository.findByJugadorIdAndEjercicioId(JUGADOR_ID, EJERCICIO_ID))
                .thenReturn(List.of(registros));
    }

    private RegistroRM rm(int id, double peso, LocalDate fecha) {
        RegistroRM registro = new RegistroRM(ejercicio, peso, fecha);
        ReflectionTestUtils.setField(registro, "id", id);
        return registro;
    }

    // ---------- acceso ----------

    @Test
    void sinEscrituraPropiaNoTocaNada() {
        doThrow(new AccesoDenegadoException("no"))
                .when(accesoJugadorService).verificarEscrituraPropia(jugadorAutenticado, JUGADOR_ID);

        assertThatThrownBy(() -> registrar(request(1, 1, 80, 5)))
                .isInstanceOf(AccesoDenegadoException.class);

        verifyNoInteractions(entrenamientoRepository, resultadoSerieRepository, registroRMRepository,
                usuarioRepository, semanaEntrenamientoService, auditoriaService);
    }

    // ---------- 404 ----------

    @Test
    void diaInexistenteDa404() {
        assertThatThrownBy(() -> service.registrar(jugadorAutenticado, JUGADOR_ID, 9, request(1, 1, 80, 5)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        verify(resultadoSerieRepository, never()).save(any());
    }

    @Test
    void ejercicioDelDiaInexistenteDa404() {
        ResultadoSerieRequest ajeno = new ResultadoSerieRequest(999, 1, 1, 80.0, 5, null, null, null);

        assertThatThrownBy(() -> registrar(ajeno)).isInstanceOf(RecursoNoEncontradoException.class);
        verify(resultadoSerieRepository, never()).save(any());
    }

    // ---------- 400 ----------

    @Test
    void bloqueInexistenteDa400SinGuardar() {
        assertThatThrownBy(() -> registrar(request(2, 1, 80, 5))).isInstanceOf(DatosInvalidosException.class);
        verify(resultadoSerieRepository, never()).save(any());
    }

    @Test
    void serieInexistenteDa400SinGuardar() {
        assertThatThrownBy(() -> registrar(request(1, 4, 80, 5))).isInstanceOf(DatosInvalidosException.class);
        verify(resultadoSerieRepository, never()).save(any());
    }

    @Test
    void enUnBloquePorTiempoLasSeriesSeCuentanPorSegundos() {
        ResultadoSerieRequest segunda = new ResultadoSerieRequest(POR_TIEMPO_ID, 1, 2, 0.0, 0, null, 30, null);
        ResultadoSerieRequest tercera = new ResultadoSerieRequest(POR_TIEMPO_ID, 1, 3, 0.0, 0, null, 30, null);

        assertThat(registrar(segunda).segundos()).isEqualTo(30);
        assertThatThrownBy(() -> registrar(tercera)).isInstanceOf(DatosInvalidosException.class);
    }

    @Test
    void elRequestConNegativosEsInvalido() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

        assertThat(validator.validate(request(1, 1, -1, 5))).hasSize(1);
        assertThat(validator.validate(request(1, 1, 80, -1))).hasSize(1);
        assertThat(validator.validate(new ResultadoSerieRequest(DEL_DIA_ID, 1, 1, 80.0, 5, -1, -1, -0.5)))
                .hasSize(3);
        assertThat(validator.validate(new ResultadoSerieRequest(DEL_DIA_ID, 0, 0, 80.0, 5, null, null, null)))
                .hasSize(2);
        assertThat(validator.validate(request(1, 1, 80, 5))).isEmpty();
    }

    // ---------- 409 ----------

    @Test
    void serieYaRegistradaEnLaSemanaDa409SinGuardar() {
        when(resultadoSerieRepository
                .existsBySemanaIdAndJugadorIdAndEjercicioEntrenamientoIdAndNumeroBloqueAndNumeroSerie(
                        SEMANA_ID, JUGADOR_ID, DEL_DIA_ID, 1, 2))
                .thenReturn(true);

        assertThatThrownBy(() -> registrar(request(1, 2, 80, 5))).isInstanceOf(ConflictoException.class);
        verify(resultadoSerieRepository, never()).save(any());
        verify(registroRMRepository, never()).save(any());
        verifyNoInteractions(auditoriaService);
    }

    // ---------- guardado ----------

    @Test
    void guardaElResultadoEnLaSemanaActivaConElRMAnterior() {
        conRMs(rm(1, 100, HOY.minusDays(3)));

        ResultadoSerieResponse respuesta = registrar(
                new ResultadoSerieRequest(DEL_DIA_ID, 1, 2, 90.0, 5, 2, 10, 35.5));

        ArgumentCaptor<ResultadoSerie> guardado = ArgumentCaptor.forClass(ResultadoSerie.class);
        verify(resultadoSerieRepository).save(guardado.capture());
        ResultadoSerie resultado = guardado.getValue();
        assertThat(resultado.getSemana().getId()).isEqualTo(SEMANA_ID);
        assertThat(resultado.getJugador().getId()).isEqualTo(JUGADOR_ID);
        assertThat(resultado.getRm()).isEqualTo(100);
        assertThat(resultado.getFecha()).isEqualTo(HOY);
        assertThat(resultado.getDia()).isEqualTo(1);

        assertThat(respuesta.ejercicioDelDiaId()).isEqualTo(DEL_DIA_ID);
        assertThat(respuesta.ejercicioId()).isEqualTo(EJERCICIO_ID);
        assertThat(respuesta.bloque()).isEqualTo(1);
        assertThat(respuesta.serie()).isEqualTo(2);
        assertThat(respuesta.peso()).isEqualTo(90);
        assertThat(respuesta.repeticiones()).isEqualTo(5);
        assertThat(respuesta.repeticionesParte2()).isEqualTo(2);
        assertThat(respuesta.segundos()).isEqualTo(10);
        assertThat(respuesta.alturaSaltoCm()).isEqualTo(35.5);
        assertThat(respuesta.rmActualizado()).isFalse();
    }

    @Test
    void losOpcionalesSinValorSeGuardanEnCero() {
        ResultadoSerieResponse respuesta = registrar(request(1, 1, 80, 5));

        assertThat(respuesta.repeticionesParte2()).isZero();
        assertThat(respuesta.segundos()).isZero();
        assertThat(respuesta.alturaSaltoCm()).isNull();
    }

    // ---------- RM ----------

    @Test
    void elRMSubeSiElPesoSuperaAlVigente() {
        conRMs(rm(1, 100, HOY.minusDays(3)));

        ResultadoSerieResponse respuesta = registrar(request(1, 1, 105, 3));

        assertThat(respuesta.rmActualizado()).isTrue();
        ArgumentCaptor<RegistroRM> nuevo = ArgumentCaptor.forClass(RegistroRM.class);
        verify(registroRMRepository).save(nuevo.capture());
        assertThat(nuevo.getValue().getPeso()).isEqualTo(105);
        assertThat(nuevo.getValue().getFecha()).isEqualTo(HOY);
        assertThat(nuevo.getValue().getEjercicio()).isSameAs(ejercicio);
        assertThat(nuevo.getValue().getJugador().getId()).isEqualTo(JUGADOR_ID);
        verify(auditoriaService).registrar(
                TipoEventoAuditoria.ALTA_RM, JUGADOR_ID, JUGADOR_ID, "Ejercicio 5, 105.0 kg (resultado)");
    }

    @Test
    void sinRMPrevioCualquierPesoConRepeticionesLoCrea() {
        assertThat(registrar(request(1, 1, 50, 5)).rmActualizado()).isTrue();
        verify(registroRMRepository).save(any(RegistroRM.class));
    }

    @Test
    void elRMNoSubeConPesoIgualOMenor() {
        conRMs(rm(1, 100, HOY.minusDays(3)));

        assertThat(registrar(request(1, 1, 100, 5)).rmActualizado()).isFalse();
        assertThat(registrar(request(1, 2, 90, 5)).rmActualizado()).isFalse();
        verify(registroRMRepository, never()).save(any());
        verifyNoInteractions(auditoriaService);
    }

    @Test
    void elRMNoSubeSinRepeticionesNiSinPeso() {
        conRMs(rm(1, 100, HOY.minusDays(3)));

        assertThat(registrar(request(1, 1, 120, 0)).rmActualizado()).isFalse();
        verify(registroRMRepository, never()).save(any());

        when(registroRMRepository.findByJugadorIdAndEjercicioId(JUGADOR_ID, EJERCICIO_ID)).thenReturn(List.of());
        assertThat(registrar(request(1, 2, 0, 5)).rmActualizado()).isFalse();
        verify(registroRMRepository, never()).save(any());
        verifyNoInteractions(auditoriaService);
    }

    @Test
    void elRMVigenteDesempataPorId() {
        LocalDate fecha = HOY.minusDays(3);
        // Mismo día: gana el de id mayor (90), aunque el otro pese más.
        conRMs(rm(2, 90, fecha), rm(1, 100, fecha), rm(3, 200, fecha.minusDays(10)));

        ResultadoSerieResponse respuesta = registrar(request(1, 1, 95, 5));

        assertThat(respuesta.rmActualizado()).isTrue();
        ArgumentCaptor<ResultadoSerie> guardado = ArgumentCaptor.forClass(ResultadoSerie.class);
        verify(resultadoSerieRepository).save(guardado.capture());
        assertThat(guardado.getValue().getRm()).isEqualTo(90);
    }
}
