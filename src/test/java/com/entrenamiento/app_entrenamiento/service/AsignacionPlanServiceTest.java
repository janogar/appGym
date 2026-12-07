package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import com.entrenamiento.app_entrenamiento.dto.AsignarPlantillaRequest;
import com.entrenamiento.app_entrenamiento.dto.PlanAsignadoResumenResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoEjercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSemana;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSerie;
import com.entrenamiento.app_entrenamiento.model.Plantilla;
import com.entrenamiento.app_entrenamiento.model.PlantillaDia;
import com.entrenamiento.app_entrenamiento.model.PlantillaEjercicio;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoCarga;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository;
import com.entrenamiento.app_entrenamiento.repository.PlantillaRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AsignacionPlanServiceTest {

    private static final int ENTRENADOR_ID = 1;
    private static final int OTRO_ENTRENADOR_ID = 2;
    private static final int JUGADOR_ID = 20;
    private static final int OTRO_JUGADOR_ID = 21;
    private static final int JUGADOR_AJENO_ID = 22;
    private static final int INEXISTENTE_ID = 99;
    private static final int PLANTILLA_ID = 50;
    private static final LocalDate INICIO = LocalDate.of(2026, 12, 7);

    @Mock
    private PlantillaRepository plantillas;

    @Mock
    private PlanAsignadoRepository planes;

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private AccesoJugadorService acceso;

    @Mock
    private AvisoService avisos;

    @InjectMocks
    private AsignacionPlanService service;

    private final UsuarioAutenticado entrenador = new UsuarioAutenticado(ENTRENADOR_ID, Rol.ENTRENADOR);
    private final UsuarioAutenticado otroEntrenador = new UsuarioAutenticado(OTRO_ENTRENADOR_ID, Rol.ENTRENADOR);
    private final UsuarioAutenticado admin = new UsuarioAutenticado(3, Rol.ADMIN);
    private final UsuarioAutenticado jugador = new UsuarioAutenticado(JUGADOR_ID, Rol.JUGADOR);

    private Ejercicio sentadilla;
    private Ejercicio prensa;
    private Plantilla plantilla;

    @BeforeEach
    void preparar() {
        Usuario entrenadorEntidad = usuario(ENTRENADOR_ID, Rol.ENTRENADOR);
        sentadilla = new Ejercicio(10, "Sentadilla", "P");
        prensa = new Ejercicio(11, "Prensa", "P");
        plantilla = plantillaDe(entrenadorEntidad);

        when(plantillas.findById(PLANTILLA_ID)).thenReturn(Optional.of(plantilla));
        when(usuarios.getReferenceById(anyInt())).thenAnswer(i -> usuario(i.getArgument(0), Rol.JUGADOR));
        when(planes.findByJugadorIdAndActivoTrue(anyInt())).thenReturn(Optional.empty());
        when(planes.save(any(PlanAsignado.class))).thenAnswer(i -> i.getArgument(0));
        doThrow(new AccesoDenegadoException("No tenés acceso a este jugador"))
                .when(acceso).verificarEscrituraPlan(entrenador, JUGADOR_AJENO_ID);
        doThrow(new RecursoNoEncontradoException("Jugador no encontrado"))
                .when(acceso).verificarEscrituraPlan(entrenador, INEXISTENTE_ID);
    }

    private static Usuario usuario(int id, Rol rol) {
        Usuario usuario = new Usuario("U" + id, "u" + id + "@test", "hash", rol, true);
        ReflectionTestUtils.setField(usuario, "id", id);
        return usuario;
    }

    // Dos semanas. Semana 1: día 3 "Fuerza" con la sentadilla (observación y
    // una serie de cada tipo de carga) y la prensa sin series; día 5 vacío.
    // Semana 2: día 1 vacío.
    private Plantilla plantillaDe(Usuario dueno) {
        Plantilla nueva = new Plantilla(dueno, "Pretemporada", Instant.parse("2026-11-27T10:00:00Z"));
        ReflectionTestUtils.setField(nueva, "id", PLANTILLA_ID);
        PlantillaDia dia = nueva.agregarSemana(1).agregarDia(3, "Fuerza");
        PlantillaEjercicio delDia = dia.agregarEjercicio(sentadilla, 1, "Bajar lento");
        delDia.agregarSerie(1, TipoCarga.PORCENTAJE_RM, 8, null, null, 75.0, null, prensa);
        delDia.agregarSerie(2, TipoCarga.KILOS_FIJOS, 5, 3, null, null, 40.0, null);
        delDia.agregarSerie(3, TipoCarga.SIN_CARGA, null, null, 30, null, null, null);
        dia.agregarEjercicio(prensa, 2, null);
        nueva.getSemanas().get(0).agregarDia(5, null);
        nueva.agregarSemana(2).agregarDia(1, null);
        return nueva;
    }

    private static AsignarPlantillaRequest pedido(Integer... jugadorIds) {
        return new AsignarPlantillaRequest(List.of(jugadorIds), INICIO);
    }

    private PlanAsignado guardado() {
        ArgumentCaptor<PlanAsignado> captor = ArgumentCaptor.forClass(PlanAsignado.class);
        verify(planes).save(captor.capture());
        return captor.getValue();
    }

    private void sinCambios() {
        verify(planes, never()).save(any());
        verify(planes, never()).findByJugadorIdAndActivoTrue(anyInt());
    }

    @Test
    void copiaLaPlantillaCompletaConLasFechasDeCadaDia() {
        List<PlanAsignadoResumenResponse> response = service.asignar(entrenador, PLANTILLA_ID, pedido(JUGADOR_ID));

        PlanAsignado plan = guardado();
        assertThat(plan.getJugador().getId()).isEqualTo(JUGADOR_ID);
        assertThat(plan.getPlantillaId()).isEqualTo(PLANTILLA_ID);
        assertThat(plan.getNombre()).isEqualTo("Pretemporada");
        assertThat(plan.getFechaInicio()).isEqualTo(INICIO);
        assertThat(plan.isActivo()).isTrue();
        assertThat(plan.getAsignadoEn()).isNotNull();
        assertThat(plan.getSemanas()).extracting(PlanAsignadoSemana::getNumero).containsExactly(1, 2);

        PlanAsignadoSemana semana1 = plan.getSemanas().get(0);
        assertThat(semana1.getDias()).extracting(PlanAsignadoDia::getNumero).containsExactly(3, 5);
        assertThat(semana1.getDias()).extracting(PlanAsignadoDia::getFechaOriginal)
                .containsExactly(LocalDate.of(2026, 12, 9), LocalDate.of(2026, 12, 11));
        assertThat(semana1.getDias()).extracting(PlanAsignadoDia::getFechaActual)
                .containsExactly(LocalDate.of(2026, 12, 9), LocalDate.of(2026, 12, 11));
        PlanAsignadoDia diaSemana2 = plan.getSemanas().get(1).getDias().get(0);
        assertThat(diaSemana2.getNumero()).isEqualTo(1);
        assertThat(diaSemana2.getFechaOriginal()).isEqualTo(LocalDate.of(2026, 12, 14));
        assertThat(diaSemana2.getFechaActual()).isEqualTo(LocalDate.of(2026, 12, 14));

        PlanAsignadoDia dia = semana1.getDias().get(0);
        assertThat(dia.getNombre()).isEqualTo("Fuerza");
        assertThat(semana1.getDias().get(1).getNombre()).isNull();
        assertThat(dia.getEjercicios()).extracting(PlanAsignadoEjercicio::getOrden).containsExactly(1, 2);
        assertThat(dia.getEjercicios()).extracting(e -> e.getEjercicio().getNombre())
                .containsExactly("Sentadilla", "Prensa");
        assertThat(dia.getEjercicios()).extracting(PlanAsignadoEjercicio::getObservacion)
                .containsExactly("Bajar lento", null);
        assertThat(dia.getEjercicios().get(1).getSeries()).isEmpty();

        List<PlanAsignadoSerie> series = dia.getEjercicios().get(0).getSeries();
        assertThat(series).extracting(PlanAsignadoSerie::getOrden).containsExactly(1, 2, 3);
        assertThat(series).extracting(PlanAsignadoSerie::getTipoCarga)
                .containsExactly(TipoCarga.PORCENTAJE_RM, TipoCarga.KILOS_FIJOS, TipoCarga.SIN_CARGA);
        assertThat(series).extracting(PlanAsignadoSerie::getRepeticiones).containsExactly(8, 5, null);
        assertThat(series).extracting(PlanAsignadoSerie::getRepeticionesParte2).containsExactly(null, 3, null);
        assertThat(series).extracting(PlanAsignadoSerie::getSegundos).containsExactly(null, null, 30);
        assertThat(series).extracting(PlanAsignadoSerie::getPorcentajeRm).containsExactly(75.0, null, null);
        assertThat(series).extracting(PlanAsignadoSerie::getKilos).containsExactly(null, 40.0, null);
        assertThat(series).extracting(PlanAsignadoSerie::getEjercicioBase).containsExactly(prensa, null, null);

        verify(avisos).planAsignado(plan);
        assertThat(response).singleElement().satisfies(r -> {
            assertThat(r.jugadorId()).isEqualTo(JUGADOR_ID);
            assertThat(r.plantillaId()).isEqualTo(PLANTILLA_ID);
            assertThat(r.nombre()).isEqualTo("Pretemporada");
            assertThat(r.fechaInicio()).isEqualTo(INICIO);
            assertThat(r.semanas()).isEqualTo(2);
        });
    }

    @Test
    void copiaLosBloquesDeEjerciciosCombinados() {
        plantilla.getSemanas().get(0).getDias().get(0).getEjercicios().get(1).combinarConAnterior(true);

        service.asignar(entrenador, PLANTILLA_ID, pedido(JUGADOR_ID));

        assertThat(guardado().getSemanas().get(0).getDias().get(0).getEjercicios())
                .extracting(PlanAsignadoEjercicio::isCombinadoConAnterior).containsExactly(false, true);
    }

    @Test
    void laCopiaNoComparteObjetosConLaPlantilla() {
        service.asignar(entrenador, PLANTILLA_ID, pedido(JUGADOR_ID));
        PlanAsignado plan = guardado();

        plantilla.renombrar("Otra");
        plantilla.getSemanas().get(0).getDias().get(0).getEjercicios().get(0)
                .quitarSerie(plantilla.getSemanas().get(0).getDias().get(0).getEjercicios().get(0).getSeries().get(0));
        plantilla.quitarSemana(plantilla.getSemanas().get(1));

        assertThat(plan.getNombre()).isEqualTo("Pretemporada");
        assertThat(plan.getSemanas()).hasSize(2);
        assertThat(plan.getSemanas().get(0).getDias().get(0).getEjercicios().get(0).getSeries()).hasSize(3);
    }

    @Test
    void asignaAVariosJugadoresEnElOrdenDelPedido() {
        List<PlanAsignadoResumenResponse> response =
                service.asignar(entrenador, PLANTILLA_ID, pedido(OTRO_JUGADOR_ID, JUGADOR_ID));

        ArgumentCaptor<PlanAsignado> captor = ArgumentCaptor.forClass(PlanAsignado.class);
        verify(planes, times(2)).save(captor.capture());
        assertThat(captor.getAllValues()).extracting(p -> p.getJugador().getId())
                .containsExactly(OTRO_JUGADOR_ID, JUGADOR_ID);
        assertThat(captor.getAllValues().get(0)).isNotSameAs(captor.getAllValues().get(1));
        assertThat(captor.getAllValues().get(0).getSemanas().get(0))
                .isNotSameAs(captor.getAllValues().get(1).getSemanas().get(0));
        assertThat(response).extracting(PlanAsignadoResumenResponse::jugadorId)
                .containsExactly(OTRO_JUGADOR_ID, JUGADOR_ID);
    }

    @Test
    void desactivaElPlanActivoAnteriorYLoBajaALaBaseAntesDeGuardarElNuevo() {
        PlanAsignado anterior = PlanAsignado.desde(plantilla, usuario(JUGADOR_ID, Rol.JUGADOR),
                LocalDate.of(2026, 10, 1), Instant.now());
        when(planes.findByJugadorIdAndActivoTrue(JUGADOR_ID)).thenReturn(Optional.of(anterior));

        service.asignar(entrenador, PLANTILLA_ID, pedido(JUGADOR_ID));

        assertThat(anterior.isActivo()).isFalse();
        assertThat(guardado().isActivo()).isTrue();
        InOrder orden = inOrder(planes);
        orden.verify(planes).flush();
        orden.verify(planes).save(any(PlanAsignado.class));
    }

    @Test
    void elAdminNoAsigna() {
        assertThatThrownBy(() -> service.asignar(admin, PLANTILLA_ID, pedido(JUGADOR_ID)))
                .isInstanceOf(AccesoDenegadoException.class);
        verify(plantillas, never()).findById(anyInt());
        sinCambios();
    }

    @Test
    void unJugadorNoAsigna() {
        assertThatThrownBy(() -> service.asignar(jugador, PLANTILLA_ID, pedido(JUGADOR_ID)))
                .isInstanceOf(AccesoDenegadoException.class);
        verify(plantillas, never()).findById(anyInt());
        sinCambios();
    }

    @Test
    void otroEntrenadorNoAsignaLaPlantillaAjena() {
        assertThatThrownBy(() -> service.asignar(otroEntrenador, PLANTILLA_ID, pedido(JUGADOR_ID)))
                .isInstanceOf(AccesoDenegadoException.class);
        sinCambios();
    }

    @Test
    void unaPlantillaInexistenteDa404() {
        assertThatThrownBy(() -> service.asignar(entrenador, INEXISTENTE_ID, pedido(JUGADOR_ID)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        sinCambios();
    }

    @Test
    void unJugadorAjenoDa403SinAsignarANinguno() {
        assertThatThrownBy(() -> service.asignar(entrenador, PLANTILLA_ID, pedido(JUGADOR_ID, JUGADOR_AJENO_ID)))
                .isInstanceOf(AccesoDenegadoException.class);
        sinCambios();
    }

    @Test
    void unJugadorInexistenteDa404SinAsignarANinguno() {
        assertThatThrownBy(() -> service.asignar(entrenador, PLANTILLA_ID, pedido(JUGADOR_ID, INEXISTENTE_ID)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        sinCambios();
    }

    @Test
    void unJugadorRepetidoDa400() {
        assertThatThrownBy(() -> service.asignar(entrenador, PLANTILLA_ID, pedido(JUGADOR_ID, JUGADOR_ID)))
                .isInstanceOf(DatosInvalidosException.class);
        verify(acceso, never()).verificarEscrituraPlan(any(), anyInt());
        sinCambios();
    }

    // Decisiones 21 y 80: asignar crea un plan nuevo; un ejercicio desactivado
    // de la plantilla, del día o solo base, da 409 sin asignar.
    @Test
    void unEjercicioDesactivadoDeLaPlantillaDa409SinAsignar() {
        sentadilla.setActivo(false);
        assertThatThrownBy(() -> service.asignar(entrenador, PLANTILLA_ID, pedido(JUGADOR_ID)))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("El ejercicio Sentadilla está desactivado.");
        sinCambios();

        sentadilla.setActivo(true);
        Ejercicio soloBase = new Ejercicio(12, "Remo", "P");
        soloBase.setActivo(false);
        plantilla.getSemanas().get(1).getDias().get(0).agregarEjercicio(sentadilla, 1, null)
                .agregarSerie(1, TipoCarga.PORCENTAJE_RM, 8, null, null, 75.0, null, soloBase);
        assertThatThrownBy(() -> service.asignar(entrenador, PLANTILLA_ID, pedido(JUGADOR_ID)))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("El ejercicio Remo está desactivado.");
        sinCambios();
    }
}
