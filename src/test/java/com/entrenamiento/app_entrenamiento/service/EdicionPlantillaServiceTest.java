package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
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
import com.entrenamiento.app_entrenamiento.dto.PlantillaResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Plantilla;
import com.entrenamiento.app_entrenamiento.model.PlantillaDia;
import com.entrenamiento.app_entrenamiento.model.PlantillaEjercicio;
import com.entrenamiento.app_entrenamiento.model.PlantillaSemana;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoCarga;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.PlantillaRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EdicionPlantillaServiceTest {

    private static final int ENTRENADOR_ID = 1;
    private static final int SENTADILLA_ID = 10;
    private static final int PRENSA_ID = 11;
    private static final int PLANTILLA_ID = 50;
    private static final int OTRA_PLANTILLA_ID = 60;

    // Ids de la plantilla de prueba: tres semanas; en la primera, los días 1
    // y 3; en el día 1, tres ejercicios; en el primero, tres series.
    private static final List<Integer> SEMANAS = List.of(101, 102, 103);
    private static final List<Integer> DIAS = List.of(201, 202);
    private static final List<Integer> EJERCICIOS = List.of(301, 302, 303);
    private static final List<Integer> SERIES = List.of(401, 402, 403);

    @Mock
    private PlantillaRepository plantillas;

    @Mock
    private EjercicioRepository ejercicios;

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private VocabularioEntrenadorService vocabulario;

    private EdicionPlantillaService service;

    private final UsuarioAutenticado entrenador = new UsuarioAutenticado(ENTRENADOR_ID, Rol.ENTRENADOR);
    private final UsuarioAutenticado otroEntrenador = new UsuarioAutenticado(2, Rol.ENTRENADOR);
    private final UsuarioAutenticado admin = new UsuarioAutenticado(3, Rol.ADMIN);
    private final UsuarioAutenticado jugador = new UsuarioAutenticado(4, Rol.JUGADOR);

    private Ejercicio sentadilla;
    private Ejercicio prensa;
    private Plantilla plantilla;
    private Plantilla otra;

    @BeforeEach
    void preparar() {
        service = new EdicionPlantillaService(
                plantillas, new PlantillaService(plantillas, ejercicios, usuarios), vocabulario);
        Usuario dueno = new Usuario("Entrenador", "e@test", "hash", Rol.ENTRENADOR, true);
        ReflectionTestUtils.setField(dueno, "id", ENTRENADOR_ID);
        sentadilla = new Ejercicio(SENTADILLA_ID, "Sentadilla", "P");
        prensa = new Ejercicio(PRENSA_ID, "Prensa", "P");
        plantilla = plantilla(dueno, PLANTILLA_ID, 100);
        otra = plantilla(dueno, OTRA_PLANTILLA_ID, 900);
        when(plantillas.findById(PLANTILLA_ID)).thenReturn(Optional.of(plantilla));
        when(plantillas.findById(OTRA_PLANTILLA_ID)).thenReturn(Optional.of(otra));
        when(ejercicios.findById(SENTADILLA_ID)).thenReturn(Optional.of(sentadilla));
        when(ejercicios.findById(PRENSA_ID)).thenReturn(Optional.of(prensa));
    }

    // Los ids de las partes son base + 1, 2, … (semanas), base + 101, …
    // (días), base + 201, … (ejercicios) y base + 301, … (series).
    private Plantilla plantilla(Usuario dueno, int id, int base) {
        Plantilla nueva = new Plantilla(dueno, "Pretemporada", Instant.parse("2026-11-27T10:00:00Z"));
        ReflectionTestUtils.setField(nueva, "id", id);
        for (int s = 1; s <= 3; s++) {
            conId(nueva.agregarSemana(s), base + s);
        }
        PlantillaSemana semana = nueva.getSemanas().get(0);
        PlantillaDia dia = conId(semana.agregarDia(1, "Fuerza"), base + 101);
        conId(semana.agregarDia(3, null), base + 102);
        List<Ejercicio> delDia = List.of(sentadilla, prensa, sentadilla);
        for (int e = 1; e <= 3; e++) {
            conId(dia.agregarEjercicio(delDia.get(e - 1), e, null), base + 200 + e);
        }
        PlantillaEjercicio primero = dia.getEjercicios().get(0);
        for (int x = 1; x <= 3; x++) {
            conId(primero.agregarSerie(x, TipoCarga.PORCENTAJE_RM, 10 - x, null, null, 65.0 + 5 * x, null,
                    sentadilla), base + 300 + x);
        }
        return nueva;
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

    private PlantillaEjercicio primerEjercicio() {
        return plantilla.getSemanas().get(0).getDias().get(0).getEjercicios().get(0);
    }

    // Plantilla

    @Test
    void borraLaPlantillaPropia() {
        service.borrar(entrenador, PLANTILLA_ID);

        verify(plantillas).delete(plantilla);
    }

    @Test
    void renombraConTrimYRechazaUnNombreVacio() {
        PlantillaResponse response = service.renombrar(entrenador, PLANTILLA_ID, "  Temporada ");

        assertThat(response.nombre()).isEqualTo("Temporada");
        assertThatThrownBy(() -> service.renombrar(entrenador, PLANTILLA_ID, "  "))
                .isInstanceOf(DatosInvalidosException.class);
        assertThat(plantilla.getNombre()).isEqualTo("Temporada");
    }

    // Semanas

    @Test
    void agregaUnaSemanaAlFinalConSusDiasOrdenados() {
        PlantillaResponse response = service.agregarSemana(entrenador, PLANTILLA_ID, new CrearPlantillaRequest.Semana(
                List.of(new CrearPlantillaRequest.Dia(5, null, List.of()),
                        new CrearPlantillaRequest.Dia(2, " Pierna ", List.of(
                                new CrearPlantillaRequest.Ejercicio(PRENSA_ID, null, List.of(
                                        serie(TipoCarga.PORCENTAJE_RM, 5, null, 70.0, null, null))))))));

        assertThat(response.semanas()).extracting(PlantillaResponse.Semana::numero).containsExactly(1, 2, 3, 4);
        PlantillaResponse.Semana nueva = response.semanas().get(3);
        assertThat(nueva.dias()).extracting(PlantillaResponse.Dia::numero).containsExactly(2, 5);
        assertThat(nueva.dias().get(0).nombre()).isEqualTo("Pierna");
        assertThat(nueva.dias().get(0).ejercicios().get(0).series().get(0).ejercicioBaseId()).isEqualTo(PRENSA_ID);
        verify(plantillas).flush();
    }

    @Test
    void agregarUnaSemanaConUnDiaRepetidoDa400() {
        assertThatThrownBy(() -> service.agregarSemana(entrenador, PLANTILLA_ID, new CrearPlantillaRequest.Semana(
                List.of(new CrearPlantillaRequest.Dia(4, null, List.of()),
                        new CrearPlantillaRequest.Dia(4, null, List.of())))))
                .isInstanceOf(DatosInvalidosException.class);
        verify(plantillas, never()).flush();
    }

    @Test
    void quitaUnaSemanaYRenumeraLasDemas() {
        PlantillaResponse response = service.quitarSemana(entrenador, PLANTILLA_ID, SEMANAS.get(0));

        assertThat(response.semanas()).extracting(PlantillaResponse.Semana::id)
                .containsExactly(SEMANAS.get(1), SEMANAS.get(2));
        assertThat(response.semanas()).extracting(PlantillaResponse.Semana::numero).containsExactly(1, 2);
    }

    @Test
    void mueveUnaSemanaYRenumera() {
        PlantillaResponse response = service.moverSemana(entrenador, PLANTILLA_ID, SEMANAS.get(0), 3);

        assertThat(response.semanas()).extracting(PlantillaResponse.Semana::id)
                .containsExactly(SEMANAS.get(1), SEMANAS.get(2), SEMANAS.get(0));
        assertThat(response.semanas()).extracting(PlantillaResponse.Semana::numero).containsExactly(1, 2, 3);
        assertThatThrownBy(() -> service.moverSemana(entrenador, PLANTILLA_ID, SEMANAS.get(0), 4))
                .isInstanceOf(DatosInvalidosException.class);
    }

    // Días

    @Test
    void agregaUnDiaEnSuLugarYRechazaUnNumeroOcupado() {
        PlantillaResponse response = service.agregarDia(entrenador, PLANTILLA_ID, SEMANAS.get(0),
                new CrearPlantillaRequest.Dia(2, "  ", List.of()));

        assertThat(response.semanas().get(0).dias()).extracting(PlantillaResponse.Dia::numero)
                .containsExactly(1, 2, 3);
        assertThat(response.semanas().get(0).dias().get(1).nombre()).isNull();
        assertThatThrownBy(() -> service.agregarDia(entrenador, PLANTILLA_ID, SEMANAS.get(0),
                new CrearPlantillaRequest.Dia(3, null, List.of())))
                .isInstanceOf(DatosInvalidosException.class);
    }

    @Test
    void quitaUnDiaSinCambiarElNumeroDeLosDemas() {
        PlantillaResponse response = service.quitarDia(entrenador, PLANTILLA_ID, DIAS.get(0));

        assertThat(response.semanas().get(0).dias()).extracting(PlantillaResponse.Dia::id)
                .containsExactly(DIAS.get(1));
        assertThat(response.semanas().get(0).dias()).extracting(PlantillaResponse.Dia::numero).containsExactly(3);
    }

    @Test
    void mueveUnDiaAUnNumeroLibre() {
        PlantillaResponse response = service.moverDia(entrenador, PLANTILLA_ID, DIAS.get(0), 7);

        assertThat(response.semanas().get(0).dias()).extracting(PlantillaResponse.Dia::id)
                .containsExactly(DIAS.get(1), DIAS.get(0));
        assertThat(response.semanas().get(0).dias()).extracting(PlantillaResponse.Dia::numero).containsExactly(3, 7);
        // Al mismo número: sin cambios.
        assertThat(service.moverDia(entrenador, PLANTILLA_ID, DIAS.get(0), 7).semanas().get(0).dias())
                .extracting(PlantillaResponse.Dia::numero).containsExactly(3, 7);
        assertThatThrownBy(() -> service.moverDia(entrenador, PLANTILLA_ID, DIAS.get(0), 3))
                .isInstanceOf(DatosInvalidosException.class);
    }

    @Test
    void renombraUnDiaOLeBorraElNombre() {
        assertThat(service.renombrarDia(entrenador, PLANTILLA_ID, DIAS.get(1), " Pierna ")
                .semanas().get(0).dias().get(1).nombre()).isEqualTo("Pierna");
        assertThat(service.renombrarDia(entrenador, PLANTILLA_ID, DIAS.get(0), null)
                .semanas().get(0).dias().get(0).nombre()).isNull();
    }

    // Ejercicios

    @Test
    void agregaUnEjercicioAlFinal() {
        PlantillaResponse response = service.agregarEjercicio(entrenador, PLANTILLA_ID, DIAS.get(0),
                new CrearPlantillaRequest.Ejercicio(PRENSA_ID, " Pausa ", List.of(SIN_CARGA)));

        List<PlantillaResponse.Ejercicio> delDia = response.semanas().get(0).dias().get(0).ejercicios();
        assertThat(delDia).extracting(PlantillaResponse.Ejercicio::orden).containsExactly(1, 2, 3, 4);
        assertThat(delDia.get(3).ejercicioId()).isEqualTo(PRENSA_ID);
        assertThat(delDia.get(3).observacion()).isEqualTo("Pausa");
        assertThat(delDia.get(3).series()).extracting(PlantillaResponse.Serie::orden).containsExactly(1);
        verify(plantillas).flush();
        verify(vocabulario).registrarConfirmacion(ENTRENADOR_ID, null, prensa);
    }

    // Importar escritura (decisión 139)

    @Test
    void reemplazarDiaPoneSoloLosNuevosConSusBloquesObservacionesYSeries() {
        CrearPlantillaRequest.Serie cuatro = serie(TipoCarga.PORCENTAJE_RM, 4, null, 50.0, null, null);
        CrearPlantillaRequest.Serie conKilos = serie(TipoCarga.KILOS_FIJOS, 8, null, null, 40.0, null);
        List<CrearPlantillaRequest.Ejercicio> nuevos = List.of(
                new CrearPlantillaRequest.Ejercicio(SENTADILLA_ID, " pausa ", List.of(cuatro, cuatro), true, "sentadila"),
                new CrearPlantillaRequest.Ejercicio(PRENSA_ID, null, List.of(conKilos), true),
                new CrearPlantillaRequest.Ejercicio(SENTADILLA_ID, null, List.of(SIN_CARGA), false));

        PlantillaResponse response = service.reemplazarDia(entrenador, PLANTILLA_ID, DIAS.get(0), nuevos);

        verify(plantillas).flush();
        verify(vocabulario).registrarConfirmaciones(org.mockito.ArgumentMatchers.eq(ENTRENADOR_ID),
                org.mockito.ArgumentMatchers.eq(nuevos), org.mockito.ArgumentMatchers.anyMap());
        List<PlantillaResponse.Ejercicio> delDia = response.semanas().get(0).dias().get(0).ejercicios();
        assertThat(delDia).extracting(PlantillaResponse.Ejercicio::orden).containsExactly(1, 2, 3);
        assertThat(delDia).extracting(PlantillaResponse.Ejercicio::ejercicioId)
                .containsExactly(SENTADILLA_ID, PRENSA_ID, SENTADILLA_ID);
        assertThat(delDia).extracting(PlantillaResponse.Ejercicio::combinadoConAnterior)
                .containsExactly(false, true, false);
        assertThat(delDia.get(0).observacion()).isEqualTo("pausa");
        assertThat(delDia.get(0).series()).extracting(PlantillaResponse.Serie::ejercicioBaseId)
                .containsOnly(SENTADILLA_ID);
        assertThat(delDia.get(1).series()).extracting(PlantillaResponse.Serie::kilos).containsExactly(40.0);
        assertThat(ids(primerEjercicio().getDia().getEjercicios())).doesNotContainAnyElementsOf(EJERCICIOS);
        assertThat(plantilla.getSemanas().get(0).getDias().get(1).getEjercicios()).isEmpty();
    }

    @Test
    void reemplazarDiaSinEjerciciosConUnaSerieInvalidaOUnEjercicioInexistenteODesactivadoNoTocaNada() {
        when(ejercicios.findById(999)).thenReturn(Optional.empty());
        Ejercicio apagado = new Ejercicio(12, "Apagado", "P");
        apagado.setActivo(false);
        when(ejercicios.findById(12)).thenReturn(Optional.of(apagado));
        CrearPlantillaRequest.Ejercicio bien = new CrearPlantillaRequest.Ejercicio(PRENSA_ID, null, List.of(SIN_CARGA));
        List<List<CrearPlantillaRequest.Ejercicio>> pedidos = List.of(
                List.of(),
                List.of(bien, new CrearPlantillaRequest.Ejercicio(PRENSA_ID, null,
                        List.of(serie(TipoCarga.KILOS_FIJOS, 5, null, null, null, null)))),
                List.of(bien, new CrearPlantillaRequest.Ejercicio(999, null, List.of(SIN_CARGA))),
                List.of(bien, new CrearPlantillaRequest.Ejercicio(PRENSA_ID, null,
                        List.of(serie(TipoCarga.PORCENTAJE_RM, 5, null, 70.0, null, 999)))),
                List.of(bien, new CrearPlantillaRequest.Ejercicio(12, null, List.of(SIN_CARGA))));

        for (List<CrearPlantillaRequest.Ejercicio> pedido : pedidos) {
            assertThatThrownBy(() -> service.reemplazarDia(entrenador, PLANTILLA_ID, DIAS.get(0), pedido))
                    .isInstanceOfAny(DatosInvalidosException.class, RecursoNoEncontradoException.class,
                            ConflictoException.class);
        }
        assertThat(ids(primerEjercicio().getDia().getEjercicios())).isEqualTo(EJERCICIOS);
        assertThat(ids(primerEjercicio().getSeries())).isEqualTo(SERIES);
        verify(plantillas, never()).flush();
    }

    @Test
    void quitaYMueveEjerciciosRenumerando() {
        service.quitarEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(1));
        PlantillaResponse response = service.moverEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(2), 1);

        List<PlantillaResponse.Ejercicio> delDia = response.semanas().get(0).dias().get(0).ejercicios();
        assertThat(delDia).extracting(PlantillaResponse.Ejercicio::id)
                .containsExactly(EJERCICIOS.get(2), EJERCICIOS.get(0));
        assertThat(delDia).extracting(PlantillaResponse.Ejercicio::orden).containsExactly(1, 2);
        assertThatThrownBy(() -> service.moverEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(2), 3))
                .isInstanceOf(DatosInvalidosException.class);
    }

    // Bloques (decisión 121)

    private List<Boolean> combinados() {
        return primerEjercicio().getDia().getEjercicios().stream()
                .map(PlantillaEjercicio::isCombinadoConAnterior).toList();
    }

    @Test
    void uneYSeparaEjerciciosYUnirElPrimeroDa400() {
        service.unirEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(1));
        PlantillaResponse response = service.unirEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(2));

        assertThat(response.semanas().get(0).dias().get(0).ejercicios())
                .extracting(PlantillaResponse.Ejercicio::combinadoConAnterior).containsExactly(false, true, true);

        response = service.separarEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(1));
        assertThat(response.semanas().get(0).dias().get(0).ejercicios())
                .extracting(PlantillaResponse.Ejercicio::combinadoConAnterior).containsExactly(false, false, true);

        assertThatThrownBy(() -> service.unirEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(0)))
                .isInstanceOf(DatosInvalidosException.class);
        assertThat(combinados()).containsExactly(false, false, true);
    }

    // Reemplazar un ejercicio

    @Test
    void reemplazarConservaSeriesYBloqueYPasaLaBaseDelMismoEjercicioAlNuevo() {
        primerEjercicio().getSeries().get(2).cambiarBase(prensa);
        service.unirEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(1));
        Ejercicio remo = new Ejercicio(12, "Remo", "P");
        when(ejercicios.findById(12)).thenReturn(Optional.of(remo));

        PlantillaResponse response = service.reemplazarEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(0), 12);

        PlantillaResponse.Ejercicio reemplazado = response.semanas().get(0).dias().get(0).ejercicios().get(0);
        assertThat(reemplazado.id()).isEqualTo(EJERCICIOS.get(0));
        assertThat(reemplazado.ejercicioId()).isEqualTo(12);
        assertThat(reemplazado.series()).extracting(PlantillaResponse.Serie::id).containsExactlyElementsOf(SERIES);
        assertThat(reemplazado.series()).extracting(PlantillaResponse.Serie::ejercicioBaseId)
                .containsExactly(12, 12, PRENSA_ID);
        assertThat(combinados()).containsExactly(false, true, false);
    }

    @Test
    void reemplazarPorUnoInexistenteDa404YPorUnoDesactivado409() {
        assertThatThrownBy(() -> service.reemplazarEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(0), 99))
                .isInstanceOf(RecursoNoEncontradoException.class);
        prensa.setActivo(false);
        assertThatThrownBy(() -> service.reemplazarEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(0), PRENSA_ID))
                .isInstanceOf(ConflictoException.class);
        assertThatThrownBy(() -> service.reemplazarEjercicio(otroEntrenador, PLANTILLA_ID, EJERCICIOS.get(0), 12))
                .isInstanceOf(AccesoDenegadoException.class);
        assertThat(primerEjercicio().getEjercicio()).isSameAs(sentadilla);
    }

    @Test
    void reemplazarPorEjercicioConRmBaseActivoPasaSeriesDelMismoAlRmBaseYSinoAlNuevo() {
        Ejercicio arranque = new Ejercicio(12, "Arranque", "P");
        Ejercicio tiron = new Ejercicio(13, "Tirón", "P");
        tiron.setRmBase(arranque);
        when(ejercicios.findById(13)).thenReturn(Optional.of(tiron));

        PlantillaResponse response = service.reemplazarEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(0), 13);
        assertThat(response.semanas().get(0).dias().get(0).ejercicios().get(0).series())
                .extracting(PlantillaResponse.Serie::ejercicioBaseId)
                .containsOnly(12);

        // Si el rmBase está desactivado, pasa al nuevo ejercicio (13).
        arranque.setActivo(false);
        primerEjercicio().cambiarEjercicio(sentadilla);
        primerEjercicio().getSeries().forEach(s -> s.cambiarBase(sentadilla));
        PlantillaResponse conBaseInactiva = service.reemplazarEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(0), 13);
        assertThat(conBaseInactiva.semanas().get(0).dias().get(0).ejercicios().get(0).series())
                .extracting(PlantillaResponse.Serie::ejercicioBaseId)
                .containsOnly(13);
    }

    @Test
    void quitarUnoDelBloqueDejaAlSiguienteUnidoAlAnteriorOSoloSiQuedaPrimero() {
        service.unirEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(2));
        // [301], [302, 303] -> al quitar 302 (primero del 2.º bloque), 303 queda suelto.
        service.quitarEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(1));
        assertThat(ids(primerEjercicio().getDia().getEjercicios())).containsExactly(301, 303);
        assertThat(combinados()).containsExactly(false, false);
    }

    @Test
    void moverEjercicioDentroDelBloqueLoReordenaYSaleSiCaeAfuera() {
        service.unirEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(1));
        // [301, 302], [303] -> mover 301 a 2 (dentro del bloque) deja [302, 301], [303].
        service.moverEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(0), 2);
        assertThat(ids(primerEjercicio().getDia().getEjercicios())).containsExactly(302, 301, 303);
        assertThat(combinados()).containsExactly(false, true, false);

        // Mover 302 a 3 (afuera) deja [301], [303], [302].
        service.moverEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(1), 3);
        assertThat(ids(primerEjercicio().getDia().getEjercicios())).containsExactly(301, 303, 302);
        assertThat(combinados()).containsExactly(false, false, false);

        // [301, 303], [302] -> mover 302 a 2 (en medio del bloque [301, 303]) no lo fusiona con 303.
        service.unirEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(2));
        service.moverEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(1), 2);
        assertThat(ids(primerEjercicio().getDia().getEjercicios())).containsExactly(301, 302, 303);
        assertThat(combinados()).containsExactly(false, false, false);
    }

    @Test
    void agregarAlBloqueInsertaAlFinalDelBloqueAunqueHayaEjerciciosDebajo() {
        PlantillaResponse response = service.agregarEjercicioAlBloque(entrenador, PLANTILLA_ID, EJERCICIOS.get(0),
                new CrearPlantillaRequest.Ejercicio(PRENSA_ID, " Al bloque ", List.of(SIN_CARGA), false));

        List<PlantillaResponse.Ejercicio> delDia = response.semanas().get(0).dias().get(0).ejercicios();
        assertThat(delDia).extracting(PlantillaResponse.Ejercicio::orden).containsExactly(1, 2, 3, 4);
        assertThat(delDia.get(1).ejercicioId()).isEqualTo(PRENSA_ID);
        assertThat(delDia.get(1).observacion()).isEqualTo("Al bloque");
        assertThat(delDia.get(1).combinadoConAnterior()).isTrue();
        assertThat(delDia.get(2).id()).isEqualTo(EJERCICIOS.get(1));
        assertThat(delDia.get(2).combinadoConAnterior()).isFalse();
        verify(plantillas).flush();
    }

    @Test
    void moverDeshacerYSacarDeUnBloque() {
        service.unirEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(1));
        service.unirEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(2));
        // [301, 302, 303] -> sacar 302 (del medio) da [301, 303], [302].
        service.sacarDelBloque(entrenador, PLANTILLA_ID, EJERCICIOS.get(1));
        assertThat(ids(primerEjercicio().getDia().getEjercicios())).containsExactly(301, 303, 302);
        assertThat(combinados()).containsExactly(false, true, false);

        // Idempotente en uno suelto.
        service.sacarDelBloque(entrenador, PLANTILLA_ID, EJERCICIOS.get(1));
        assertThat(combinados()).containsExactly(false, true, false);

        // Mover bloque [301, 303] a la posición 2 (entre bloques [301, 303] y [302]).
        service.moverBloque(entrenador, PLANTILLA_ID, EJERCICIOS.get(2), 2);
        assertThat(ids(primerEjercicio().getDia().getEjercicios())).containsExactly(302, 301, 303);
        assertThat(combinados()).containsExactly(false, false, true);

        // Posición fuera de rango (hay 2 bloques).
        assertThatThrownBy(() -> service.moverBloque(entrenador, PLANTILLA_ID, EJERCICIOS.get(0), 3))
                .isInstanceOf(DatosInvalidosException.class);

        // Sacar el primero ([301, 303] -> [301], [303]) y luego unir y deshacer.
        service.sacarDelBloque(entrenador, PLANTILLA_ID, EJERCICIOS.get(0));
        assertThat(combinados()).containsExactly(false, false, false);

        service.unirEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(2));
        service.deshacerBloque(entrenador, PLANTILLA_ID, EJERCICIOS.get(0));
        assertThat(combinados()).containsExactly(false, false, false);
        // Idempotente en uno suelto.
        service.deshacerBloque(entrenador, PLANTILLA_ID, EJERCICIOS.get(0));
        assertThat(combinados()).containsExactly(false, false, false);
    }

    @Test
    void circuitoConservaCabezaAlMoverOQuitarYRechazaUnirConMasDeUnaSerie() {
        // [301(3 series), 302(0 series), 303(0 series)]: poner 302 como circuito con 5 vueltas.
        PlantillaEjercicio e2 = primerEjercicio().getDia().getEjercicios().get(1);
        PlantillaEjercicio e3 = primerEjercicio().getDia().getEjercicios().get(2);
        e2.configurarCircuito(true, 5);

        // No se puede unir un circuito (302) a 301 ni unir 302 si 301 tiene 3 series y fuese circuito.
        assertThatThrownBy(() -> service.unirEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(1)))
                .isInstanceOf(DatosInvalidosException.class);
        // Unir 303 al circuito 302 funciona con <= 1 serie.
        service.unirEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(2));
        assertThat(e3.isCombinadoConAnterior()).isTrue();
        assertThat(e3.isCircuito()).isFalse();

        // Mover 303 a la posición 2 (dentro del circuito [302, 303]) pasa la cabeza del circuito a 303.
        service.moverEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(2), 2);
        assertThat(ids(primerEjercicio().getDia().getEjercicios())).containsExactly(301, 303, 302);
        assertThat(e3.isCircuito()).isTrue();
        assertThat(e3.getVueltas()).isEqualTo(5);
        assertThat(e3.isCombinadoConAnterior()).isFalse();
        assertThat(e2.isCircuito()).isFalse();
        assertThat(e2.getVueltas()).isNull();
        assertThat(e2.isCombinadoConAnterior()).isTrue();

        // Quitar 303 (cabeza) transfiere el circuito a 302.
        service.quitarEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(2));
        assertThat(ids(primerEjercicio().getDia().getEjercicios())).containsExactly(301, 302);
        assertThat(e2.isCircuito()).isTrue();
        assertThat(e2.getVueltas()).isEqualTo(5);
        assertThat(e2.isCombinadoConAnterior()).isFalse();

        // Agregar >1 serie en circuito o deshacer bloque limpia el circuito.
        assertThatThrownBy(() -> service.agregarSeries(
                entrenador, PLANTILLA_ID, EJERCICIOS.get(1), List.of(SIN_CARGA, SIN_CARGA)))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.reemplazarSeries(
                entrenador, PLANTILLA_ID, EJERCICIOS.get(1), List.of(SIN_CARGA, SIN_CARGA), null))
                .isInstanceOf(DatosInvalidosException.class);
        service.deshacerBloque(entrenador, PLANTILLA_ID, EJERCICIOS.get(1));
        assertThat(e2.isCircuito()).isFalse();
        assertThat(e2.getVueltas()).isNull();

        // Unir 302 a 301 cuando 301 es circuito con 3 series falla si se intenta al revés: 302 con 2 series -> 301 circuito.
        PlantillaEjercicio e1 = primerEjercicio();
        e1.configurarCircuito(true, 4);
        e2.agregarSerie(1, TipoCarga.SIN_CARGA, null, null, 30, null, null, null);
        e2.agregarSerie(2, TipoCarga.SIN_CARGA, null, null, 30, null, null, null);
        assertThatThrownBy(() -> service.unirEjercicio(entrenador, PLANTILLA_ID, EJERCICIOS.get(1)))
                .isInstanceOf(DatosInvalidosException.class);
    }

    @Test
    void agregarUnEjercicioCombinadoLoUneSalvoSiEsElPrimeroDelDia() {
        PlantillaResponse response = service.agregarEjercicio(entrenador, PLANTILLA_ID, DIAS.get(0),
                new CrearPlantillaRequest.Ejercicio(PRENSA_ID, null, List.of(), true));
        assertThat(response.semanas().get(0).dias().get(0).ejercicios())
                .extracting(PlantillaResponse.Ejercicio::combinadoConAnterior).containsExactly(false, false, false, true);

        response = service.agregarEjercicio(entrenador, PLANTILLA_ID, DIAS.get(1),
                new CrearPlantillaRequest.Ejercicio(PRENSA_ID, null, List.of(), true));
        assertThat(response.semanas().get(0).dias().get(1).ejercicios())
                .extracting(PlantillaResponse.Ejercicio::combinadoConAnterior).containsExactly(false);
    }

    @Test
    void cambiaOBorraLaObservacion() {
        service.cambiarObservacion(entrenador, PLANTILLA_ID, EJERCICIOS.get(0), " Lento ");
        assertThat(primerEjercicio().getObservacion()).isEqualTo("Lento");

        service.cambiarObservacion(entrenador, PLANTILLA_ID, EJERCICIOS.get(0), "");
        assertThat(primerEjercicio().getObservacion()).isNull();
    }

    // Series

    @Test
    void agregaUnaSerieAlFinalConBasePorDefecto() {
        PlantillaResponse response = service.agregarSerie(entrenador, PLANTILLA_ID, EJERCICIOS.get(1),
                serie(TipoCarga.PORCENTAJE_RM, 5, null, 80.0, null, null));

        PlantillaResponse.Ejercicio delDia = response.semanas().get(0).dias().get(0).ejercicios().get(1);
        assertThat(delDia.series()).extracting(PlantillaResponse.Serie::orden).containsExactly(1);
        // Decisión 27: la base es el mismo ejercicio (prensa).
        assertThat(delDia.series().get(0).ejercicioBaseId()).isEqualTo(PRENSA_ID);
    }

    @Test
    void agregaVariasSeriesAlFinalConBasePorDefecto() {
        CrearPlantillaRequest.Serie seis = serie(TipoCarga.PORCENTAJE_RM, 6, null, 75.0, null, null);

        PlantillaResponse response = service.agregarSeries(entrenador, PLANTILLA_ID, EJERCICIOS.get(0),
                List.of(seis, seis, seis));

        verify(plantillas).flush();
        List<PlantillaResponse.Serie> series = response.semanas().get(0).dias().get(0).ejercicios().get(0).series();
        assertThat(series).extracting(PlantillaResponse.Serie::orden).containsExactly(1, 2, 3, 4, 5, 6);
        assertThat(series.subList(0, 3)).extracting(PlantillaResponse.Serie::id).isEqualTo(SERIES);
        assertThat(series.subList(3, 6)).allSatisfy(serie -> {
            assertThat(serie.repeticiones()).isEqualTo(6);
            assertThat(serie.porcentaje()).isEqualTo(75.0);
            assertThat(serie.ejercicioBaseId()).isEqualTo(SENTADILLA_ID);
        });
    }

    @Test
    void variasSeriesConCeroOVeintiunaOUnaInvalidaDan400SinAgregarNinguna() {
        CrearPlantillaRequest.Serie invalida = serie(TipoCarga.KILOS_FIJOS, 5, null, null, null, null);
        List<List<CrearPlantillaRequest.Serie>> pedidos = List.of(
                List.of(),
                Collections.nCopies(21, SIN_CARGA),
                List.of(SIN_CARGA, SIN_CARGA, invalida));

        for (List<CrearPlantillaRequest.Serie> pedido : pedidos) {
            assertThatThrownBy(() -> service.agregarSeries(entrenador, PLANTILLA_ID, EJERCICIOS.get(0), pedido))
                    .isInstanceOf(DatosInvalidosException.class);
        }
        assertThat(ids(primerEjercicio().getSeries())).isEqualTo(SERIES);
        verify(plantillas, never()).flush();
    }

    @Test
    void variasSeriesConUnaBaseInexistenteDan404SinAgregarNinguna() {
        when(ejercicios.findById(999)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.agregarSeries(entrenador, PLANTILLA_ID, EJERCICIOS.get(0),
                List.of(SIN_CARGA, serie(TipoCarga.PORCENTAJE_RM, 5, null, 70.0, null, 999))))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThat(ids(primerEjercicio().getSeries())).isEqualTo(SERIES);
    }

    @Test
    void reemplazarSeriesPoneLasNuevasEnOrdenConBasePorDefectoYLaObservacion() {
        CrearPlantillaRequest.Serie cuatro = serie(TipoCarga.PORCENTAJE_RM, 4, null, 50.0, null, null);
        CrearPlantillaRequest.Serie dos = serie(TipoCarga.PORCENTAJE_RM, 2, null, 80.0, null, null);

        PlantillaResponse response = service.reemplazarSeries(entrenador, PLANTILLA_ID, EJERCICIOS.get(0),
                List.of(cuatro, dos, dos), "pausa ");

        verify(plantillas).flush();
        List<PlantillaResponse.Serie> series = response.semanas().get(0).dias().get(0).ejercicios().get(0).series();
        assertThat(series).extracting(PlantillaResponse.Serie::orden).containsExactly(1, 2, 3);
        assertThat(series).extracting(PlantillaResponse.Serie::repeticiones).containsExactly(4, 2, 2);
        assertThat(series).extracting(PlantillaResponse.Serie::porcentaje).containsExactly(50.0, 80.0, 80.0);
        assertThat(series).extracting(PlantillaResponse.Serie::ejercicioBaseId).containsOnly(SENTADILLA_ID);
        assertThat(ids(primerEjercicio().getSeries())).doesNotContainAnyElementsOf(SERIES);
        assertThat(primerEjercicio().getObservacion()).isEqualTo("pausa");
    }

    @Test
    void reemplazarSeriesSinObservacionLaDejaYVaciaLaBorra() {
        primerEjercicio().cambiarObservacion("Lento");

        service.reemplazarSeries(entrenador, PLANTILLA_ID, EJERCICIOS.get(0), List.of(SIN_CARGA), null);
        assertThat(primerEjercicio().getObservacion()).isEqualTo("Lento");
        assertThat(primerEjercicio().getSeries()).hasSize(1);

        service.reemplazarSeries(entrenador, PLANTILLA_ID, EJERCICIOS.get(0), List.of(SIN_CARGA), " ");
        assertThat(primerEjercicio().getObservacion()).isNull();
    }

    @Test
    void reemplazarSeriesConCeroVeintiunaUnaInvalidaOBaseInexistenteNoTocaNada() {
        when(ejercicios.findById(999)).thenReturn(Optional.empty());
        CrearPlantillaRequest.Serie invalida = serie(TipoCarga.KILOS_FIJOS, 5, null, null, null, null);
        List<List<CrearPlantillaRequest.Serie>> pedidos = List.of(
                List.of(),
                Collections.nCopies(21, SIN_CARGA),
                List.of(SIN_CARGA, invalida),
                List.of(SIN_CARGA, serie(TipoCarga.PORCENTAJE_RM, 5, null, 70.0, null, 999)));

        for (List<CrearPlantillaRequest.Serie> pedido : pedidos) {
            assertThatThrownBy(() -> service.reemplazarSeries(
                    entrenador, PLANTILLA_ID, EJERCICIOS.get(0), pedido, "otra"))
                    .isInstanceOfAny(DatosInvalidosException.class, RecursoNoEncontradoException.class);
        }
        assertThat(ids(primerEjercicio().getSeries())).isEqualTo(SERIES);
        assertThat(primerEjercicio().getObservacion()).isNotEqualTo("otra");
        verify(plantillas, never()).flush();
    }

    @Test
    void quitaYMueveSeriesRenumerando() {
        service.quitarSerie(entrenador, PLANTILLA_ID, SERIES.get(0));
        PlantillaResponse response = service.moverSerie(entrenador, PLANTILLA_ID, SERIES.get(2), 1);

        List<PlantillaResponse.Serie> series = response.semanas().get(0).dias().get(0).ejercicios().get(0).series();
        assertThat(series).extracting(PlantillaResponse.Serie::id).containsExactly(SERIES.get(2), SERIES.get(1));
        assertThat(series).extracting(PlantillaResponse.Serie::orden).containsExactly(1, 2);
        assertThatThrownBy(() -> service.moverSerie(entrenador, PLANTILLA_ID, SERIES.get(2), 3))
                .isInstanceOf(DatosInvalidosException.class);
    }

    @Test
    void reemplazaUnaSerieConservandoSuOrden() {
        PlantillaResponse response = service.reemplazarSerie(entrenador, PLANTILLA_ID, SERIES.get(1),
                serie(TipoCarga.KILOS_FIJOS, 5, null, null, 40.0, null));

        PlantillaResponse.Serie serie = response.semanas().get(0).dias().get(0).ejercicios().get(0).series().get(1);
        assertThat(serie.id()).isEqualTo(SERIES.get(1));
        assertThat(serie.orden()).isEqualTo(2);
        assertThat(serie.tipoCarga()).isEqualTo(TipoCarga.KILOS_FIJOS);
        assertThat(serie.kilos()).isEqualTo(40.0);
        assertThat(serie.porcentaje()).isNull();
        assertThat(serie.ejercicioBaseId()).isNull();
        assertThat(serie.alMaximo()).isFalse();

        PlantillaResponse maxima = service.reemplazarSerie(entrenador, PLANTILLA_ID, SERIES.get(1),
                new CrearPlantillaRequest.Serie(TipoCarga.PORCENTAJE_RM, null, null, null, 70.0, null, null, true));
        PlantillaResponse.Serie reemplazada = maxima.semanas().get(0).dias().get(0).ejercicios().get(0).series().get(1);
        assertThat(reemplazada.alMaximo()).isTrue();
        assertThat(reemplazada.repeticiones()).isNull();
        assertThat(reemplazada.kilos()).isNull();
        assertThat(reemplazada.porcentaje()).isEqualTo(70.0);
    }

    @Test
    void unaSerieInvalidaDa400SinCambiarLaSerie() {
        List<CrearPlantillaRequest.Serie> invalidas = List.of(
                serie(TipoCarga.KILOS_FIJOS, 5, null, null, null, null),
                serie(TipoCarga.KILOS_FIJOS, 5, null, 70.0, 40.0, null),
                serie(TipoCarga.SIN_CARGA, 5, 30, null, null, null),
                serie(TipoCarga.SIN_CARGA, null, null, null, null, null),
                serie(TipoCarga.PORCENTAJE_RM, 5, null, null, null, null),
                serie(TipoCarga.SIN_CARGA, 5, null, null, null, PRENSA_ID));

        for (CrearPlantillaRequest.Serie invalida : invalidas) {
            assertThatThrownBy(() -> service.reemplazarSerie(entrenador, PLANTILLA_ID, SERIES.get(0), invalida))
                    .isInstanceOf(DatosInvalidosException.class);
            assertThatThrownBy(() -> service.agregarSerie(entrenador, PLANTILLA_ID, EJERCICIOS.get(0), invalida))
                    .isInstanceOf(DatosInvalidosException.class);
        }
        assertThat(primerEjercicio().getSeries()).hasSize(3);
        assertThat(primerEjercicio().getSeries().get(0).getTipoCarga()).isEqualTo(TipoCarga.PORCENTAJE_RM);
    }

    @Test
    void unEjercicioOUnaBaseInexistenteDa404() {
        when(ejercicios.findById(999)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.agregarEjercicio(entrenador, PLANTILLA_ID, DIAS.get(0),
                new CrearPlantillaRequest.Ejercicio(999, null, List.of())))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.reemplazarSerie(entrenador, PLANTILLA_ID, SERIES.get(0),
                serie(TipoCarga.PORCENTAJE_RM, 5, null, 70.0, null, 999)))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    // Acceso

    // Las 20 operaciones, sobre la parte que corresponde de la plantilla id.
    private List<Consumer<UsuarioAutenticado>> operaciones(int id, int base) {
        int semana = base + 1;
        int dia = base + 101;
        int ejercicio = base + 201;
        int serie = base + 301;
        return List.of(
                u -> service.borrar(u, id),
                u -> service.renombrar(u, id, "X"),
                u -> service.agregarSemana(u, id, new CrearPlantillaRequest.Semana(List.of())),
                u -> service.quitarSemana(u, id, semana),
                u -> service.moverSemana(u, id, semana, 1),
                u -> service.agregarDia(u, id, semana, new CrearPlantillaRequest.Dia(7, null, List.of())),
                u -> service.quitarDia(u, id, dia),
                u -> service.moverDia(u, id, dia, 6),
                u -> service.renombrarDia(u, id, dia, "X"),
                u -> service.agregarEjercicio(u, id, dia,
                        new CrearPlantillaRequest.Ejercicio(SENTADILLA_ID, null, List.of())),
                u -> service.reemplazarDia(u, id, dia,
                        List.of(new CrearPlantillaRequest.Ejercicio(SENTADILLA_ID, null, List.of()))),
                u -> service.agregarEjercicioAlBloque(u, id, ejercicio,
                        new CrearPlantillaRequest.Ejercicio(SENTADILLA_ID, null, List.of())),
                u -> service.quitarEjercicio(u, id, ejercicio),
                u -> service.moverEjercicio(u, id, ejercicio, 1),
                u -> service.moverBloque(u, id, ejercicio, 1),
                u -> service.deshacerBloque(u, id, ejercicio),
                u -> service.sacarDelBloque(u, id, ejercicio),
                u -> service.cambiarVueltasCircuito(u, id, ejercicio, 4),
                u -> service.deshacerCircuito(u, id, ejercicio),
                u -> service.unirEjercicio(u, id, ejercicio + 1),
                u -> service.separarEjercicio(u, id, ejercicio + 1),
                u -> service.cambiarObservacion(u, id, ejercicio, "X"),
                u -> service.agregarSerie(u, id, ejercicio, SIN_CARGA),
                u -> service.agregarSeries(u, id, ejercicio, List.of(SIN_CARGA, SIN_CARGA)),
                u -> service.quitarSerie(u, id, serie),
                u -> service.moverSerie(u, id, serie, 1),
                u -> service.reemplazarSerie(u, id, serie, SIN_CARGA));
    }

    @Test
    void otroEntrenadorElAdminYUnJugadorRecibenUn403SinCambios() {
        for (UsuarioAutenticado usuario : List.of(otroEntrenador, admin, jugador)) {
            for (Consumer<UsuarioAutenticado> operacion : operaciones(PLANTILLA_ID, 100)) {
                assertThatThrownBy(() -> operacion.accept(usuario)).isInstanceOf(AccesoDenegadoException.class);
            }
        }
        verify(plantillas, never()).delete(any(Plantilla.class));
        assertThat(plantilla.getNombre()).isEqualTo("Pretemporada");
        assertThat(ids(plantilla.getSemanas())).isEqualTo(SEMANAS);
        assertThat(ids(plantilla.getSemanas().get(0).getDias())).isEqualTo(DIAS);
        assertThat(ids(primerEjercicio().getDia().getEjercicios())).isEqualTo(EJERCICIOS);
        assertThat(ids(primerEjercicio().getSeries())).isEqualTo(SERIES);
    }

    @Test
    void unaPlantillaInexistenteDa404() {
        when(plantillas.findById(999)).thenReturn(Optional.empty());

        for (Consumer<UsuarioAutenticado> operacion : operaciones(999, 100)) {
            assertThatThrownBy(() -> operacion.accept(entrenador)).isInstanceOf(RecursoNoEncontradoException.class);
        }
    }

    @Test
    void unaParteDeOtraPlantillaOInexistenteDa404() {
        // Partes de la otra plantilla (ids base 900) pedidas en esta.
        List<Consumer<UsuarioAutenticado>> ajenas = operaciones(PLANTILLA_ID, 900);
        // Desde la cuarta: todas las que apuntan a una parte (no borrar,
        // renombrar ni agregar semana).
        for (Consumer<UsuarioAutenticado> operacion : ajenas.subList(3, ajenas.size())) {
            assertThatThrownBy(() -> operacion.accept(entrenador)).isInstanceOf(RecursoNoEncontradoException.class);
        }
        List<Consumer<UsuarioAutenticado>> inexistentes = operaciones(PLANTILLA_ID, 5000);
        for (Consumer<UsuarioAutenticado> operacion : inexistentes.subList(3, inexistentes.size())) {
            assertThatThrownBy(() -> operacion.accept(entrenador)).isInstanceOf(RecursoNoEncontradoException.class);
        }
        assertThat(ids(otra.getSemanas())).containsExactly(901, 902, 903);
    }
}
