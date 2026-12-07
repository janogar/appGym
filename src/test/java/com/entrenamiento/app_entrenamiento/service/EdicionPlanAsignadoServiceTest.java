package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import com.entrenamiento.app_entrenamiento.dto.CrearPlantillaRequest;
import com.entrenamiento.app_entrenamiento.dto.PlanAsignadoResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoEjercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSemana;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSerie;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoCarga;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.ComentarioDiaRepository;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.EstadoDiaRepository;
import com.entrenamiento.app_entrenamiento.repository.SensacionDiaRepository;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoCircuitoRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSeriePlanRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EdicionPlanAsignadoServiceTest {

    private static final int ENTRENADOR_ID = 1;
    private static final int JUGADOR_ID = 20;
    private static final int JUGADOR_INEXISTENTE_ID = 99;
    private static final int SENTADILLA_ID = 10;
    private static final int PRENSA_ID = 11;
    private static final int PLAN_ID = 50;
    private static final int PLAN_INACTIVO_ID = 55;
    private static final int PLAN_AJENO_ID = 60;
    private static final LocalDate INICIO = LocalDate.of(2026, 12, 7);
    private static final Clock RELOJ = Clock.fixed(
            Instant.parse("2026-12-01T12:00:00Z"), ZoneId.of("America/Argentina/Buenos_Aires"));

    // Ids del plan de prueba: tres semanas; en la primera, los días 1 y 3; en
    // la segunda, el día 2; en el día 1, tres ejercicios; en el primero, tres
    // series. Las partes de otros planes suman 400 o 900 a cada id.
    private static final List<Integer> SEMANAS = List.of(101, 102, 103);
    private static final List<Integer> DIAS = List.of(201, 202, 203);
    private static final List<Integer> EJERCICIOS = List.of(301, 302, 303);
    private static final List<Integer> SERIES = List.of(401, 402, 403);

    @Mock
    private PlanAsignadoRepository planes;

    @Mock
    private EjercicioRepository ejercicios;

    @Mock
    private RegistroRMRepository registrosRM;

    @Mock
    private ResultadoSeriePlanRepository resultados;

    @Mock
    private AccesoJugadorService acceso;

    @Mock
    private VocabularioEntrenadorService vocabulario;

    private EdicionPlanAsignadoService service;

    private final UsuarioAutenticado entrenador = new UsuarioAutenticado(ENTRENADOR_ID, Rol.ENTRENADOR);
    private final UsuarioAutenticado otroEntrenador = new UsuarioAutenticado(2, Rol.ENTRENADOR);
    private final UsuarioAutenticado admin = new UsuarioAutenticado(3, Rol.ADMIN);
    private final UsuarioAutenticado jugador = new UsuarioAutenticado(JUGADOR_ID, Rol.JUGADOR);

    private Ejercicio sentadilla;
    private Ejercicio prensa;
    private PlanAsignado plan;
    private PlanAsignado inactivo;

    @BeforeEach
    void preparar() {
        service = new EdicionPlanAsignadoService(planes, ejercicios,
                new PlanAsignadoService(planes, registrosRM, resultados, mock(ResultadoCircuitoRepository.class),
                        mock(ComentarioDiaRepository.class), mock(EstadoDiaRepository.class), mock(SensacionDiaRepository.class), acceso, RELOJ),
                acceso, resultados, vocabulario);
        sentadilla = new Ejercicio(SENTADILLA_ID, "Sentadilla", "P");
        prensa = new Ejercicio(PRENSA_ID, "Prensa", "P");
        plan = plan(PLAN_ID, JUGADOR_ID, true, 0);
        inactivo = plan(PLAN_INACTIVO_ID, JUGADOR_ID, false, 400);
        PlanAsignado ajeno = plan(PLAN_AJENO_ID, 21, true, 900);

        when(planes.findById(anyInt())).thenReturn(Optional.empty());
        when(planes.findById(PLAN_ID)).thenReturn(Optional.of(plan));
        when(planes.findById(PLAN_INACTIVO_ID)).thenReturn(Optional.of(inactivo));
        when(planes.findById(PLAN_AJENO_ID)).thenReturn(Optional.of(ajeno));
        when(ejercicios.findById(anyInt())).thenReturn(Optional.empty());
        when(ejercicios.findById(SENTADILLA_ID)).thenReturn(Optional.of(sentadilla));
        when(ejercicios.findById(PRENSA_ID)).thenReturn(Optional.of(prensa));
        when(registrosRM.findByJugadorId(anyInt())).thenReturn(List.of());
        for (UsuarioAutenticado sinPermiso : List.of(otroEntrenador, admin, jugador)) {
            doThrow(new AccesoDenegadoException("No tenés acceso a este jugador"))
                    .when(acceso).verificarEscrituraPlan(sinPermiso, JUGADOR_ID);
        }
        doThrow(new RecursoNoEncontradoException("Jugador no encontrado"))
                .when(acceso).verificarEscrituraPlan(entrenador, JUGADOR_INEXISTENTE_ID);
    }

    private PlanAsignado plan(int id, int jugadorId, boolean activo, int desplazamiento) {
        Usuario delJugador = new Usuario("J", "j" + jugadorId + "@test", "hash", Rol.JUGADOR, true);
        ReflectionTestUtils.setField(delJugador, "id", jugadorId);
        PlanAsignado nuevo = new PlanAsignado();
        ReflectionTestUtils.setField(nuevo, "id", id);
        ReflectionTestUtils.setField(nuevo, "jugador", delJugador);
        ReflectionTestUtils.setField(nuevo, "nombre", "Pretemporada");
        ReflectionTestUtils.setField(nuevo, "fechaInicio", INICIO);
        ReflectionTestUtils.setField(nuevo, "activo", activo);
        for (int s = 1; s <= 3; s++) {
            conId(nuevo.agregarSemana(s), SEMANAS.get(s - 1) + desplazamiento);
        }
        PlanAsignadoSemana semana1 = nuevo.getSemanas().get(0);
        PlanAsignadoDia dia = conId(semana1.agregarDia(1, "Fuerza", INICIO), DIAS.get(0) + desplazamiento);
        conId(semana1.agregarDia(3, null, INICIO.plusDays(2)), DIAS.get(1) + desplazamiento);
        conId(nuevo.getSemanas().get(1).agregarDia(2, null, INICIO.plusDays(8)), DIAS.get(2) + desplazamiento);
        List<Ejercicio> delDia = List.of(sentadilla, prensa, sentadilla);
        for (int e = 1; e <= 3; e++) {
            conId(dia.agregarEjercicio(delDia.get(e - 1), e, null), EJERCICIOS.get(e - 1) + desplazamiento);
        }
        PlanAsignadoEjercicio primero = dia.getEjercicios().get(0);
        for (int x = 1; x <= 3; x++) {
            conId(primero.agregarSerie(x, TipoCarga.PORCENTAJE_RM, 10 - x, null, null, 65.0 + 5 * x, null,
                    sentadilla), SERIES.get(x - 1) + desplazamiento);
        }
        return nuevo;
    }

    private static <T> T conId(T entidad, int id) {
        ReflectionTestUtils.setField(entidad, "id", id);
        return entidad;
    }

    private static CrearPlantillaRequest.Serie serie(TipoCarga tipo, Integer repeticiones, Integer segundos,
            Double porcentaje, Double kilos, Integer base) {
        return new CrearPlantillaRequest.Serie(tipo, repeticiones, null, segundos, porcentaje, kilos, base);
    }

    private static final CrearPlantillaRequest.Serie SIN_CARGA = serie(TipoCarga.SIN_CARGA, null, 30, null, null, null);

    private static List<Integer> ids(List<?> partes) {
        return partes.stream().map(parte -> (Integer) ReflectionTestUtils.getField(parte, "id")).toList();
    }

    private PlanAsignadoSemana semana(int indice) {
        return plan.getSemanas().get(indice);
    }

    private PlanAsignadoDia diaConId(int id) {
        return plan.getSemanas().stream().flatMap(s -> s.getDias().stream())
                .filter(d -> d.getId() == id).findFirst().orElseThrow();
    }

    private PlanAsignadoDia primerDia() {
        return semana(0).getDias().get(0);
    }

    private PlanAsignadoEjercicio primerEjercicio() {
        return primerDia().getEjercicios().get(0);
    }

    // Plan

    @Test
    void renombrarGuardaElNombreSinEspacios() {
        PlanAsignadoResponse respuesta = service.renombrar(entrenador, JUGADOR_ID, PLAN_ID, "  Fuerza  ");

        verify(acceso).verificarEscrituraPlan(entrenador, JUGADOR_ID);
        assertThat(plan.getNombre()).isEqualTo("Fuerza");
        assertThat(respuesta.nombre()).isEqualTo("Fuerza");
    }

    @Test
    void renombrarConNombreVacioDa400() {
        assertThatThrownBy(() -> service.renombrar(entrenador, JUGADOR_ID, PLAN_ID, "  "))
                .isInstanceOf(DatosInvalidosException.class);
        assertThat(plan.getNombre()).isEqualTo("Pretemporada");
    }

    // Semanas

    @Test
    void agregarSemanaLaPoneAlFinalConLasFechasDeSusDias() {
        var dia = new CrearPlantillaRequest.Dia(2, " Velocidad ", List.of(
                new CrearPlantillaRequest.Ejercicio(SENTADILLA_ID, null, List.of(
                        serie(TipoCarga.PORCENTAJE_RM, 5, null, 80.0, null, null)))));

        service.agregarSemana(entrenador, JUGADOR_ID, PLAN_ID, new CrearPlantillaRequest.Semana(List.of(dia)));

        verify(planes).flush();
        PlanAsignadoSemana nueva = semana(3);
        assertThat(nueva.getNumero()).isEqualTo(4);
        PlanAsignadoDia agregado = nueva.getDias().get(0);
        assertThat(agregado.getNombre()).isEqualTo("Velocidad");
        assertThat(agregado.getFechaOriginal()).isEqualTo(LocalDate.of(2026, 12, 29));
        assertThat(agregado.getFechaActual()).isEqualTo(LocalDate.of(2026, 12, 29));
        assertThat(agregado.getEjercicios().get(0).getSeries().get(0).getEjercicioBase()).isSameAs(sentadilla);
    }

    @Test
    void agregarSemanaConUnDiaRepetidoDa400() {
        var dia = new CrearPlantillaRequest.Dia(2, null, List.of());

        assertThatThrownBy(() -> service.agregarSemana(entrenador, JUGADOR_ID, PLAN_ID,
                new CrearPlantillaRequest.Semana(List.of(dia, dia))))
                .isInstanceOf(DatosInvalidosException.class);
        verify(planes, never()).flush();
    }

    @Test
    void quitarSemanaRenumeraYCorreLasFechasDeSusDias() {
        service.quitarSemana(entrenador, JUGADOR_ID, PLAN_ID, SEMANAS.get(0));

        assertThat(ids(plan.getSemanas())).containsExactly(102, 103);
        assertThat(plan.getSemanas()).extracting(PlanAsignadoSemana::getNumero).containsExactly(1, 2);
        PlanAsignadoDia dia = diaConId(DIAS.get(2));
        assertThat(dia.getFechaOriginal()).isEqualTo(LocalDate.of(2026, 12, 8));
        assertThat(dia.getFechaActual()).isEqualTo(LocalDate.of(2026, 12, 8));
    }

    @Test
    void moverSemanaRenumeraYCorreLasFechasDeSusDias() {
        service.moverSemana(entrenador, JUGADOR_ID, PLAN_ID, SEMANAS.get(2), 1);

        assertThat(ids(plan.getSemanas())).containsExactly(103, 101, 102);
        assertThat(plan.getSemanas()).extracting(PlanAsignadoSemana::getNumero).containsExactly(1, 2, 3);
        assertThat(diaConId(DIAS.get(0)).getFechaActual()).isEqualTo(LocalDate.of(2026, 12, 14));
        assertThat(diaConId(DIAS.get(1)).getFechaActual()).isEqualTo(LocalDate.of(2026, 12, 16));
        assertThat(diaConId(DIAS.get(2)).getFechaOriginal()).isEqualTo(LocalDate.of(2026, 12, 22));
        assertThat(diaConId(DIAS.get(2)).getFechaActual()).isEqualTo(LocalDate.of(2026, 12, 22));
    }

    @Test
    void moverSemanaAUnaPosicionFueraDeRangoDa400() {
        assertThatThrownBy(() -> service.moverSemana(entrenador, JUGADOR_ID, PLAN_ID, SEMANAS.get(0), 4))
                .isInstanceOf(DatosInvalidosException.class);
        assertThat(ids(plan.getSemanas())).containsExactly(101, 102, 103);
    }

    // Días

    @Test
    void agregarDiaLoDejaEnSuLugarConSuFecha() {
        service.agregarDia(entrenador, JUGADOR_ID, PLAN_ID, SEMANAS.get(0),
                new CrearPlantillaRequest.Dia(2, null, List.of()));

        verify(planes).flush();
        assertThat(semana(0).getDias()).extracting(PlanAsignadoDia::getNumero).containsExactly(1, 2, 3);
        PlanAsignadoDia agregado = semana(0).getDias().get(1);
        assertThat(agregado.getFechaOriginal()).isEqualTo(LocalDate.of(2026, 12, 8));
        assertThat(agregado.getFechaActual()).isEqualTo(LocalDate.of(2026, 12, 8));
    }

    @Test
    void agregarUnDiaOcupadoDa400() {
        assertThatThrownBy(() -> service.agregarDia(entrenador, JUGADOR_ID, PLAN_ID, SEMANAS.get(0),
                new CrearPlantillaRequest.Dia(3, null, List.of())))
                .isInstanceOf(DatosInvalidosException.class);
        assertThat(semana(0).getDias()).hasSize(2);
    }

    @Test
    void quitarDiaDejaALosDemasConSuNumeroYSuFecha() {
        service.quitarDia(entrenador, JUGADOR_ID, PLAN_ID, DIAS.get(0));

        assertThat(ids(semana(0).getDias())).containsExactly(202);
        assertThat(semana(0).getDias().get(0).getNumero()).isEqualTo(3);
        assertThat(semana(0).getDias().get(0).getFechaActual()).isEqualTo(LocalDate.of(2026, 12, 9));
    }

    @Test
    void renombrarDiaGuardaSinEspaciosYVacioLoBorra() {
        service.renombrarDia(entrenador, JUGADOR_ID, PLAN_ID, DIAS.get(1), " Técnica ");
        assertThat(diaConId(DIAS.get(1)).getNombre()).isEqualTo("Técnica");

        service.renombrarDia(entrenador, JUGADOR_ID, PLAN_ID, DIAS.get(1), " ");
        assertThat(diaConId(DIAS.get(1)).getNombre()).isNull();
    }

    // Ejercicios del día

    @Test
    void agregarEjercicioLoPoneAlFinalConSusSeries() {
        service.agregarEjercicio(entrenador, JUGADOR_ID, PLAN_ID, DIAS.get(0),
                new CrearPlantillaRequest.Ejercicio(PRENSA_ID, " Lento ", List.of(SIN_CARGA)));

        verify(planes).flush();
        PlanAsignadoEjercicio agregado = primerDia().getEjercicios().get(3);
        assertThat(agregado.getOrden()).isEqualTo(4);
        assertThat(agregado.getEjercicio()).isSameAs(prensa);
        assertThat(agregado.getObservacion()).isEqualTo("Lento");
        assertThat(agregado.getSeries()).extracting(PlanAsignadoSerie::getTipoCarga)
                .containsExactly(TipoCarga.SIN_CARGA);
    }

    @Test
    void agregarUnEjercicioInexistenteDa404() {
        assertThatThrownBy(() -> service.agregarEjercicio(entrenador, JUGADOR_ID, PLAN_ID, DIAS.get(0),
                new CrearPlantillaRequest.Ejercicio(999, null, List.of())))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void quitarEjercicioRenumeraLosDemas() {
        service.quitarEjercicio(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(0));

        assertThat(ids(primerDia().getEjercicios())).containsExactly(302, 303);
        assertThat(primerDia().getEjercicios()).extracting(PlanAsignadoEjercicio::getOrden).containsExactly(1, 2);
    }

    @Test
    void moverEjercicioRenumeraYFueraDeRangoDa400() {
        service.moverEjercicio(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(0), 3);

        assertThat(ids(primerDia().getEjercicios())).containsExactly(302, 303, 301);
        assertThat(primerDia().getEjercicios()).extracting(PlanAsignadoEjercicio::getOrden).containsExactly(1, 2, 3);
        assertThatThrownBy(() -> service.moverEjercicio(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(0), 4))
                .isInstanceOf(DatosInvalidosException.class);
    }

    // Bloques (decisión 121)

    private List<Boolean> combinados() {
        return primerDia().getEjercicios().stream().map(PlanAsignadoEjercicio::isCombinadoConAnterior).toList();
    }

    @Test
    void unirYSepararCambianElBloqueYUnirElPrimeroDa400() {
        service.unirEjercicio(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(1));
        PlanAsignadoResponse response = service.unirEjercicio(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(2));

        assertThat(response.semanas().get(0).dias().get(0).ejercicios())
                .extracting(PlanAsignadoResponse.Ejercicio::combinadoConAnterior).containsExactly(false, true, true);

        service.separarEjercicio(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(2));
        assertThat(combinados()).containsExactly(false, true, false);

        assertThatThrownBy(() -> service.unirEjercicio(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(0)))
                .isInstanceOf(DatosInvalidosException.class);
        assertThat(combinados()).containsExactly(false, true, false);
    }

    @Test
    void quitarOMoverDentroDeUnBloqueSigueLasReglas() {
        service.unirEjercicio(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(1));
        service.unirEjercicio(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(2));

        // Mover dentro del bloque [301, 302, 303] lo reordena sin sacarlo.
        service.moverEjercicio(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(1), 3);
        assertThat(ids(primerDia().getEjercicios())).containsExactly(301, 303, 302);
        assertThat(combinados()).containsExactly(false, true, true);

        // Al quitar el primero, el siguiente queda primero y unido al tercero.
        service.quitarEjercicio(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(0));
        assertThat(ids(primerDia().getEjercicios())).containsExactly(303, 302);
        assertThat(combinados()).containsExactly(false, true);
    }

    @Test
    void agregarMoverDeshacerYSacarDeUnBloqueEnElPlan() {
        service.agregarEjercicioAlBloque(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(0),
                new CrearPlantillaRequest.Ejercicio(PRENSA_ID, " Al bloque ", List.of(SIN_CARGA), false));
        // Ahora: [301, nuevo], [302], [303].
        assertThat(primerDia().getEjercicios()).hasSize(4);
        assertThat(primerDia().getEjercicios().get(1).getEjercicio()).isSameAs(prensa);
        assertThat(primerDia().getEjercicios().get(1).isCombinadoConAnterior()).isTrue();
        assertThat(combinados()).containsExactly(false, true, false, false);

        // Mover el primer bloque a la posición 2 -> [302], [301, nuevo], [303].
        service.moverBloque(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(0), 2);
        assertThat(primerDia().getEjercicios().get(0).getId()).isEqualTo(EJERCICIOS.get(1));
        assertThat(combinados()).containsExactly(false, false, true, false);

        // Deshacer deja todos sueltos.
        service.deshacerBloque(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(0));
        assertThat(combinados()).containsExactly(false, false, false, false);

        // Armar bloque de 3 y sacar el del medio.
        service.unirEjercicio(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(0));
        service.sacarDelBloque(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(0));
        assertThat(combinados()).containsExactly(false, false, false, false);
    }

    // Reemplazar un ejercicio

    @Test
    void reemplazarConservaSeriesYBloqueYPasaLaBaseDelMismoEjercicioAlNuevo() {
        PlanAsignadoEjercicio primero = primerDia().getEjercicios().get(0);
        primero.getSeries().get(2).cambiarBase(prensa);
        service.unirEjercicio(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(1));
        Ejercicio remo = new Ejercicio(12, "Remo", "P");
        when(ejercicios.findById(12)).thenReturn(Optional.of(remo));

        PlanAsignadoResponse response = service.reemplazarEjercicio(entrenador, JUGADOR_ID, PLAN_ID,
                EJERCICIOS.get(0), 12);

        PlanAsignadoResponse.Ejercicio reemplazado = response.semanas().get(0).dias().get(0).ejercicios().get(0);
        assertThat(reemplazado.id()).isEqualTo(EJERCICIOS.get(0));
        assertThat(reemplazado.ejercicioId()).isEqualTo(12);
        assertThat(reemplazado.series()).extracting(PlanAsignadoResponse.Serie::id).containsExactlyElementsOf(SERIES);
        assertThat(reemplazado.series()).extracting(PlanAsignadoResponse.Serie::ejercicioBaseId)
                .containsExactly(12, 12, PRENSA_ID);
        assertThat(combinados()).containsExactly(false, true, false);
    }

    @Test
    void reemplazarConSeriesHechasOPorUnoDesactivadoDa409() {
        when(resultados.existsByEjercicioDiaId(EJERCICIOS.get(0))).thenReturn(true);
        assertThatThrownBy(() -> service.reemplazarEjercicio(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(0),
                PRENSA_ID)).isInstanceOf(ConflictoException.class);

        prensa.setActivo(false);
        assertThatThrownBy(() -> service.reemplazarEjercicio(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(1),
                PRENSA_ID)).isInstanceOf(ConflictoException.class);
        assertThatThrownBy(() -> service.reemplazarEjercicio(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(1),
                99)).isInstanceOf(RecursoNoEncontradoException.class);
        assertThat(primerDia().getEjercicios()).extracting(e -> e.getEjercicio().getId())
                .containsExactly(SENTADILLA_ID, PRENSA_ID, SENTADILLA_ID);
    }

    @Test
    void reemplazarPorEjercicioConRmBaseActivoPasaSeriesDelMismoAlRmBase() {
        Ejercicio arranque = new Ejercicio(12, "Arranque", "P");
        Ejercicio tiron = new Ejercicio(13, "Tirón", "P");
        tiron.setRmBase(arranque);
        when(ejercicios.findById(13)).thenReturn(Optional.of(tiron));

        PlanAsignadoResponse response = service.reemplazarEjercicio(
                entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(0), 13);

        assertThat(response.semanas().get(0).dias().get(0).ejercicios().get(0).series())
                .extracting(PlanAsignadoResponse.Serie::ejercicioBaseId)
                .containsOnly(12);
    }

    @Test
    void serieEnPorcentajeSinBaseUsaRmBaseDelCatalogoYRespetaOverrideAlPropio() {
        Ejercicio tiron = new Ejercicio(15, "Tirón", "P");
        tiron.setRmBase(sentadilla);
        when(ejercicios.findById(15)).thenReturn(Optional.of(tiron));

        PlanAsignadoResponse response = service.agregarEjercicio(
                entrenador,
                JUGADOR_ID,
                PLAN_ID,
                DIAS.get(0),
                new CrearPlantillaRequest.Ejercicio(15, null, List.of(
                        new CrearPlantillaRequest.Serie(TipoCarga.PORCENTAJE_RM, 3, null, null, 90.0, null, null),
                        new CrearPlantillaRequest.Serie(TipoCarga.PORCENTAJE_RM, 3, null, null, 80.0, null, 15))));

        PlanAsignadoResponse.Ejercicio agregado = response.semanas().get(0).dias().get(0).ejercicios().get(3);
        assertThat(agregado.series()).extracting(PlanAsignadoResponse.Serie::ejercicioBaseId)
                .containsExactly(SENTADILLA_ID, 15);
    }

    @Test
    void serieEnPorcentajeSinBaseConRmBaseDesactivadoDa409() {
        prensa.setActivo(false);
        Ejercicio tiron = new Ejercicio(15, "Tirón", "P");
        tiron.setRmBase(prensa);
        when(ejercicios.findById(15)).thenReturn(Optional.of(tiron));

        assertThatThrownBy(() -> service.agregarEjercicio(
                entrenador,
                JUGADOR_ID,
                PLAN_ID,
                DIAS.get(0),
                new CrearPlantillaRequest.Ejercicio(15, null, List.of(
                        new CrearPlantillaRequest.Serie(TipoCarga.PORCENTAJE_RM, 3, null, null, 90.0, null, null)))))
                .isInstanceOf(ConflictoException.class);
    }

    @Test
    void agregarUnEjercicioCombinadoLoUneAlAnterior() {
        service.agregarEjercicio(entrenador, JUGADOR_ID, PLAN_ID, DIAS.get(0),
                new CrearPlantillaRequest.Ejercicio(PRENSA_ID, null, List.of(), true));

        assertThat(combinados()).containsExactly(false, false, false, true);
    }

    @Test
    void cambiarObservacionGuardaSinEspaciosYVaciaLaBorra() {
        service.cambiarObservacion(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(1), " Bajar lento ");
        assertThat(primerDia().getEjercicios().get(1).getObservacion()).isEqualTo("Bajar lento");

        service.cambiarObservacion(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(1), null);
        assertThat(primerDia().getEjercicios().get(1).getObservacion()).isNull();
    }

    // Series

    @Test
    void agregarSerieLaPoneAlFinalConLaBasePorDefecto() {
        service.agregarSerie(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(1),
                serie(TipoCarga.PORCENTAJE_RM, 5, null, 80.0, null, null));

        verify(planes).flush();
        PlanAsignadoSerie agregada = primerDia().getEjercicios().get(1).getSeries().get(0);
        assertThat(agregada.getOrden()).isEqualTo(1);
        assertThat(agregada.getPorcentajeRm()).isEqualTo(80.0);
        assertThat(agregada.getEjercicioBase()).isSameAs(prensa);
    }

    @Test
    void agregarUnaSerieInvalidaDa400SinAgregarla() {
        assertThatThrownBy(() -> service.agregarSerie(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(0),
                serie(TipoCarga.KILOS_FIJOS, 5, null, 80.0, 40.0, null)))
                .isInstanceOf(DatosInvalidosException.class);
        assertThat(primerEjercicio().getSeries()).hasSize(3);
        verify(planes, never()).flush();
    }

    @Test
    void agregarYReemplazarSerieAlMaximoEnPlanAsignado() {
        service.agregarSerie(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(1),
                new CrearPlantillaRequest.Serie(TipoCarga.KILOS_FIJOS, null, null, null, null, 45.0, null, true));
        PlanAsignadoSerie agregada = primerDia().getEjercicios().get(1).getSeries().get(0);
        assertThat(agregada.isAlMaximo()).isTrue();
        assertThat(agregada.getRepeticiones()).isNull();
        assertThat(agregada.getKilos()).isEqualTo(45.0);

        service.reemplazarSerie(entrenador, JUGADOR_ID, PLAN_ID, SERIES.get(0),
                new CrearPlantillaRequest.Serie(TipoCarga.SIN_CARGA, null, null, null, null, null, null, true));
        PlanAsignadoSerie reemplazada = primerEjercicio().getSeries().get(0);
        assertThat(reemplazada.isAlMaximo()).isTrue();
        assertThat(reemplazada.getTipoCarga()).isEqualTo(TipoCarga.SIN_CARGA);
        assertThat(reemplazada.getRepeticiones()).isNull();
        assertThat(reemplazada.getPorcentajeRm()).isNull();
    }

    @Test
    void agregarVariasSeriesLasPoneAlFinalConLaBasePorDefecto() {
        CrearPlantillaRequest.Serie seis = serie(TipoCarga.PORCENTAJE_RM, 6, null, 75.0, null, null);

        service.agregarSeries(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(0), List.of(seis, seis, seis));

        verify(planes).flush();
        List<PlanAsignadoSerie> series = primerEjercicio().getSeries();
        assertThat(series).extracting(PlanAsignadoSerie::getOrden).containsExactly(1, 2, 3, 4, 5, 6);
        assertThat(ids(series.subList(0, 3))).isEqualTo(SERIES);
        assertThat(series.subList(3, 6)).allSatisfy(serie -> {
            assertThat(serie.getRepeticiones()).isEqualTo(6);
            assertThat(serie.getPorcentajeRm()).isEqualTo(75.0);
            assertThat(serie.getEjercicioBase()).isSameAs(sentadilla);
        });
    }

    @Test
    void variasSeriesConCeroOVeintiunaOUnaInvalidaDan400SinAgregarNinguna() {
        CrearPlantillaRequest.Serie invalida = serie(TipoCarga.KILOS_FIJOS, 5, null, 80.0, 40.0, null);
        List<List<CrearPlantillaRequest.Serie>> pedidos = List.of(
                List.of(),
                Collections.nCopies(21, SIN_CARGA),
                List.of(SIN_CARGA, SIN_CARGA, invalida));

        for (List<CrearPlantillaRequest.Serie> pedido : pedidos) {
            assertThatThrownBy(() -> service.agregarSeries(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(0), pedido))
                    .isInstanceOf(DatosInvalidosException.class);
        }
        assertThat(ids(primerEjercicio().getSeries())).isEqualTo(SERIES);
        verify(planes, never()).flush();
    }

    @Test
    void variasSeriesConUnaBaseInexistenteDan404SinAgregarNinguna() {
        assertThatThrownBy(() -> service.agregarSeries(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(0),
                List.of(SIN_CARGA, serie(TipoCarga.PORCENTAJE_RM, 5, null, 70.0, null, 999))))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThat(ids(primerEjercicio().getSeries())).isEqualTo(SERIES);
    }

    @Test
    void reemplazarSeriesPoneLasNuevasEnOrdenConBasePorDefectoYLaObservacion() {
        CrearPlantillaRequest.Serie tresMasUno = new CrearPlantillaRequest.Serie(
                TipoCarga.PORCENTAJE_RM, 3, 1, null, 50.0, null, null);
        CrearPlantillaRequest.Serie dosMasDos = new CrearPlantillaRequest.Serie(
                TipoCarga.PORCENTAJE_RM, 2, 2, null, 60.0, null, null);

        service.reemplazarSeries(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(0),
                List.of(tresMasUno, dosMasDos), "pausa");

        verify(planes).flush();
        List<PlanAsignadoSerie> series = primerEjercicio().getSeries();
        assertThat(series).extracting(PlanAsignadoSerie::getOrden).containsExactly(1, 2);
        assertThat(series).extracting(PlanAsignadoSerie::getRepeticiones).containsExactly(3, 2);
        assertThat(series).extracting(PlanAsignadoSerie::getRepeticionesParte2).containsExactly(1, 2);
        assertThat(series).allSatisfy(serie -> assertThat(serie.getEjercicioBase()).isSameAs(sentadilla));
        assertThat(primerEjercicio().getObservacion()).isEqualTo("pausa");

        service.reemplazarSeries(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(0), List.of(SIN_CARGA), null);
        assertThat(primerEjercicio().getSeries()).hasSize(1);
        assertThat(primerEjercicio().getObservacion()).isEqualTo("pausa");
    }

    // Importar escritura (decisión 139)

    @Test
    void reemplazarDiaPoneSoloLosNuevosConSusBloquesYBasePorDefecto() {
        CrearPlantillaRequest.Serie cuatro = serie(TipoCarga.PORCENTAJE_RM, 4, null, 50.0, null, null);
        List<CrearPlantillaRequest.Ejercicio> nuevos = List.of(
                new CrearPlantillaRequest.Ejercicio(PRENSA_ID, "pausa", List.of(cuatro), true),
                new CrearPlantillaRequest.Ejercicio(SENTADILLA_ID, null, List.of(SIN_CARGA, SIN_CARGA), true));

        service.reemplazarDia(entrenador, JUGADOR_ID, PLAN_ID, DIAS.get(0), nuevos);

        verify(planes).flush();
        verify(vocabulario).registrarConfirmaciones(org.mockito.ArgumentMatchers.eq(ENTRENADOR_ID),
                org.mockito.ArgumentMatchers.eq(nuevos), org.mockito.ArgumentMatchers.anyMap());
        List<PlanAsignadoEjercicio> delDia = primerDia().getEjercicios();
        assertThat(delDia).extracting(PlanAsignadoEjercicio::getOrden).containsExactly(1, 2);
        assertThat(delDia).extracting(PlanAsignadoEjercicio::getEjercicio).containsExactly(prensa, sentadilla);
        assertThat(delDia).extracting(PlanAsignadoEjercicio::isCombinadoConAnterior).containsExactly(false, true);
        assertThat(delDia.get(0).getObservacion()).isEqualTo("pausa");
        assertThat(delDia.get(0).getSeries().get(0).getEjercicioBase()).isSameAs(prensa);
        assertThat(delDia.get(1).getSeries()).extracting(PlanAsignadoSerie::getOrden).containsExactly(1, 2);
        assertThat(ids(delDia)).doesNotContainAnyElementsOf(EJERCICIOS);
    }

    @Test
    void reemplazarDiaConUnaSerieHechaOSinEjerciciosOInvalidoNoTocaNada() {
        List<CrearPlantillaRequest.Ejercicio> bien = List.of(
                new CrearPlantillaRequest.Ejercicio(PRENSA_ID, null, List.of(SIN_CARGA)));
        when(resultados.existsByDiaId(DIAS.get(0))).thenReturn(true);
        assertThatThrownBy(() -> service.reemplazarDia(entrenador, JUGADOR_ID, PLAN_ID, DIAS.get(0), bien))
                .isInstanceOf(ConflictoException.class);
        when(resultados.existsByDiaId(DIAS.get(0))).thenReturn(false);

        List<List<CrearPlantillaRequest.Ejercicio>> pedidos = List.of(
                List.of(),
                List.of(bien.get(0), new CrearPlantillaRequest.Ejercicio(999, null, List.of(SIN_CARGA))),
                List.of(bien.get(0), new CrearPlantillaRequest.Ejercicio(PRENSA_ID, null,
                        List.of(serie(TipoCarga.KILOS_FIJOS, 5, null, 80.0, 40.0, null)))));
        for (List<CrearPlantillaRequest.Ejercicio> pedido : pedidos) {
            assertThatThrownBy(() -> service.reemplazarDia(entrenador, JUGADOR_ID, PLAN_ID, DIAS.get(0), pedido))
                    .isInstanceOfAny(DatosInvalidosException.class, RecursoNoEncontradoException.class);
        }
        assertThat(ids(primerDia().getEjercicios())).isEqualTo(EJERCICIOS);
        assertThat(ids(primerEjercicio().getSeries())).isEqualTo(SERIES);
        verify(planes, never()).flush();
    }

    @Test
    void reemplazarSeriesConUnaHechaDa409SinTocarNada() {
        when(resultados.existsByEjercicioDiaId(EJERCICIOS.get(0))).thenReturn(true);

        assertThatThrownBy(() -> service.reemplazarSeries(entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(0),
                List.of(SIN_CARGA), "otra")).isInstanceOf(ConflictoException.class);
        assertThat(ids(primerEjercicio().getSeries())).isEqualTo(SERIES);
        assertThat(primerEjercicio().getObservacion()).isNotEqualTo("otra");
    }

    @Test
    void reemplazarSeriesConCeroVeintiunaUnaInvalidaOBaseInexistenteNoTocaNada() {
        CrearPlantillaRequest.Serie invalida = serie(TipoCarga.KILOS_FIJOS, 5, null, 80.0, 40.0, null);
        List<List<CrearPlantillaRequest.Serie>> pedidos = List.of(
                List.of(),
                Collections.nCopies(21, SIN_CARGA),
                List.of(SIN_CARGA, invalida),
                List.of(SIN_CARGA, serie(TipoCarga.PORCENTAJE_RM, 5, null, 70.0, null, 999)));

        for (List<CrearPlantillaRequest.Serie> pedido : pedidos) {
            assertThatThrownBy(() -> service.reemplazarSeries(
                    entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(0), pedido, "otra"))
                    .isInstanceOfAny(DatosInvalidosException.class, RecursoNoEncontradoException.class);
        }
        assertThat(ids(primerEjercicio().getSeries())).isEqualTo(SERIES);
        verify(planes, never()).flush();
    }

    @Test
    void quitarSerieRenumeraLasDemas() {
        service.quitarSerie(entrenador, JUGADOR_ID, PLAN_ID, SERIES.get(1));

        assertThat(ids(primerEjercicio().getSeries())).containsExactly(401, 403);
        assertThat(primerEjercicio().getSeries()).extracting(PlanAsignadoSerie::getOrden).containsExactly(1, 2);
    }

    @Test
    void moverSerieRenumeraYFueraDeRangoDa400() {
        service.moverSerie(entrenador, JUGADOR_ID, PLAN_ID, SERIES.get(2), 1);

        assertThat(ids(primerEjercicio().getSeries())).containsExactly(403, 401, 402);
        assertThat(primerEjercicio().getSeries()).extracting(PlanAsignadoSerie::getOrden).containsExactly(1, 2, 3);
        assertThatThrownBy(() -> service.moverSerie(entrenador, JUGADOR_ID, PLAN_ID, SERIES.get(0), 4))
                .isInstanceOf(DatosInvalidosException.class);
    }

    @Test
    void reemplazarSerieConservaSuOrden() {
        service.reemplazarSerie(entrenador, JUGADOR_ID, PLAN_ID, SERIES.get(1),
                serie(TipoCarga.KILOS_FIJOS, 5, null, null, 42.5, null));

        PlanAsignadoSerie serie = primerEjercicio().getSeries().get(1);
        assertThat(serie.getId()).isEqualTo(402);
        assertThat(serie.getOrden()).isEqualTo(2);
        assertThat(serie.getTipoCarga()).isEqualTo(TipoCarga.KILOS_FIJOS);
        assertThat(serie.getKilos()).isEqualTo(42.5);
        assertThat(serie.getPorcentajeRm()).isNull();
        assertThat(serie.getEjercicioBase()).isNull();
    }

    @Test
    void reemplazarConUnaBaseInexistenteDa404SinCambios() {
        assertThatThrownBy(() -> service.reemplazarSerie(entrenador, JUGADOR_ID, PLAN_ID, SERIES.get(1),
                serie(TipoCarga.PORCENTAJE_RM, 5, null, 80.0, null, 999)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThat(primerEjercicio().getSeries().get(1).getPorcentajeRm()).isEqualTo(75.0);
    }

    // Acceso, partes y estado

    // Una operación de cada tipo sobre el plan indicado.
    private List<Consumer<UsuarioAutenticado>> operaciones(int jugadorId, int planId, int base) {
        return List.of(
                u -> service.renombrar(u, jugadorId, planId, "Otro"),
                u -> service.agregarSemana(u, jugadorId, planId, new CrearPlantillaRequest.Semana(List.of())),
                u -> service.quitarSemana(u, jugadorId, planId, SEMANAS.get(0) + base),
                u -> service.moverSemana(u, jugadorId, planId, SEMANAS.get(0) + base, 2),
                u -> service.agregarDia(u, jugadorId, planId, SEMANAS.get(0) + base,
                        new CrearPlantillaRequest.Dia(5, null, List.of())),
                u -> service.quitarDia(u, jugadorId, planId, DIAS.get(0) + base),
                u -> service.renombrarDia(u, jugadorId, planId, DIAS.get(0) + base, "Otro"),
                u -> service.agregarEjercicio(u, jugadorId, planId, DIAS.get(0) + base,
                        new CrearPlantillaRequest.Ejercicio(PRENSA_ID, null, List.of())),
                u -> service.reemplazarDia(u, jugadorId, planId, DIAS.get(0) + base,
                        List.of(new CrearPlantillaRequest.Ejercicio(PRENSA_ID, null, List.of()))),
                u -> service.agregarEjercicioAlBloque(u, jugadorId, planId, EJERCICIOS.get(0) + base,
                        new CrearPlantillaRequest.Ejercicio(PRENSA_ID, null, List.of())),
                u -> service.quitarEjercicio(u, jugadorId, planId, EJERCICIOS.get(0) + base),
                u -> service.moverEjercicio(u, jugadorId, planId, EJERCICIOS.get(0) + base, 2),
                u -> service.moverBloque(u, jugadorId, planId, EJERCICIOS.get(0) + base, 2),
                u -> service.deshacerBloque(u, jugadorId, planId, EJERCICIOS.get(0) + base),
                u -> service.sacarDelBloque(u, jugadorId, planId, EJERCICIOS.get(0) + base),
                u -> service.deshacerCircuito(u, jugadorId, planId, EJERCICIOS.get(0) + base),
                u -> service.unirEjercicio(u, jugadorId, planId, EJERCICIOS.get(1) + base),
                u -> service.separarEjercicio(u, jugadorId, planId, EJERCICIOS.get(1) + base),
                u -> service.cambiarObservacion(u, jugadorId, planId, EJERCICIOS.get(0) + base, "Otra"),
                u -> service.agregarSerie(u, jugadorId, planId, EJERCICIOS.get(0) + base, SIN_CARGA),
                u -> service.agregarSeries(u, jugadorId, planId, EJERCICIOS.get(0) + base,
                        List.of(SIN_CARGA, SIN_CARGA)),
                u -> service.quitarSerie(u, jugadorId, planId, SERIES.get(0) + base),
                u -> service.moverSerie(u, jugadorId, planId, SERIES.get(0) + base, 2),
                u -> service.reemplazarSerie(u, jugadorId, planId, SERIES.get(0) + base, SIN_CARGA));
    }

    private void comprobarSinCambios(PlanAsignado sinTocar) {
        assertThat(sinTocar.getNombre()).isEqualTo("Pretemporada");
        assertThat(sinTocar.getSemanas()).hasSize(3);
        PlanAsignadoDia dia = sinTocar.getSemanas().get(0).getDias().get(0);
        assertThat(sinTocar.getSemanas().get(0).getDias()).hasSize(2);
        assertThat(dia.getNombre()).isEqualTo("Fuerza");
        assertThat(dia.getEjercicios()).hasSize(3);
        assertThat(dia.getEjercicios().get(0).getObservacion()).isNull();
        assertThat(dia.getEjercicios().get(0).getSeries()).hasSize(3);
        assertThat(dia.getEjercicios().get(0).getSeries().get(0).getTipoCarga()).isEqualTo(TipoCarga.PORCENTAJE_RM);
        verify(planes, never()).flush();
    }

    @Test
    void elAdminElJugadorYOtroEntrenadorReciben403SinCambios() {
        for (UsuarioAutenticado sinPermiso : List.of(admin, jugador, otroEntrenador)) {
            for (Consumer<UsuarioAutenticado> operacion : operaciones(JUGADOR_ID, PLAN_ID, 0)) {
                assertThatThrownBy(() -> operacion.accept(sinPermiso)).isInstanceOf(AccesoDenegadoException.class);
            }
        }
        comprobarSinCambios(plan);
        verify(planes, never()).findById(anyInt());
    }

    @Test
    void unPlanInactivoDa409SinCambios() {
        for (Consumer<UsuarioAutenticado> operacion : operaciones(JUGADOR_ID, PLAN_INACTIVO_ID, 400)) {
            assertThatThrownBy(() -> operacion.accept(entrenador)).isInstanceOf(ConflictoException.class);
        }
        comprobarSinCambios(inactivo);
    }

    @Test
    void unaParteDeOtroPlanOInexistenteDa404() {
        for (int base : List.of(900, 9000)) {
            List<Consumer<UsuarioAutenticado>> operaciones = operaciones(JUGADOR_ID, PLAN_ID, base);
            // Las dos primeras no llevan una parte.
            for (Consumer<UsuarioAutenticado> operacion : operaciones.subList(2, operaciones.size())) {
                assertThatThrownBy(() -> operacion.accept(entrenador))
                        .isInstanceOf(RecursoNoEncontradoException.class);
            }
        }
        comprobarSinCambios(plan);
    }

    @Test
    void unPlanInexistenteDeOtroJugadorOUnJugadorInexistenteDan404() {
        for (int planId : List.of(999, PLAN_AJENO_ID)) {
            assertThatThrownBy(() -> service.renombrar(entrenador, JUGADOR_ID, planId, "Otro"))
                    .isInstanceOf(RecursoNoEncontradoException.class);
        }
        assertThatThrownBy(() -> service.renombrar(entrenador, JUGADOR_INEXISTENTE_ID, PLAN_ID, "Otro"))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThat(plan.getNombre()).isEqualTo("Pretemporada");
    }

    @Test
    void circuitoEnPlanAsignadoCambiaVueltasDeshaceYValidaPermisos409Y404() {
        PlanAsignadoEjercicio e2 = primerDia().getEjercicios().get(1);
        e2.configurarCircuito(true, 4);

        PlanAsignadoResponse response = service.cambiarVueltasCircuito(
                entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(1), null);
        assertThat(response.semanas().get(0).dias().get(0).ejercicios().get(1).circuito()).isTrue();
        assertThat(response.semanas().get(0).dias().get(0).ejercicios().get(1).vueltas()).isNull();

        for (UsuarioAutenticado sinPermiso : List.of(admin, jugador, otroEntrenador)) {
            assertThatThrownBy(() -> service.cambiarVueltasCircuito(
                    sinPermiso, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(1), 3))
                    .isInstanceOf(AccesoDenegadoException.class);
        }
        assertThatThrownBy(() -> service.cambiarVueltasCircuito(
                entrenador, JUGADOR_ID, PLAN_INACTIVO_ID, EJERCICIOS.get(1) + 400, 3))
                .isInstanceOf(ConflictoException.class);
        assertThatThrownBy(() -> service.cambiarVueltasCircuito(
                entrenador, JUGADOR_ID, PLAN_ID, 9999, 3))
                .isInstanceOf(RecursoNoEncontradoException.class);

        PlanAsignadoResponse deshecho = service.deshacerCircuito(
                entrenador, JUGADOR_ID, PLAN_ID, EJERCICIOS.get(1));
        assertThat(deshecho.semanas().get(0).dias().get(0).ejercicios().get(1).circuito()).isFalse();
        assertThat(deshecho.semanas().get(0).dias().get(0).ejercicios().get(1).vueltas()).isNull();
    }
}
