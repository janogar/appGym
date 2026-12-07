package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import com.entrenamiento.app_entrenamiento.dto.CargarRMRequest;
import com.entrenamiento.app_entrenamiento.dto.EditarRMRequest;
import com.entrenamiento.app_entrenamiento.dto.RMEjercicioResponse;
import com.entrenamiento.app_entrenamiento.dto.RegistroRMResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.RegistroRM;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RegistroRMServiceTest {

    private static final int JUGADOR_ID = 10;

    // Reloj fijo (T24): "hoy" no depende de la hora ni de la zona de la máquina.
    private static final ZoneId ARGENTINA = ZoneId.of("America/Argentina/Buenos_Aires");
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-11-27T15:00:00Z"), ARGENTINA);
    private static final LocalDate HOY = LocalDate.now(RELOJ);

    @Mock
    private AccesoJugadorService accesoJugadorService;

    @Mock
    private RegistroRMRepository registroRMRepository;

    @Mock
    private EjercicioRepository ejercicioRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private AuditoriaService auditoriaService;

    @Mock
    private AvisoService avisoService;

    private RegistroRMService service;

    private final UsuarioAutenticado jugadorAutenticado = new UsuarioAutenticado(JUGADOR_ID, Rol.JUGADOR);
    private final Ejercicio sentadilla = new Ejercicio(5, "Sentadilla", "P");
    private final Ejercicio banco = new Ejercicio(6, "banco plano", "P");

    @BeforeEach
    void preparar() {
        service = servicioCon(RELOJ);
        Usuario jugador = new Usuario("jugador", "j@test", "x", Rol.JUGADOR, true);
        ReflectionTestUtils.setField(jugador, "id", JUGADOR_ID);
        when(usuarioRepository.findById(JUGADOR_ID)).thenReturn(Optional.of(jugador));
        when(ejercicioRepository.findById(5)).thenReturn(Optional.of(sentadilla));
        when(ejercicioRepository.findById(999)).thenReturn(Optional.empty());
        when(registroRMRepository.save(any(RegistroRM.class))).thenAnswer(i -> i.getArgument(0));
    }

    private RegistroRMService servicioCon(Clock reloj) {
        return new RegistroRMService(accesoJugadorService, registroRMRepository, ejercicioRepository,
                usuarioRepository, auditoriaService, avisoService, reloj);
    }

    private static RegistroRM rm(int id, Ejercicio ejercicio, double peso, LocalDate fecha) {
        RegistroRM registro = new RegistroRM(ejercicio, peso, fecha);
        ReflectionTestUtils.setField(registro, "id", id);
        return registro;
    }

    private RegistroRMResponse cargar(Double peso, LocalDate fecha) {
        return service.cargar(jugadorAutenticado, JUGADOR_ID, new CargarRMRequest(5, peso, fecha));
    }

    // ---------- cargar ----------

    @ParameterizedTest
    @ValueSource(doubles = { 0, -0.5, -100 })
    void pesoMenorOIgualACeroDa400SinGuardar(double peso) {
        assertThatThrownBy(() -> cargar(peso, null)).isInstanceOf(DatosInvalidosException.class);
        verify(registroRMRepository, never()).save(any());
        verifyNoInteractions(auditoriaService);
    }

    @Test
    void fechaFuturaDa400SinGuardar() {
        assertThatThrownBy(() -> cargar(100.0, HOY.plusDays(1)))
                .isInstanceOf(DatosInvalidosException.class);
        verify(registroRMRepository, never()).save(any());
        verifyNoInteractions(auditoriaService);
    }

    @Test
    void sinFechaSeGuardaConLaDeHoy() {
        RegistroRMResponse respuesta = cargar(100.0, null);

        assertThat(respuesta.fecha()).isEqualTo(HOY);
        assertThat(respuesta.peso()).isEqualTo(100);
        assertThat(respuesta.ejercicioId()).isEqualTo(5);
        assertThat(respuesta.ejercicioNombre()).isEqualTo("Sentadilla");
    }

    // 02:00 UTC del 27 son las 23:00 del 26 en Argentina: "hoy" es el 26.
    @Test
    void sinFechaUsaElDiaDeLaZonaHorariaYNoElDeUTC() {
        Clock madrugadaUtc = Clock.fixed(Instant.parse("2026-11-27T02:00:00Z"), ARGENTINA);
        service = servicioCon(madrugadaUtc);

        assertThat(cargar(100.0, null).fecha()).isEqualTo(LocalDate.of(2026, 11, 26));
        assertThatThrownBy(() -> cargar(100.0, LocalDate.of(2026, 11, 27)))
                .isInstanceOf(DatosInvalidosException.class);
    }

    @Test
    void cadaAltaQuedaEnLaAuditoriaConElJugadorElEjercicioYElPeso() {
        cargar(100.0, null);

        verify(auditoriaService).registrar(
                TipoEventoAuditoria.ALTA_RM, JUGADOR_ID, JUGADOR_ID, "Ejercicio 5, 100.0 kg (carga)");
        verify(avisoService).rmNuevo(org.mockito.ArgumentMatchers.argThat(u -> u.getId() == JUGADOR_ID), eq(sentadilla));
    }

    @Test
    void aceptaFechaPasadaYDeHoyYGuardaElJugador() {
        LocalDate pasada = HOY.minusDays(30);

        assertThat(cargar(100.0, pasada).fecha()).isEqualTo(pasada);
        assertThat(cargar(101.0, HOY).fecha()).isEqualTo(HOY);

        ArgumentCaptor<RegistroRM> guardado = ArgumentCaptor.forClass(RegistroRM.class);
        verify(registroRMRepository, org.mockito.Mockito.times(2)).save(guardado.capture());
        assertThat(guardado.getValue().getJugador().getId()).isEqualTo(JUGADOR_ID);
    }

    @Test
    void ejercicioInexistenteDa404() {
        assertThatThrownBy(() -> service.cargar(jugadorAutenticado, JUGADOR_ID,
                new CargarRMRequest(999, 100.0, null)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        verify(registroRMRepository, never()).save(any());
        verifyNoInteractions(auditoriaService);
    }

    @Test
    void sinEscrituraPropiaNoCarga() {
        doThrow(new AccesoDenegadoException("no"))
                .when(accesoJugadorService).verificarEscrituraPropia(jugadorAutenticado, JUGADOR_ID);

        assertThatThrownBy(() -> cargar(100.0, null)).isInstanceOf(AccesoDenegadoException.class);
        verifyNoInteractions(registroRMRepository, ejercicioRepository, usuarioRepository, auditoriaService);
    }

    // ---------- listar ----------

    @Test
    void elVigenteDesempataPorIdYElHistorialVaDelMasRecienteAlMasViejo() {
        LocalDate fecha = HOY.minusDays(5);
        when(registroRMRepository.findByJugadorId(JUGADOR_ID)).thenReturn(List.of(
                rm(1, sentadilla, 100, fecha),
                rm(3, sentadilla, 80, fecha.minusDays(20)),
                rm(2, sentadilla, 95, fecha)));

        List<RMEjercicioResponse> rms = service.listar(jugadorAutenticado, JUGADOR_ID);

        assertThat(rms).hasSize(1);
        RMEjercicioResponse rm = rms.get(0);
        assertThat(rm.ejercicioId()).isEqualTo(5);
        assertThat(rm.ejercicioNombre()).isEqualTo("Sentadilla");
        assertThat(rm.vigente().id()).isEqualTo(2);
        assertThat(rm.vigente().peso()).isEqualTo(95);
        assertThat(rm.historial()).extracting(RMEjercicioResponse.Item::id).containsExactly(2, 1, 3);
    }

    @Test
    void unaEntradaPorEjercicioOrdenadaPorNombre() {
        LocalDate hoy = HOY;
        when(registroRMRepository.findByJugadorId(JUGADOR_ID)).thenReturn(List.of(
                rm(1, sentadilla, 100, hoy),
                rm(2, banco, 70, hoy)));

        assertThat(service.listar(jugadorAutenticado, JUGADOR_ID))
                .extracting(RMEjercicioResponse::ejercicioNombre)
                .containsExactly("banco plano", "Sentadilla");
    }

    @Test
    void sinRMsDevuelveListaVacia() {
        when(registroRMRepository.findByJugadorId(JUGADOR_ID)).thenReturn(List.of());

        assertThat(service.listar(jugadorAutenticado, JUGADOR_ID)).isEmpty();
    }

    @Test
    void sinLecturaNoLee() {
        doThrow(new AccesoDenegadoException("no"))
                .when(accesoJugadorService).verificarLectura(jugadorAutenticado, JUGADOR_ID);

        assertThatThrownBy(() -> service.listar(jugadorAutenticado, JUGADOR_ID))
                .isInstanceOf(AccesoDenegadoException.class);
        verifyNoInteractions(registroRMRepository);
    }

    // ---------- editar y borrar (T34, decisión 79) ----------

    private RegistroRM existente;

    private RegistroRM existente() {
        existente = rm(7, sentadilla, 100, HOY.minusDays(10));
        when(registroRMRepository.findByIdAndJugadorId(7, JUGADOR_ID)).thenReturn(Optional.of(existente));
        when(registroRMRepository.findByIdAndJugadorId(8, JUGADOR_ID)).thenReturn(Optional.empty());
        return existente;
    }

    private RegistroRMResponse editar(int rmId, Double peso, LocalDate fecha) {
        return service.editar(jugadorAutenticado, JUGADOR_ID, rmId, new EditarRMRequest(peso, fecha));
    }

    @Test
    void editarCambiaPesoYFechaSinPlazoYAudita() {
        existente();

        RegistroRMResponse respuesta = editar(7, 110.5, HOY);

        assertThat(respuesta.id()).isEqualTo(7);
        assertThat(respuesta.ejercicioId()).isEqualTo(5);
        assertThat(respuesta.peso()).isEqualTo(110.5);
        assertThat(respuesta.fecha()).isEqualTo(HOY);
        assertThat(existente.getPeso()).isEqualTo(110.5);
        assertThat(existente.getFecha()).isEqualTo(HOY);
        verify(auditoriaService).registrar(TipoEventoAuditoria.EDICION_RM, JUGADOR_ID, JUGADOR_ID,
                "Ejercicio 5, 100.0 kg del " + HOY.minusDays(10) + " → 110.5 kg del " + HOY);
        verifyNoInteractions(avisoService);
    }

    @ParameterizedTest
    @ValueSource(doubles = { 0, -0.5 })
    void editarConPesoMenorOIgualACeroDa400SinCambios(double peso) {
        existente();

        assertThatThrownBy(() -> editar(7, peso, HOY)).isInstanceOf(DatosInvalidosException.class);
        assertThat(existente.getPeso()).isEqualTo(100);
        verifyNoInteractions(auditoriaService);
    }

    @Test
    void editarSinPesoSinFechaOConFechaFuturaDa400SinCambios() {
        existente();

        assertThatThrownBy(() -> editar(7, null, HOY)).isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> editar(7, 110.0, null)).isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> editar(7, 110.0, HOY.plusDays(1))).isInstanceOf(DatosInvalidosException.class);
        assertThat(existente.getPeso()).isEqualTo(100);
        assertThat(existente.getFecha()).isEqualTo(HOY.minusDays(10));
        verifyNoInteractions(auditoriaService);
    }

    @Test
    void unRMInexistenteODeOtroJugadorDa404AlEditarYBorrar() {
        existente();

        assertThatThrownBy(() -> editar(8, 110.0, HOY)).isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.borrar(jugadorAutenticado, JUGADOR_ID, 8))
                .isInstanceOf(RecursoNoEncontradoException.class);
        verify(registroRMRepository, never()).delete(any());
        verifyNoInteractions(auditoriaService);
    }

    @Test
    void borrarBorraYAudita() {
        existente();

        service.borrar(jugadorAutenticado, JUGADOR_ID, 7);

        verify(registroRMRepository).delete(existente);
        verify(auditoriaService).registrar(TipoEventoAuditoria.BORRADO_RM, JUGADOR_ID, JUGADOR_ID,
                "Ejercicio 5, 100.0 kg del " + HOY.minusDays(10));
        verifyNoInteractions(avisoService);
    }

    @Test
    void sinEscrituraPropiaNoEditaNiBorra() {
        existente();
        doThrow(new AccesoDenegadoException("no"))
                .when(accesoJugadorService).verificarEscrituraPropia(jugadorAutenticado, JUGADOR_ID);

        assertThatThrownBy(() -> editar(7, 110.0, HOY)).isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> service.borrar(jugadorAutenticado, JUGADOR_ID, 7))
                .isInstanceOf(AccesoDenegadoException.class);
        assertThat(existente.getPeso()).isEqualTo(100);
        verify(registroRMRepository, never()).findByIdAndJugadorId(org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.anyInt());
        verify(registroRMRepository, never()).delete(any());
        verifyNoInteractions(auditoriaService);
    }
}
