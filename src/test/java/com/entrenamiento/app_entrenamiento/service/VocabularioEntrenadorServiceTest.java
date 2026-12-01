package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.entrenamiento.app_entrenamiento.dto.CrearPlantillaRequest;
import com.entrenamiento.app_entrenamiento.dto.VocabularioEntrenadorResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.model.VocabularioEntrenador;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.repository.VocabularioEntrenadorRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

@ExtendWith(MockitoExtension.class)
class VocabularioEntrenadorServiceTest {

    private static final Instant AHORA = Instant.parse("2026-12-01T15:00:00Z");

    @Mock private VocabularioEntrenadorRepository repository;
    @Mock private UsuarioRepository usuarios;

    private VocabularioEntrenadorService service;
    private Usuario entrenadorUsuario;
    private Ejercicio sentadilla;
    private Ejercicio arranque;
    private final UsuarioAutenticado entrenador = new UsuarioAutenticado(10, Rol.ENTRENADOR);

    @BeforeEach
    void preparar() {
        service = new VocabularioEntrenadorService(
                repository, usuarios, Clock.fixed(AHORA, ZoneId.of("America/Argentina/Buenos_Aires")));
        entrenadorUsuario = new Usuario("Ent", "ent@test", "h", Rol.ENTRENADOR, true);
        ReflectionTestUtils.setField(entrenadorUsuario, "id", 10);
        sentadilla = new Ejercicio(1, "Sentadilla", "P");
        arranque = new Ejercicio(2, "Arranque de potencia", "P");
    }

    @Test
    void normalizaSinTildesMayusculasNiEspaciosDeMas() {
        assertThat(VocabularioEntrenadorService.normalizar("  SentadílA   atrás ")).isEqualTo("sentadila atras");
        assertThat(VocabularioEntrenadorService.normalizar(null)).isEmpty();
        assertThat(VocabularioEntrenadorService.normalizar("   ")).isEmpty();
    }

    @Test
    void registraUnaConfirmacionNuevaYIncrementaLaExistente() {
        when(repository.findByEntrenadorIdAndTexto(10, "sentadila")).thenReturn(List.of());
        when(usuarios.getReferenceById(10)).thenReturn(entrenadorUsuario);

        service.registrarConfirmacion(10, " Sentadíla ", sentadilla);

        ArgumentCaptor<VocabularioEntrenador> captor = ArgumentCaptor.forClass(VocabularioEntrenador.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getTexto()).isEqualTo("sentadila");
        assertThat(captor.getValue().getEjercicio()).isSameAs(sentadilla);
        assertThat(captor.getValue().getConfirmaciones()).isEqualTo(1);
        assertThat(captor.getValue().getActualizadoEn()).isEqualTo(AHORA);

        VocabularioEntrenador existente = captor.getValue();
        when(repository.findByEntrenadorIdAndTexto(10, "sentadila")).thenReturn(List.of(existente));

        service.registrarConfirmacion(10, "SENTADILA", sentadilla);

        assertThat(existente.getConfirmaciones()).isEqualTo(2);
        assertThat(existente.getActualizadoEn()).isEqualTo(AHORA.plusMillis(1));
    }

    @Test
    void correccionConOtroEjercicioGarantizaActualizadoEnPosterior() {
        VocabularioEntrenador previo = new VocabularioEntrenador(entrenadorUsuario, "arr", sentadilla, AHORA);
        when(repository.findByEntrenadorIdAndTexto(10, "arr")).thenReturn(List.of(previo));
        when(usuarios.getReferenceById(10)).thenReturn(entrenadorUsuario);

        service.registrarConfirmacion(10, "arr", arranque);

        ArgumentCaptor<VocabularioEntrenador> captor = ArgumentCaptor.forClass(VocabularioEntrenador.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getActualizadoEn()).isAfter(previo.getActualizadoEn());
    }

    @Test
    void ignoraExactosBlancosLargoExcesivoODesactivados() {
        Ejercicio apagado = new Ejercicio(3, "Prensa", "P");
        apagado.setActivo(false);

        service.registrarConfirmacion(10, null, sentadilla);
        service.registrarConfirmacion(10, "   ", sentadilla);
        service.registrarConfirmacion(10, "x".repeat(256), sentadilla);
        service.registrarConfirmacion(10, "Sentadilla", sentadilla);
        service.registrarConfirmacion(10, " sentadílla ", sentadilla);
        service.registrarConfirmacion(10, "prensa corta", apagado);
        service.registrarConfirmacion(10, "arr", null);

        verifyNoInteractions(repository, usuarios);
    }

    @Test
    void registrarConfirmacionesDeduplicaElMismoParEnUnMismoDia() {
        when(repository.findByEntrenadorIdAndTexto(10, "sentadila")).thenReturn(List.of());
        when(usuarios.getReferenceById(10)).thenReturn(entrenadorUsuario);

        List<CrearPlantillaRequest.Ejercicio> items = List.of(
                new CrearPlantillaRequest.Ejercicio(1, null, List.of(), null, "Sentadila"),
                new CrearPlantillaRequest.Ejercicio(1, null, List.of(), null, " sentadíla "),
                new CrearPlantillaRequest.Ejercicio(2, null, List.of(), null, null));

        service.registrarConfirmaciones(10, items, Map.of(1, sentadilla, 2, arranque));

        verify(repository).save(any(VocabularioEntrenador.class));
    }

    @Test
    void listarYBorrarCompruebanRolEntrenadorYPropiedad() {
        VocabularioEntrenador entrada = new VocabularioEntrenador(entrenadorUsuario, "arr", arranque, AHORA);
        ReflectionTestUtils.setField(entrada, "id", 7);
        when(repository.listarDelEntrenador(10)).thenReturn(List.of(entrada));

        List<VocabularioEntrenadorResponse> lista = service.listar(entrenador);
        assertThat(lista).containsExactly(new VocabularioEntrenadorResponse(
                7, "arr", 2, "Arranque de potencia", true, 1, AHORA));

        when(repository.findByIdAndEntrenadorId(7, 10)).thenReturn(Optional.of(entrada));
        service.borrar(entrenador, 7);
        verify(repository).delete(entrada);

        when(repository.findByIdAndEntrenadorId(99, 10)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.borrar(entrenador, 99)).isInstanceOf(RecursoNoEncontradoException.class);

        for (Rol ajeno : List.of(Rol.ADMIN, Rol.JUGADOR)) {
            UsuarioAutenticado otro = new UsuarioAutenticado(10, ajeno);
            assertThatThrownBy(() -> service.listar(otro)).isInstanceOf(AccesoDenegadoException.class);
            assertThatThrownBy(() -> service.borrar(otro, 7)).isInstanceOf(AccesoDenegadoException.class);
        }
        verify(repository, never()).deleteById(any());
    }
}
