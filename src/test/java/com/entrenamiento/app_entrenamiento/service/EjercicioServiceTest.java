package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import com.entrenamiento.app_entrenamiento.dto.CrearEjercicioRequest;
import com.entrenamiento.app_entrenamiento.dto.EjercicioResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EjercicioServiceTest {

    @Mock
    private EjercicioRepository ejercicioRepository;

    @InjectMocks
    private EjercicioService service;

    private final UsuarioAutenticado entrenador = new UsuarioAutenticado(1, Rol.ENTRENADOR);
    private final UsuarioAutenticado jugador = new UsuarioAutenticado(10, Rol.JUGADOR);

    @BeforeEach
    void preparar() {
        when(ejercicioRepository.save(any(Ejercicio.class))).thenAnswer(i -> i.getArgument(0));
        when(ejercicioRepository.existsByNombreIgnoreCase(anyString())).thenReturn(false);
    }

    // ---------- listar / obtener ----------

    @Test
    void listarMapeaTodosLosEjercicios() {
        Ejercicio sentadilla = new Ejercicio(1, "Sentadilla", "P");
        sentadilla.setFoto("foto.jpg");
        sentadilla.setVideo("https://video");
        when(ejercicioRepository.findAll()).thenReturn(List.of(sentadilla, new Ejercicio(2, "Saltos", "PLIO")));

        assertThat(service.listar()).containsExactly(
                new EjercicioResponse(1, "Sentadilla", "P"),
                new EjercicioResponse(2, "Saltos", "PLIO"));
    }

    @Test
    void obtenerDevuelveElEjercicio() {
        when(ejercicioRepository.findById(5)).thenReturn(Optional.of(new Ejercicio(5, "Peso muerto", "P")));

        assertThat(service.obtener(5)).isEqualTo(new EjercicioResponse(5, "Peso muerto", "P"));
    }

    @Test
    void obtenerInexistenteLanzaNoEncontrado() {
        when(ejercicioRepository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.obtener(99))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    // ---------- crear ----------

    @Test
    void crearGuardaElEjercicioConNombreYTipoSinEspacios() {
        EjercicioResponse respuesta = service.crear(entrenador, new CrearEjercicioRequest("  Sentadilla  ", " P "));

        ArgumentCaptor<Ejercicio> guardado = ArgumentCaptor.forClass(Ejercicio.class);
        verify(ejercicioRepository).save(guardado.capture());
        assertThat(guardado.getValue().getNombre()).isEqualTo("Sentadilla");
        assertThat(guardado.getValue().getTipo()).isEqualTo("P");
        assertThat(respuesta.nombre()).isEqualTo("Sentadilla");
        assertThat(respuesta.tipo()).isEqualTo("P");
    }

    @Test
    void crearSinNombreLanzaDatosInvalidos() {
        assertThatThrownBy(() -> service.crear(entrenador, new CrearEjercicioRequest(null, "P")))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.crear(entrenador, new CrearEjercicioRequest("   ", "P")))
                .isInstanceOf(DatosInvalidosException.class);
        verify(ejercicioRepository, never()).save(any());
    }

    @Test
    void crearSinTipoLanzaDatosInvalidos() {
        assertThatThrownBy(() -> service.crear(entrenador, new CrearEjercicioRequest("Sentadilla", null)))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.crear(entrenador, new CrearEjercicioRequest("Sentadilla", " ")))
                .isInstanceOf(DatosInvalidosException.class);
        verify(ejercicioRepository, never()).save(any());
    }

    @Test
    void crearConNombreRepetidoLanzaConflicto() {
        when(ejercicioRepository.existsByNombreIgnoreCase("Sentadilla")).thenReturn(true);

        assertThatThrownBy(() -> service.crear(entrenador, new CrearEjercicioRequest(" Sentadilla ", "P")))
                .isInstanceOf(ConflictoException.class);
        verify(ejercicioRepository, never()).save(any());
    }

    @Test
    void crearComoJugadorLanzaAccesoDenegado() {
        assertThatThrownBy(() -> service.crear(jugador, new CrearEjercicioRequest("Sentadilla", "P")))
                .isInstanceOf(AccesoDenegadoException.class);
        verify(ejercicioRepository, never()).save(any());
    }
}
