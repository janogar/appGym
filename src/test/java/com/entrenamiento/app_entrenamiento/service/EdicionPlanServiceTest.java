package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import com.entrenamiento.app_entrenamiento.dto.AgregarEjercicioRequest;
import com.entrenamiento.app_entrenamiento.dto.MoverEjercicioRequest;
import com.entrenamiento.app_entrenamiento.dto.MoverEjercicioRequest.Direccion;
import com.entrenamiento.app_entrenamiento.dto.RenombrarDiaRequest;
import com.entrenamiento.app_entrenamiento.dto.SemanaResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.EjercicioEntrenamiento;
import com.entrenamiento.app_entrenamiento.model.Entrenamiento;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.SemanaEntrenamiento;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.EntrenamientoRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EdicionPlanServiceTest {

    private static final int JUGADOR_ID = 10;

    @Mock
    private AccesoJugadorService accesoJugadorService;

    @Mock
    private PlanService planService;

    @Mock
    private SemanaEntrenamientoService semanaEntrenamientoService;

    @Mock
    private EntrenamientoRepository entrenamientoRepository;

    @Mock
    private EjercicioRepository ejercicioRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private EdicionPlanService service;

    private final UsuarioAutenticado entrenador = new UsuarioAutenticado(1, Rol.ENTRENADOR);

    // Día 1 con tres ejercicios del día: ids 101, 102 y 103, en ese orden.
    private Entrenamiento dia1;

    @BeforeEach
    void preparar() {
        dia1 = new Entrenamiento(1, "Día 1");
        for (int id = 101; id <= 103; id++) {
            dia1.agregarEjercicio(ejercicioDelDia(id));
        }
        when(entrenamientoRepository.findByJugadorIdAndDia(JUGADOR_ID, 1)).thenReturn(Optional.of(dia1));
        when(entrenamientoRepository.findByJugadorIdAndDia(JUGADOR_ID, 9)).thenReturn(Optional.empty());
        when(entrenamientoRepository.save(any(Entrenamiento.class))).thenAnswer(i -> i.getArgument(0));
    }

    private static EjercicioEntrenamiento ejercicioDelDia(int id) {
        EjercicioEntrenamiento delDia = new EjercicioEntrenamiento(new Ejercicio(id, "Ejercicio " + id, "P"));
        ReflectionTestUtils.setField(delDia, "id", id);
        return delDia;
    }

    private List<Integer> orden() {
        return dia1.getEjercicios().stream().map(EjercicioEntrenamiento::getId).toList();
    }

    // ---------- acceso ----------

    @Test
    void sinEscrituraDelPlanNoTocaLosRepositorios() {
        doThrow(new AccesoDenegadoException("no"))
                .when(accesoJugadorService).verificarEscrituraPlan(entrenador, JUGADOR_ID);

        assertThatThrownBy(() -> service.renombrarDia(entrenador, JUGADOR_ID, 1, new RenombrarDiaRequest("X")))
                .isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> service.nuevaSemana(entrenador, JUGADOR_ID))
                .isInstanceOf(AccesoDenegadoException.class);

        verifyNoInteractions(entrenamientoRepository, ejercicioRepository, usuarioRepository,
                semanaEntrenamientoService);
    }

    // ---------- renombrar ----------

    @Test
    void renombrarGuardaElNombreConTrim() {
        service.renombrarDia(entrenador, JUGADOR_ID, 1, new RenombrarDiaRequest("  Piernas  "));

        assertThat(dia1.getNombre()).isEqualTo("Piernas");
        verify(entrenamientoRepository).save(dia1);
        verify(planService).obtenerDia(entrenador, JUGADOR_ID, 1);
    }

    @Test
    void renombrarConNombreEnBlancoOVacioDa400SinGuardar() {
        assertThatThrownBy(() -> service.renombrarDia(entrenador, JUGADOR_ID, 1, new RenombrarDiaRequest("   ")))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.renombrarDia(entrenador, JUGADOR_ID, 1, new RenombrarDiaRequest(null)))
                .isInstanceOf(DatosInvalidosException.class);

        assertThat(dia1.getNombre()).isEqualTo("Día 1");
        verify(entrenamientoRepository, never()).save(any());
    }

    @Test
    void renombrarUnDiaInexistenteDa404() {
        assertThatThrownBy(() -> service.renombrarDia(entrenador, JUGADOR_ID, 9, new RenombrarDiaRequest("X")))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    // ---------- agregar ----------

    @Test
    void agregarPoneElEjercicioAlFinal() {
        Ejercicio nuevo = new Ejercicio(7, "Remo", "P");
        when(ejercicioRepository.findById(7)).thenReturn(Optional.of(nuevo));

        service.agregarEjercicio(entrenador, JUGADOR_ID, 1, new AgregarEjercicioRequest(7));

        assertThat(dia1.getEjercicios()).hasSize(4);
        assertThat(dia1.getEjercicios().get(3).getEjercicio()).isSameAs(nuevo);
        verify(entrenamientoRepository).save(dia1);
    }

    @Test
    void agregarUnEjercicioInexistenteDa404() {
        when(ejercicioRepository.findById(anyInt())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.agregarEjercicio(entrenador, JUGADOR_ID, 1, new AgregarEjercicioRequest(99)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThat(dia1.getEjercicios()).hasSize(3);
    }

    @Test
    void agregarAUnDiaInexistenteDa404() {
        when(ejercicioRepository.findById(7)).thenReturn(Optional.of(new Ejercicio(7, "Remo", "P")));

        assertThatThrownBy(() -> service.agregarEjercicio(entrenador, JUGADOR_ID, 9, new AgregarEjercicioRequest(7)))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    // ---------- quitar ----------

    @Test
    void quitarSacaElEjercicioDelDia() {
        service.quitarEjercicio(entrenador, JUGADOR_ID, 1, 102);

        assertThat(orden()).containsExactly(101, 103);
        verify(entrenamientoRepository).save(dia1);
    }

    @Test
    void quitarUnEjercicioQueNoEstaEnElDiaDa404() {
        assertThatThrownBy(() -> service.quitarEjercicio(entrenador, JUGADOR_ID, 1, 555))
                .isInstanceOf(RecursoNoEncontradoException.class);
        verify(entrenamientoRepository, never()).save(any());
    }

    // ---------- mover ----------

    @Test
    void moverArribaYAbajoIntercambia() {
        service.moverEjercicio(entrenador, JUGADOR_ID, 1, 102, new MoverEjercicioRequest(Direccion.ARRIBA));
        assertThat(orden()).containsExactly(102, 101, 103);

        service.moverEjercicio(entrenador, JUGADOR_ID, 1, 102, new MoverEjercicioRequest(Direccion.ABAJO));
        assertThat(orden()).containsExactly(101, 102, 103);
    }

    @Test
    void elPrimeroNoSubeYElUltimoNoBajaSinError() {
        service.moverEjercicio(entrenador, JUGADOR_ID, 1, 101, new MoverEjercicioRequest(Direccion.ARRIBA));
        service.moverEjercicio(entrenador, JUGADOR_ID, 1, 103, new MoverEjercicioRequest(Direccion.ABAJO));

        assertThat(orden()).containsExactly(101, 102, 103);
        verify(entrenamientoRepository, never()).save(any());
        verify(planService, times(2)).obtenerDia(entrenador, JUGADOR_ID, 1);
    }

    @Test
    void moverUnEjercicioQueNoEstaEnElDiaDa404() {
        assertThatThrownBy(() -> service.moverEjercicio(
                entrenador, JUGADOR_ID, 1, 555, new MoverEjercicioRequest(Direccion.ARRIBA)))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    // ---------- nueva semana ----------

    @Test
    void nuevaSemanaDelegaYMapea() {
        Usuario jugador = new Usuario("Jugador", "j@test", "hash", Rol.JUGADOR, true);
        when(usuarioRepository.findById(JUGADOR_ID)).thenReturn(Optional.of(jugador));
        LocalDate hoy = LocalDate.now();
        when(semanaEntrenamientoService.iniciarNuevaSemana(jugador))
                .thenReturn(new SemanaEntrenamiento(3, hoy, hoy.plusDays(6), jugador));

        SemanaResponse semana = service.nuevaSemana(entrenador, JUGADOR_ID);

        assertThat(semana).isEqualTo(new SemanaResponse(3, hoy, hoy.plusDays(6), true));
    }
}
