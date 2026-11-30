package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import com.entrenamiento.app_entrenamiento.dto.CargarPesoCorporalRequest;
import com.entrenamiento.app_entrenamiento.dto.EditarPesoCorporalRequest;
import com.entrenamiento.app_entrenamiento.dto.RegistroPesoCorporalResponse;
import com.entrenamiento.app_entrenamiento.model.RegistroPesoCorporal;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.RegistroPesoCorporalRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PesoCorporalServiceTest {

    private static final int JUGADOR_ID = 10;
    private static final ZoneId ARGENTINA = ZoneId.of("America/Argentina/Buenos_Aires");
    private static final Instant INSTANTE = Instant.parse("2026-11-30T15:00:00Z");
    private static final Clock RELOJ = Clock.fixed(INSTANTE, ARGENTINA);
    private static final LocalDate HOY = LocalDate.now(RELOJ);

    @Mock
    private AccesoJugadorService accesoJugadorService;

    @Mock
    private RegistroPesoCorporalRepository pesoCorporalRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    private PesoCorporalService service;
    private Usuario jugador;
    private final UsuarioAutenticado jugadorAutenticado = new UsuarioAutenticado(JUGADOR_ID, Rol.JUGADOR);

    @BeforeEach
    void preparar() {
        service = new PesoCorporalService(accesoJugadorService, pesoCorporalRepository, usuarioRepository, RELOJ);
        jugador = new Usuario("Jugador", "j@test", "x", Rol.JUGADOR, true);
        jugador.setUsaPesoCorporal(true);
        ReflectionTestUtils.setField(jugador, "id", JUGADOR_ID);
        when(usuarioRepository.findById(JUGADOR_ID)).thenReturn(Optional.of(jugador));
        when(pesoCorporalRepository.save(any(RegistroPesoCorporal.class))).thenAnswer(i -> i.getArgument(0));
    }

    private RegistroPesoCorporal registro(int id, double peso, LocalDate fecha) {
        RegistroPesoCorporal r = new RegistroPesoCorporal(jugador, peso, fecha, INSTANTE);
        ReflectionTestUtils.setField(r, "id", id);
        return r;
    }

    @Test
    void listarVerificaLecturaYDevuelveLosRegistrosEnOrdenDelRepositorio() {
        when(pesoCorporalRepository.findByJugadorIdOrderByFechaDescIdDesc(JUGADOR_ID))
                .thenReturn(List.of(registro(2, 80.5, HOY), registro(1, 81.0, HOY.minusDays(7))));

        List<RegistroPesoCorporalResponse> respuesta = service.listar(jugadorAutenticado, JUGADOR_ID);

        verify(accesoJugadorService).verificarLectura(jugadorAutenticado, JUGADOR_ID);
        assertThat(respuesta).extracting(RegistroPesoCorporalResponse::id).containsExactly(2, 1);
    }

    @Test
    void cargarSinFechaUsaLaDeHoyDelClock() {
        RegistroPesoCorporalResponse respuesta = service.cargar(
                jugadorAutenticado, JUGADOR_ID, new CargarPesoCorporalRequest(79.2, null));

        assertThat(respuesta.peso()).isEqualTo(79.2);
        assertThat(respuesta.fecha()).isEqualTo(HOY);
        assertThat(respuesta.creadoEn()).isEqualTo(INSTANTE);
    }

    @ParameterizedTest
    @ValueSource(doubles = { 0, -0.1, -80 })
    void cargarConPesoMenorOIgualACeroDa400SinGuardar(double peso) {
        assertThatThrownBy(() -> service.cargar(jugadorAutenticado, JUGADOR_ID,
                new CargarPesoCorporalRequest(peso, HOY)))
                .isInstanceOf(DatosInvalidosException.class);
        verify(pesoCorporalRepository, never()).save(any());
    }

    @Test
    void cargarConFechaFuturaDa400SinGuardar() {
        assertThatThrownBy(() -> service.cargar(jugadorAutenticado, JUGADOR_ID,
                new CargarPesoCorporalRequest(80.0, HOY.plusDays(1))))
                .isInstanceOf(DatosInvalidosException.class);
        verify(pesoCorporalRepository, never()).save(any());
    }

    @Test
    void cargarConFuncionApagadaDa409SinGuardar() {
        jugador.setUsaPesoCorporal(false);

        assertThatThrownBy(() -> service.cargar(jugadorAutenticado, JUGADOR_ID,
                new CargarPesoCorporalRequest(80.0, HOY)))
                .isInstanceOf(ConflictoException.class);
        verify(pesoCorporalRepository, never()).save(any());
    }

    @Test
    void editarCambiaPesoYFechaSinPlazo() {
        RegistroPesoCorporal existente = registro(5, 81.0, HOY.minusMonths(6));
        when(pesoCorporalRepository.findByIdAndJugadorId(5, JUGADOR_ID)).thenReturn(Optional.of(existente));

        RegistroPesoCorporalResponse respuesta = service.editar(
                jugadorAutenticado, JUGADOR_ID, 5, new EditarPesoCorporalRequest(78.5, HOY.minusDays(2)));

        assertThat(respuesta.peso()).isEqualTo(78.5);
        assertThat(respuesta.fecha()).isEqualTo(HOY.minusDays(2));
    }

    @Test
    void editarRechazaPesoInvalidoFechaFuturaInexistenteYFuncionApagada() {
        RegistroPesoCorporal existente = registro(5, 81.0, HOY);
        when(pesoCorporalRepository.findByIdAndJugadorId(5, JUGADOR_ID)).thenReturn(Optional.of(existente));

        assertThatThrownBy(() -> service.editar(
                jugadorAutenticado, JUGADOR_ID, 5, new EditarPesoCorporalRequest(0.0, HOY)))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.editar(
                jugadorAutenticado, JUGADOR_ID, 5, new EditarPesoCorporalRequest(80.0, HOY.plusDays(1))))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.editar(
                jugadorAutenticado, JUGADOR_ID, 99, new EditarPesoCorporalRequest(80.0, HOY)))
                .isInstanceOf(RecursoNoEncontradoException.class);

        jugador.setUsaPesoCorporal(false);
        assertThatThrownBy(() -> service.editar(
                jugadorAutenticado, JUGADOR_ID, 5, new EditarPesoCorporalRequest(80.0, HOY)))
                .isInstanceOf(ConflictoException.class);
    }

    @Test
    void borrarEliminaSinPlazoYVerificaAccesoYFuncion() {
        RegistroPesoCorporal existente = registro(5, 81.0, HOY.minusYears(1));
        when(pesoCorporalRepository.findByIdAndJugadorId(5, JUGADOR_ID)).thenReturn(Optional.of(existente));

        service.borrar(jugadorAutenticado, JUGADOR_ID, 5);
        verify(pesoCorporalRepository).delete(existente);

        assertThatThrownBy(() -> service.borrar(jugadorAutenticado, JUGADOR_ID, 99))
                .isInstanceOf(RecursoNoEncontradoException.class);

        jugador.setUsaPesoCorporal(false);
        assertThatThrownBy(() -> service.borrar(jugadorAutenticado, JUGADOR_ID, 5))
                .isInstanceOf(ConflictoException.class);

        doThrow(new AccesoDenegadoException("no")).when(accesoJugadorService).verificarEscrituraPropia(jugadorAutenticado, 99);
        assertThatThrownBy(() -> service.borrar(jugadorAutenticado, 99, 5))
                .isInstanceOf(AccesoDenegadoException.class);
    }
}
