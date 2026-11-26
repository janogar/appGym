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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import com.entrenamiento.app_entrenamiento.dto.AgregarEjercicioRequest;
import com.entrenamiento.app_entrenamiento.dto.ConfiguracionEjercicioRequest;
import com.entrenamiento.app_entrenamiento.dto.ConfiguracionEjercicioRequest.BloqueRequest;
import com.entrenamiento.app_entrenamiento.dto.ConfiguracionEjercicioRequest.Modo;
import com.entrenamiento.app_entrenamiento.dto.ConfiguracionEjercicioRequest.SerieRequest;
import com.entrenamiento.app_entrenamiento.dto.MoverEjercicioRequest;
import com.entrenamiento.app_entrenamiento.dto.MoverEjercicioRequest.Direccion;
import com.entrenamiento.app_entrenamiento.dto.RenombrarDiaRequest;
import com.entrenamiento.app_entrenamiento.dto.SemanaResponse;
import com.entrenamiento.app_entrenamiento.model.BloqueCarga;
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

    // ---------- configurar ejercicio ----------

    private static ConfiguracionEjercicioRequest configuracion(String observacion, BloqueRequest... bloques) {
        return new ConfiguracionEjercicioRequest(observacion, List.of(bloques));
    }

    private static BloqueRequest bloque(Modo modo, Double porcentaje, SerieRequest... series) {
        return new BloqueRequest(modo, porcentaje, List.of(series));
    }

    private static SerieRequest reps(Integer repeticiones) {
        return new SerieRequest(repeticiones, null, null);
    }

    private static SerieRequest combinada(Integer parte1, Integer parte2) {
        return new SerieRequest(parte1, parte2, null);
    }

    private static SerieRequest segundos(Integer segundos) {
        return new SerieRequest(null, null, segundos);
    }

    private static SerieRequest serieDelModo(Modo modo) {
        return switch (modo) {
            case REPETICIONES -> reps(5);
            case COMBINADAS -> combinada(3, 2);
            case SEGUNDOS -> segundos(30);
        };
    }

    private EjercicioEntrenamiento delDia(int id) {
        return dia1.obtenerEjercicio(id);
    }

    @ParameterizedTest
    @EnumSource(Modo.class)
    void configurarGuardaElBloqueSegunElModo(Modo modo) {
        service.configurarEjercicio(entrenador, JUGADOR_ID, 1, 101,
                configuracion("x", bloque(modo, 80.0, serieDelModo(modo), serieDelModo(modo))));

        List<BloqueCarga> bloques = delDia(101).getBloques();
        assertThat(bloques).hasSize(1);
        BloqueCarga bloque = bloques.get(0);
        assertThat(bloque.getNumeroBloque()).isEqualTo(1);
        assertThat(bloque.getPorcentajeRM()).isEqualTo(0.8);
        assertThat(bloque.isUsaSegundos()).isEqualTo(modo == Modo.SEGUNDOS);
        assertThat(bloque.isRepeticionesCombinadas()).isEqualTo(modo == Modo.COMBINADAS);
        switch (modo) {
            case REPETICIONES -> {
                assertThat(bloque.getRepeticiones()).containsExactly(5, 5);
                assertThat(bloque.getRepeticionesParte2()).isEmpty();
                assertThat(bloque.getSegundos()).isEmpty();
            }
            case COMBINADAS -> {
                assertThat(bloque.getRepeticiones()).containsExactly(3, 3);
                assertThat(bloque.getRepeticionesParte2()).containsExactly(2, 2);
                assertThat(bloque.getSegundos()).isEmpty();
            }
            case SEGUNDOS -> {
                assertThat(bloque.getRepeticiones()).isEmpty();
                assertThat(bloque.getSegundos()).containsExactly(30, 30);
            }
        }
        verify(entrenamientoRepository).save(dia1);
        verify(planService).obtenerDia(entrenador, JUGADOR_ID, 1);
    }

    @Test
    void configurarIgnoraElPorcentajeSiElTipoNoEsP() {
        EjercicioEntrenamiento sinRM = new EjercicioEntrenamiento(new Ejercicio(104, "Plancha", "C"));
        ReflectionTestUtils.setField(sinRM, "id", 104);
        dia1.agregarEjercicio(sinRM);

        service.configurarEjercicio(entrenador, JUGADOR_ID, 1, 104,
                configuracion(null, bloque(Modo.REPETICIONES, 80.0, reps(10))));

        assertThat(sinRM.getBloques().get(0).getPorcentajeRM()).isZero();
    }

    @Test
    void configurarSinPorcentajeGuarda0() {
        service.configurarEjercicio(entrenador, JUGADOR_ID, 1, 101,
                configuracion(null, bloque(Modo.REPETICIONES, null, reps(10))));

        assertThat(delDia(101).getBloques().get(0).getPorcentajeRM()).isZero();
    }

    @Test
    void configurarOmiteLosBloquesSinDatosYNumeraSeguido() {
        service.configurarEjercicio(entrenador, JUGADOR_ID, 1, 101, configuracion(null,
                bloque(Modo.REPETICIONES, 70.0, reps(8)),
                bloque(Modo.COMBINADAS, 75.0, combinada(0, 0), combinada(null, null)),
                bloque(Modo.SEGUNDOS, 0.0),
                bloque(Modo.REPETICIONES, 80.0, reps(5))));

        List<BloqueCarga> bloques = delDia(101).getBloques();
        assertThat(bloques).extracting(BloqueCarga::getNumeroBloque).containsExactly(1, 2);
        assertThat(bloques).extracting(BloqueCarga::getPorcentajeRM).containsExactly(0.7, 0.8);
    }

    @Test
    void configurarReemplazaLosBloquesYGuardaLaObservacionConTrim() {
        service.configurarEjercicio(entrenador, JUGADOR_ID, 1, 101, configuracion(null,
                bloque(Modo.REPETICIONES, 70.0, reps(8)), bloque(Modo.REPETICIONES, 75.0, reps(6))));

        service.configurarEjercicio(entrenador, JUGADOR_ID, 1, 101,
                configuracion("  lento  ", bloque(Modo.SEGUNDOS, null, segundos(20))));

        EjercicioEntrenamiento ejercicio = delDia(101);
        assertThat(ejercicio.getObservacion()).isEqualTo("lento");
        assertThat(ejercicio.getBloques()).hasSize(1);
        assertThat(ejercicio.getBloques().get(0).getSegundos()).containsExactly(20);
    }

    @Test
    void configurarConObservacionNulaGuardaVacio() {
        service.configurarEjercicio(entrenador, JUGADOR_ID, 1, 101, configuracion(null));

        assertThat(delDia(101).getObservacion()).isEmpty();
        assertThat(delDia(101).getBloques()).isEmpty();
    }

    @Test
    void unaCombinadaConUnaParteEn0Da400SinTocarNada() {
        service.configurarEjercicio(entrenador, JUGADOR_ID, 1, 101,
                configuracion("antes", bloque(Modo.REPETICIONES, 70.0, reps(8))));

        assertThatThrownBy(() -> service.configurarEjercicio(entrenador, JUGADOR_ID, 1, 101,
                configuracion("después", bloque(Modo.COMBINADAS, 80.0, combinada(3, 2), combinada(3, 0)))))
                .isInstanceOf(DatosInvalidosException.class);

        assertThat(delDia(101).getObservacion()).isEqualTo("antes");
        assertThat(delDia(101).getBloques().get(0).getRepeticiones()).containsExactly(8);
        verify(entrenamientoRepository, times(1)).save(dia1);
    }

    @Test
    void unaSerieEn0OVaciaDentroDeUnBloqueConDatosDa400() {
        assertThatThrownBy(() -> service.configurarEjercicio(entrenador, JUGADOR_ID, 1, 101,
                configuracion(null, bloque(Modo.REPETICIONES, 80.0, reps(5), reps(0)))))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.configurarEjercicio(entrenador, JUGADOR_ID, 1, 101,
                configuracion(null, bloque(Modo.SEGUNDOS, null, segundos(30), segundos(null)))))
                .isInstanceOf(DatosInvalidosException.class);

        verify(entrenamientoRepository, never()).save(any());
    }

    @Test
    void unCampoDeOtroModoDa400() {
        assertThatThrownBy(() -> service.configurarEjercicio(entrenador, JUGADOR_ID, 1, 101,
                configuracion(null, bloque(Modo.REPETICIONES, 80.0, combinada(5, 2)))))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.configurarEjercicio(entrenador, JUGADOR_ID, 1, 101,
                configuracion(null, bloque(Modo.SEGUNDOS, null, new SerieRequest(5, null, 30)))))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.configurarEjercicio(entrenador, JUGADOR_ID, 1, 101,
                configuracion(null, bloque(Modo.COMBINADAS, null, new SerieRequest(3, 2, 30)))))
                .isInstanceOf(DatosInvalidosException.class);

        verify(entrenamientoRepository, never()).save(any());
    }

    @Test
    void configurarEnUnDiaOEjercicioInexistenteDa404() {
        ConfiguracionEjercicioRequest request = configuracion(null, bloque(Modo.REPETICIONES, null, reps(5)));

        assertThatThrownBy(() -> service.configurarEjercicio(entrenador, JUGADOR_ID, 9, 101, request))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.configurarEjercicio(entrenador, JUGADOR_ID, 1, 555, request))
                .isInstanceOf(RecursoNoEncontradoException.class);

        verify(entrenamientoRepository, never()).save(any());
    }

    @Test
    void configurarSinEscrituraDelPlanNoTocaLosRepositorios() {
        doThrow(new AccesoDenegadoException("no"))
                .when(accesoJugadorService).verificarEscrituraPlan(entrenador, JUGADOR_ID);

        assertThatThrownBy(() -> service.configurarEjercicio(entrenador, JUGADOR_ID, 1, 101,
                configuracion(null, bloque(Modo.REPETICIONES, null, reps(5)))))
                .isInstanceOf(AccesoDenegadoException.class);

        verifyNoInteractions(entrenamientoRepository, planService);
    }
}
