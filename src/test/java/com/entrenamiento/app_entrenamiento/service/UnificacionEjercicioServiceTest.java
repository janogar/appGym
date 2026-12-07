package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import com.entrenamiento.app_entrenamiento.dto.EjercicioResponse;
import com.entrenamiento.app_entrenamiento.dto.UnificacionEjercicioResponse;
import com.entrenamiento.app_entrenamiento.dto.UnificarEjercicioRequest;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;
import com.entrenamiento.app_entrenamiento.repository.ClipTecnicaRepository;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository;
import com.entrenamiento.app_entrenamiento.repository.PlantillaRepository;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSeriePlanRepository;
import com.entrenamiento.app_entrenamiento.repository.VocabularioEntrenadorRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

// Unificar ejercicios (decisiones 19 y 81).
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UnificacionEjercicioServiceTest {

    @Mock private EjercicioRepository ejercicioRepository;
    @Mock private PlantillaRepository plantillaRepository;
    @Mock private PlanAsignadoRepository planAsignadoRepository;
    @Mock private ResultadoSeriePlanRepository resultadoRepository;
    @Mock private RegistroRMRepository registroRMRepository;
    @Mock private VocabularioEntrenadorRepository vocabularioRepository;
    @Mock private ClipTecnicaRepository clipRepository;
    @Mock private AuditoriaService auditoriaService;

    @InjectMocks
    private UnificacionEjercicioService service;

    private final UsuarioAutenticado admin = new UsuarioAutenticado(99, Rol.ADMIN);

    private Ejercicio duplicado;
    private Ejercicio queda;

    @BeforeEach
    void preparar() {
        duplicado = new Ejercicio(5, "Sentadilla", "P");
        queda = new Ejercicio(7, "Sentadilla trasera", "P");
        when(ejercicioRepository.findById(5)).thenReturn(Optional.of(duplicado));
        when(ejercicioRepository.findById(7)).thenReturn(Optional.of(queda));
        when(plantillaRepository.unificarEjercicio(5, 7)).thenReturn(1);
        when(plantillaRepository.unificarEjercicioBase(5, 7)).thenReturn(2);
        when(planAsignadoRepository.unificarEjercicio(5, 7)).thenReturn(3);
        when(planAsignadoRepository.unificarEjercicioBase(5, 7)).thenReturn(4);
        when(resultadoRepository.unificarEjercicio(5, 7)).thenReturn(5);
        when(registroRMRepository.unificarEjercicio(5, 7)).thenReturn(6);
    }

    private UnificacionEjercicioResponse unificar(UsuarioAutenticado como, int id, Integer quedaId) {
        return service.unificar(como, id, new UnificarEjercicioRequest(quedaId));
    }

    private void sinCambios() {
        assertThat(duplicado.isActivo()).isTrue();
        verifyNoInteractions(plantillaRepository, planAsignadoRepository, resultadoRepository,
                registroRMRepository, vocabularioRepository, clipRepository, auditoriaService);
    }

    @Test
    void elAdminUnificaLasSeisReferenciasDesactivaElDuplicadoYAudita() {
        UnificacionEjercicioResponse respuesta = unificar(admin, 5, 7);

        assertThat(respuesta).isEqualTo(new UnificacionEjercicioResponse(
                new EjercicioResponse(7, "Sentadilla trasera", "P", true, null, null, null, null, null, null, null),
                1, 2, 3, 4, 5, 6));
        assertThat(duplicado.isActivo()).isFalse();
        assertThat(duplicado.getNombre()).isEqualTo("Sentadilla");
        assertThat(queda.isActivo()).isTrue();
        assertThat(queda.getNombre()).isEqualTo("Sentadilla trasera");
        verify(plantillaRepository).unificarEjercicio(5, 7);
        verify(plantillaRepository).unificarEjercicioBase(5, 7);
        verify(planAsignadoRepository).unificarEjercicio(5, 7);
        verify(planAsignadoRepository).unificarEjercicioBase(5, 7);
        verify(resultadoRepository).unificarEjercicio(5, 7);
        verify(registroRMRepository).unificarEjercicio(5, 7);
        verify(ejercicioRepository).limpiarRmBaseAlUnificar(5, 7);
        verify(ejercicioRepository).unificarRmBase(5, 7);
        verify(ejercicioRepository).limpiarRmEstimadoAlUnificar(5, 7);
        verify(ejercicioRepository).unificarRmEstimadoDe(5, 7);
        verify(vocabularioRepository).sumarAlUnificar(5, 7);
        verify(vocabularioRepository).borrarDuplicadosAlUnificar(5, 7);
        verify(vocabularioRepository).unificarEjercicio(5, 7);
        verify(vocabularioRepository).borrarExactosAlUnificar(7, "sentadilla trasera");
        verify(clipRepository).unificarEjercicio(5, 7);
        verify(auditoriaService).registrar(TipoEventoAuditoria.UNIFICACION_EJERCICIO, 99, 99,
                "Ejercicio 5 (Sentadilla) unificado en 7 (Sentadilla trasera)");
    }

    @Test
    void siElQueQuedaApuntabaAlDuplicadoLimpiaSuReferencia() {
        queda.setRmBase(duplicado);
        queda.setRmEstimadoDe(duplicado);
        queda.setRmEstimadoPorcentaje(80.0);

        UnificacionEjercicioResponse respuesta = unificar(admin, 5, 7);

        assertThat(respuesta.ejercicio().rmBaseId()).isNull();
        assertThat(respuesta.ejercicio().rmEstimadoDeId()).isNull();
        assertThat(respuesta.ejercicio().rmEstimadoPorcentaje()).isNull();
        verify(ejercicioRepository).limpiarRmBaseAlUnificar(5, 7);
        verify(ejercicioRepository).unificarRmBase(5, 7);
        verify(ejercicioRepository).limpiarRmEstimadoAlUnificar(5, 7);
        verify(ejercicioRepository).unificarRmEstimadoDe(5, 7);
    }

    // La desactivación va antes de los UPDATE: el primero la baja a la base
    // antes de vaciar el contexto de persistencia.
    @Test
    void elDuplicadoSeDesactivaAntesDeLosUpdate() {
        InOrder orden = inOrder(plantillaRepository, clipRepository, auditoriaService);
        when(plantillaRepository.unificarEjercicio(5, 7)).thenAnswer(i -> {
            assertThat(duplicado.isActivo()).isFalse();
            return 1;
        });
        when(clipRepository.unificarEjercicio(5, 7)).thenAnswer(i -> {
            assertThat(duplicado.isActivo()).isFalse();
            return 1;
        });

        unificar(admin, 5, 7);

        orden.verify(plantillaRepository).unificarEjercicio(5, 7);
        orden.verify(clipRepository).unificarEjercicio(5, 7);
        orden.verify(auditoriaService).registrar(TipoEventoAuditoria.UNIFICACION_EJERCICIO, 99, 99,
                "Ejercicio 5 (Sentadilla) unificado en 7 (Sentadilla trasera)");
    }

    @Test
    void unDuplicadoYaDesactivadoTambienSeUnifica() {
        duplicado.setActivo(false);

        assertThat(unificar(admin, 5, 7).ejercicio().id()).isEqualTo(7);
        assertThat(duplicado.isActivo()).isFalse();
        verify(auditoriaService).registrar(TipoEventoAuditoria.UNIFICACION_EJERCICIO, 99, 99,
                "Ejercicio 5 (Sentadilla) unificado en 7 (Sentadilla trasera)");
    }

    @Test
    void soloElAdminUnifica() {
        for (UsuarioAutenticado usuario : List.of(
                new UsuarioAutenticado(1, Rol.ENTRENADOR), new UsuarioAutenticado(10, Rol.JUGADOR))) {
            assertThatThrownBy(() -> unificar(usuario, 5, 7)).isInstanceOf(AccesoDenegadoException.class);
        }
        verify(ejercicioRepository, never()).findById(anyInt());
        sinCambios();
    }

    @Test
    void sinEjercicioQuedaOElMismoLanzaDatosInvalidos() {
        assertThatThrownBy(() -> unificar(admin, 5, null))
                .isInstanceOf(DatosInvalidosException.class)
                .hasMessage("Indica el ejercicio que queda.");
        assertThatThrownBy(() -> service.unificar(admin, 5, null))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> unificar(admin, 5, 5))
                .isInstanceOf(DatosInvalidosException.class)
                .hasMessage("Un ejercicio no se unifica consigo mismo.");
        sinCambios();
    }

    @Test
    void unoInexistenteLanzaNoEncontrado() {
        when(ejercicioRepository.findById(8)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> unificar(admin, 8, 7)).isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> unificar(admin, 5, 8)).isInstanceOf(RecursoNoEncontradoException.class);
        sinCambios();
    }

    @Test
    void elQueQuedaDesactivadoLanzaConflicto() {
        queda.setActivo(false);

        assertThatThrownBy(() -> unificar(admin, 5, 7))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("El ejercicio que queda está desactivado.");
        sinCambios();
    }

    @Test
    void elDetalleSeCortaALos255Caracteres() {
        Ejercicio largo = new Ejercicio(8, "x".repeat(300), "P");

        assertThat(UnificacionEjercicioService.detalle(largo, queda))
                .hasSize(255).startsWith("Ejercicio 8 (xxx");
    }
}
