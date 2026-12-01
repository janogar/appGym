package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import com.entrenamiento.app_entrenamiento.dto.CrearPlantillaRequest;
import com.entrenamiento.app_entrenamiento.dto.EntrenadorDestinoRequest;
import com.entrenamiento.app_entrenamiento.dto.PlantillaResponse;
import com.entrenamiento.app_entrenamiento.dto.PlantillaResumenResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Plantilla;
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
class PlantillaServiceTest {

    private static final int ENTRENADOR_ID = 1;
    private static final int OTRO_ENTRENADOR_ID = 2;
    private static final int SENTADILLA_ID = 10;
    private static final int PRENSA_ID = 11;
    private static final int PLANTILLA_ID = 50;

    @Mock
    private PlantillaRepository plantillas;

    @Mock
    private EjercicioRepository ejercicios;

    @Mock
    private UsuarioRepository usuarios;

    @InjectMocks
    private PlantillaService service;

    private final UsuarioAutenticado entrenador = new UsuarioAutenticado(ENTRENADOR_ID, Rol.ENTRENADOR);
    private final UsuarioAutenticado otroEntrenador = new UsuarioAutenticado(OTRO_ENTRENADOR_ID, Rol.ENTRENADOR);
    private final UsuarioAutenticado admin = new UsuarioAutenticado(3, Rol.ADMIN);
    private final UsuarioAutenticado jugador = new UsuarioAutenticado(4, Rol.JUGADOR);

    private Usuario entrenadorEntidad;
    private Ejercicio sentadilla;
    private Ejercicio prensa;

    @BeforeEach
    void preparar() {
        entrenadorEntidad = new Usuario("Entrenador", "e@test", "hash", Rol.ENTRENADOR, true);
        ReflectionTestUtils.setField(entrenadorEntidad, "id", ENTRENADOR_ID);
        sentadilla = new Ejercicio(SENTADILLA_ID, "Sentadilla", "P");
        sentadilla.setVideo("https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=5&end=25");
        prensa = new Ejercicio(PRENSA_ID, "Prensa", "P");
        when(usuarios.getReferenceById(ENTRENADOR_ID)).thenReturn(entrenadorEntidad);
        when(ejercicios.findById(SENTADILLA_ID)).thenReturn(Optional.of(sentadilla));
        when(ejercicios.findById(PRENSA_ID)).thenReturn(Optional.of(prensa));
        when(plantillas.save(any(Plantilla.class))).thenAnswer(i -> i.getArgument(0));
    }

    private static CrearPlantillaRequest.Serie serie(TipoCarga tipo, Integer repeticiones, Integer parte2,
            Integer segundos, Double porcentaje, Double kilos, Integer base) {
        return new CrearPlantillaRequest.Serie(tipo, repeticiones, parte2, segundos, porcentaje, kilos, base);
    }

    // Una semana, un día 1 con la sentadilla y esas series.
    private static CrearPlantillaRequest conSeries(CrearPlantillaRequest.Serie... series) {
        return new CrearPlantillaRequest("Plantilla", List.of(new CrearPlantillaRequest.Semana(List.of(
                new CrearPlantillaRequest.Dia(1, null, List.of(
                        new CrearPlantillaRequest.Ejercicio(SENTADILLA_ID, null, List.of(series))))))));
    }

    private Plantilla plantillaDe(Usuario dueno) {
        Plantilla plantilla = new Plantilla(dueno, "Pretemporada", Instant.parse("2026-11-27T10:00:00Z"));
        ReflectionTestUtils.setField(plantilla, "id", PLANTILLA_ID);
        plantilla.agregarSemana(1).agregarDia(1, "Fuerza").agregarEjercicio(sentadilla, 1, null)
                .agregarSerie(1, TipoCarga.KILOS_FIJOS, 5, null, null, null, 40.0, null);
        return plantilla;
    }

    @Test
    void creaLaPlantillaCompletaConLosTresTiposDeCarga() {
        CrearPlantillaRequest request = new CrearPlantillaRequest("  Pretemporada  ", List.of(
                new CrearPlantillaRequest.Semana(List.of(
                        new CrearPlantillaRequest.Dia(3, " Fuerza ", List.of(
                                new CrearPlantillaRequest.Ejercicio(SENTADILLA_ID, " Lento ", List.of(
                                        serie(TipoCarga.PORCENTAJE_RM, 8, null, null, 75.0, null, null),
                                        serie(TipoCarga.PORCENTAJE_RM, 6, null, null, 80.0, null, PRENSA_ID),
                                        serie(TipoCarga.KILOS_FIJOS, 5, 3, null, null, 40.0, null),
                                        serie(TipoCarga.SIN_CARGA, null, null, 30, null, null, null))),
                                new CrearPlantillaRequest.Ejercicio(PRENSA_ID, "   ", List.of()))),
                        new CrearPlantillaRequest.Dia(1, null, List.of()))),
                new CrearPlantillaRequest.Semana(List.of())));

        PlantillaResponse response = service.crear(entrenador, request);

        assertThat(response.nombre()).isEqualTo("Pretemporada");
        assertThat(response.entrenadorId()).isEqualTo(ENTRENADOR_ID);
        assertThat(response.creadaEn()).isNotNull();
        assertThat(response.semanas()).extracting(PlantillaResponse.Semana::numero).containsExactly(1, 2);
        PlantillaResponse.Dia dia = response.semanas().get(0).dias().get(0);
        assertThat(dia.numero()).isEqualTo(3);
        assertThat(dia.nombre()).isEqualTo("Fuerza");
        assertThat(dia.ejercicios()).extracting(PlantillaResponse.Ejercicio::orden).containsExactly(1, 2);
        assertThat(dia.ejercicios().get(1).observacion()).isNull();
        assertThat(dia.ejercicios().get(1).ejercicioVideo()).isNull();
        PlantillaResponse.Ejercicio delDia = dia.ejercicios().get(0);
        assertThat(delDia.ejercicioId()).isEqualTo(SENTADILLA_ID);
        assertThat(delDia.ejercicioVideo()).isEqualTo("https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=5&end=25");
        assertThat(delDia.observacion()).isEqualTo("Lento");
        assertThat(delDia.series()).extracting(PlantillaResponse.Serie::orden).containsExactly(1, 2, 3, 4);
        assertThat(delDia.series()).extracting(PlantillaResponse.Serie::tipoCarga).containsExactly(
                TipoCarga.PORCENTAJE_RM, TipoCarga.PORCENTAJE_RM, TipoCarga.KILOS_FIJOS, TipoCarga.SIN_CARGA);
        // Base por defecto: el mismo ejercicio (decisión 27).
        assertThat(delDia.series()).extracting(PlantillaResponse.Serie::ejercicioBaseId)
                .containsExactly(SENTADILLA_ID, PRENSA_ID, null, null);
        assertThat(delDia.series().get(2).kilos()).isEqualTo(40.0);
        assertThat(delDia.series().get(2).repeticionesParte2()).isEqualTo(3);
        assertThat(delDia.series().get(3).segundos()).isEqualTo(30);
    }

    @Test
    void creaConLosBloquesPedidosYElPrimeroDelDiaNuncaVaCombinado() {
        CrearPlantillaRequest request = new CrearPlantillaRequest("Bloques", List.of(new CrearPlantillaRequest.Semana(
                List.of(new CrearPlantillaRequest.Dia(1, null, List.of(
                        new CrearPlantillaRequest.Ejercicio(SENTADILLA_ID, null, List.of(), true),
                        new CrearPlantillaRequest.Ejercicio(PRENSA_ID, null, List.of(), true),
                        new CrearPlantillaRequest.Ejercicio(SENTADILLA_ID, null, List.of(), null),
                        new CrearPlantillaRequest.Ejercicio(PRENSA_ID, null, List.of(), false)))))));

        PlantillaResponse response = service.crear(entrenador, request);

        assertThat(response.semanas().get(0).dias().get(0).ejercicios())
                .extracting(PlantillaResponse.Ejercicio::combinadoConAnterior)
                .containsExactly(false, true, false, false);
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = { "ADMIN", "JUGADOR" })
    void soloUnEntrenadorCrea(Rol rol) {
        assertThatThrownBy(() -> service.crear(new UsuarioAutenticado(3, rol), conSeries()))
                .isInstanceOf(AccesoDenegadoException.class);
        verify(plantillas, never()).save(any());
    }

    @Test
    void unNombreEnBlancoDa400() {
        assertThatThrownBy(() -> service.crear(entrenador, new CrearPlantillaRequest("   ", List.of())))
                .isInstanceOf(DatosInvalidosException.class);
        verify(plantillas, never()).save(any());
    }

    @Test
    void unDiaRepetidoEnLaSemanaDa400() {
        CrearPlantillaRequest request = new CrearPlantillaRequest("P", List.of(new CrearPlantillaRequest.Semana(
                List.of(new CrearPlantillaRequest.Dia(2, null, List.of()),
                        new CrearPlantillaRequest.Dia(2, null, List.of())))));

        assertThatThrownBy(() -> service.crear(entrenador, request))
                .isInstanceOf(DatosInvalidosException.class)
                .hasMessageContaining("día 2");
        verify(plantillas, never()).save(any());
    }

    @Test
    void creaYValidaSeriesAlMaximoConLosTresTiposDeCarga() {
        CrearPlantillaRequest request = conSeries(
                new CrearPlantillaRequest.Serie(TipoCarga.PORCENTAJE_RM, null, null, null, 75.0, null, null, true),
                new CrearPlantillaRequest.Serie(TipoCarga.KILOS_FIJOS, null, null, null, null, 40.0, null, true),
                new CrearPlantillaRequest.Serie(TipoCarga.SIN_CARGA, null, null, null, null, null, null, true));

        PlantillaResponse response = service.crear(entrenador, request);
        List<PlantillaResponse.Serie> series = response.semanas().get(0).dias().get(0).ejercicios().get(0).series();
        assertThat(series).extracting(PlantillaResponse.Serie::alMaximo).containsExactly(true, true, true);
        assertThat(series).extracting(PlantillaResponse.Serie::repeticiones).containsExactly(null, null, null);
        assertThat(series).extracting(PlantillaResponse.Serie::segundos).containsExactly(null, null, null);
        assertThat(series.get(0).ejercicioBaseId()).isEqualTo(SENTADILLA_ID);
        assertThat(series.get(1).kilos()).isEqualTo(40.0);

        List<CrearPlantillaRequest.Serie> invalidas = List.of(
                new CrearPlantillaRequest.Serie(TipoCarga.SIN_CARGA, 8, null, null, null, null, null, true),
                new CrearPlantillaRequest.Serie(TipoCarga.SIN_CARGA, null, null, 30, null, null, null, true),
                new CrearPlantillaRequest.Serie(TipoCarga.SIN_CARGA, null, 3, null, null, null, null, true),
                new CrearPlantillaRequest.Serie(TipoCarga.SIN_CARGA, null, null, null, null, null, null, false));
        for (CrearPlantillaRequest.Serie invalida : invalidas) {
            assertThatThrownBy(() -> service.crear(entrenador, conSeries(invalida)))
                    .as(invalida.toString())
                    .isInstanceOf(DatosInvalidosException.class);
        }
    }

    @Test
    void lasSeriesConCamposDeOtroTipoODeVolumenMalArmadoDan400() {
        List<CrearPlantillaRequest.Serie> invalidas = List.of(
                serie(TipoCarga.SIN_CARGA, null, null, null, null, null, null),
                serie(TipoCarga.SIN_CARGA, 8, null, 30, null, null, null),
                serie(TipoCarga.SIN_CARGA, null, 3, 30, null, null, null),
                serie(TipoCarga.PORCENTAJE_RM, 8, null, null, null, null, null),
                serie(TipoCarga.PORCENTAJE_RM, 8, null, null, 75.0, 40.0, null),
                serie(TipoCarga.KILOS_FIJOS, 8, null, null, null, null, null),
                serie(TipoCarga.KILOS_FIJOS, 8, null, null, 75.0, 40.0, null),
                serie(TipoCarga.KILOS_FIJOS, 8, null, null, null, 40.0, PRENSA_ID),
                serie(TipoCarga.SIN_CARGA, 8, null, null, 75.0, null, null),
                serie(TipoCarga.SIN_CARGA, 8, null, null, null, 40.0, null),
                serie(TipoCarga.SIN_CARGA, 8, null, null, null, null, PRENSA_ID));

        for (CrearPlantillaRequest.Serie invalida : invalidas) {
            assertThatThrownBy(() -> service.crear(entrenador, conSeries(invalida)))
                    .as(invalida.toString())
                    .isInstanceOf(DatosInvalidosException.class);
        }
        verify(plantillas, never()).save(any());
    }

    @Test
    void unEjercicioOUnaBaseInexistenteDa404() {
        when(ejercicios.findById(99)).thenReturn(Optional.empty());
        CrearPlantillaRequest sinEjercicio = new CrearPlantillaRequest("P", List.of(new CrearPlantillaRequest.Semana(
                List.of(new CrearPlantillaRequest.Dia(1, null, List.of(
                        new CrearPlantillaRequest.Ejercicio(99, null, List.of())))))));

        assertThatThrownBy(() -> service.crear(entrenador, sinEjercicio))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.crear(entrenador,
                conSeries(serie(TipoCarga.PORCENTAJE_RM, 8, null, null, 75.0, null, 99))))
                .isInstanceOf(RecursoNoEncontradoException.class);
        verify(plantillas, never()).save(any());
    }

    // Decisiones 21 y 80: un ejercicio desactivado, del día o base, da 409.
    @Test
    void unEjercicioOUnaBaseDesactivadoDa409() {
        prensa.setActivo(false);
        CrearPlantillaRequest conPrensa = new CrearPlantillaRequest("P", List.of(new CrearPlantillaRequest.Semana(
                List.of(new CrearPlantillaRequest.Dia(1, null, List.of(
                        new CrearPlantillaRequest.Ejercicio(PRENSA_ID, null, List.of())))))));

        assertThatThrownBy(() -> service.crear(entrenador, conPrensa))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("El ejercicio Prensa está desactivado.");
        assertThatThrownBy(() -> service.crear(entrenador,
                conSeries(serie(TipoCarga.PORCENTAJE_RM, 8, null, null, 75.0, null, PRENSA_ID))))
                .isInstanceOf(ConflictoException.class);
        verify(plantillas, never()).save(any());
    }

    @Test
    void elEntrenadorListaLasSuyasYElAdminTodas() {
        Plantilla propia = plantillaDe(entrenadorEntidad);
        when(plantillas.findByEntrenadorIdOrderByCreadaEnDescIdDesc(ENTRENADOR_ID)).thenReturn(List.of(propia));
        when(plantillas.findAllByOrderByCreadaEnDescIdDesc()).thenReturn(List.of(propia, propia));

        List<PlantillaResumenResponse> delEntrenador = service.listar(entrenador);
        List<PlantillaResumenResponse> delAdmin = service.listar(admin);

        assertThat(delEntrenador).singleElement().satisfies(resumen -> {
            assertThat(resumen.id()).isEqualTo(PLANTILLA_ID);
            assertThat(resumen.nombre()).isEqualTo("Pretemporada");
            assertThat(resumen.entrenadorId()).isEqualTo(ENTRENADOR_ID);
            assertThat(resumen.cantidadSemanas()).isEqualTo(1);
        });
        assertThat(delAdmin).hasSize(2);
    }

    @Test
    void unJugadorNoLista() {
        assertThatThrownBy(() -> service.listar(jugador)).isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void laLeenSuEntrenadorYElAdmin() {
        when(plantillas.findById(PLANTILLA_ID)).thenReturn(Optional.of(plantillaDe(entrenadorEntidad)));

        assertThat(service.obtener(entrenador, PLANTILLA_ID).semanas().get(0).dias().get(0).ejercicios().get(0)
                .series().get(0).kilos()).isEqualTo(40.0);
        assertThat(service.obtener(admin, PLANTILLA_ID).id()).isEqualTo(PLANTILLA_ID);
    }

    @Test
    void otroEntrenadorYUnJugadorRecibenUn403() {
        when(plantillas.findById(PLANTILLA_ID)).thenReturn(Optional.of(plantillaDe(entrenadorEntidad)));

        assertThatThrownBy(() -> service.obtener(otroEntrenador, PLANTILLA_ID))
                .isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> service.obtener(jugador, PLANTILLA_ID))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void unaPlantillaInexistenteDa404() {
        when(plantillas.findById(PLANTILLA_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.obtener(entrenador, PLANTILLA_ID))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.obtener(admin, PLANTILLA_ID))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void guardaLaPlantillaDelEntrenadorAutenticado() {
        service.crear(entrenador, conSeries());

        ArgumentCaptor<Plantilla> guardada = ArgumentCaptor.forClass(Plantilla.class);
        verify(plantillas).save(guardada.capture());
        assertThat(guardada.getValue().getEntrenador()).isSameAs(entrenadorEntidad);
    }

    // ---------- Pasar una plantilla (decisión 83) ----------

    private Usuario otroEntrenadorEntidad;

    // Plantilla de un entrenador dado de baja; el otro entrenador está activo.
    private Plantilla plantillaDeUnDadoDeBaja() {
        otroEntrenadorEntidad = new Usuario("Otro", "o@test", "hash", Rol.ENTRENADOR, true);
        ReflectionTestUtils.setField(otroEntrenadorEntidad, "id", OTRO_ENTRENADOR_ID);
        when(usuarios.findById(OTRO_ENTRENADOR_ID)).thenReturn(Optional.of(otroEntrenadorEntidad));
        when(usuarios.findById(ENTRENADOR_ID)).thenReturn(Optional.of(entrenadorEntidad));
        entrenadorEntidad.desactivar(Instant.now());
        Plantilla plantilla = new Plantilla(entrenadorEntidad, "Base", Instant.now());
        ReflectionTestUtils.setField(plantilla, "id", PLANTILLA_ID);
        when(plantillas.findById(PLANTILLA_ID)).thenReturn(Optional.of(plantilla));
        return plantilla;
    }

    @Test
    void elAdminPasaLaPlantillaDeUnDadoDeBajaAOtroEntrenadorActivo() {
        Plantilla plantilla = plantillaDeUnDadoDeBaja();
        assertThat(plantilla.isActiva()).isFalse();

        PlantillaResponse respuesta = service.transferir(admin, PLANTILLA_ID,
                new EntrenadorDestinoRequest(OTRO_ENTRENADOR_ID));

        assertThat(respuesta.entrenadorId()).isEqualTo(OTRO_ENTRENADOR_ID);
        assertThat(respuesta.activa()).isTrue();
        assertThat(plantilla.getEntrenador()).isSameAs(otroEntrenadorEntidad);
        verify(plantillas).save(plantilla);
    }

    @Test
    void pasarUnaPlantillaActivaOAUnDestinoDadoDeBajaDa409() {
        Plantilla plantilla = plantillaDeUnDadoDeBaja();
        otroEntrenadorEntidad.desactivar(Instant.now());
        assertThatThrownBy(() -> service.transferir(admin, PLANTILLA_ID,
                new EntrenadorDestinoRequest(OTRO_ENTRENADOR_ID))).isInstanceOf(ConflictoException.class);

        entrenadorEntidad.reactivar();
        otroEntrenadorEntidad.reactivar();
        assertThatThrownBy(() -> service.transferir(admin, PLANTILLA_ID,
                new EntrenadorDestinoRequest(OTRO_ENTRENADOR_ID))).isInstanceOf(ConflictoException.class);

        assertThat(plantilla.getEntrenador()).isSameAs(entrenadorEntidad);
        verify(plantillas, never()).save(any());
    }

    @Test
    void pasarSinEntrenadorIdOAlMismoDa400YConIdsInexistentesODeOtroRol404() {
        Plantilla plantilla = plantillaDeUnDadoDeBaja();
        Usuario jugadorEntidad = new Usuario("J", "j@test", "hash", Rol.JUGADOR, true);
        when(usuarios.findById(4)).thenReturn(Optional.of(jugadorEntidad));

        assertThatThrownBy(() -> service.transferir(admin, PLANTILLA_ID, new EntrenadorDestinoRequest(null)))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.transferir(admin, PLANTILLA_ID, new EntrenadorDestinoRequest(ENTRENADOR_ID)))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.transferir(admin, 999, new EntrenadorDestinoRequest(OTRO_ENTRENADOR_ID)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        for (int destino : new int[] { 999, 4 }) {
            assertThatThrownBy(() -> service.transferir(admin, PLANTILLA_ID, new EntrenadorDestinoRequest(destino)))
                    .isInstanceOf(RecursoNoEncontradoException.class);
        }
        assertThat(plantilla.getEntrenador()).isSameAs(entrenadorEntidad);
        verify(plantillas, never()).save(any());
    }

    @Test
    void soloElAdminPasaPlantillas() {
        Plantilla plantilla = plantillaDeUnDadoDeBaja();
        for (UsuarioAutenticado otro : new UsuarioAutenticado[] { entrenador, otroEntrenador, jugador }) {
            assertThatThrownBy(() -> service.transferir(otro, PLANTILLA_ID,
                    new EntrenadorDestinoRequest(OTRO_ENTRENADOR_ID))).isInstanceOf(AccesoDenegadoException.class);
        }
        assertThat(plantilla.getEntrenador()).isSameAs(entrenadorEntidad);
    }

    @Test
    void serieEnPorcentajeSinBaseUsaRmBaseDelCatalogoYRespetaOverrideAlPropio() {
        Ejercicio arranque = sentadilla;
        Ejercicio tiron = new Ejercicio(15, "Tirón de arranque", "P");
        tiron.setRmBase(arranque);
        when(ejercicios.findById(15)).thenReturn(Optional.of(tiron));

        CrearPlantillaRequest request = new CrearPlantillaRequest("Olimpico", List.of(new CrearPlantillaRequest.Semana(
                List.of(new CrearPlantillaRequest.Dia(1, null, List.of(new CrearPlantillaRequest.Ejercicio(
                        15, null, List.of(
                                serie(TipoCarga.PORCENTAJE_RM, 3, null, null, 90.0, null, null),
                                serie(TipoCarga.PORCENTAJE_RM, 3, null, null, 80.0, null, 15)))))))));

        PlantillaResponse response = service.crear(entrenador, request);
        List<PlantillaResponse.Serie> series = response.semanas().get(0).dias().get(0).ejercicios().get(0).series();
        assertThat(series).extracting(PlantillaResponse.Serie::ejercicioBaseId).containsExactly(SENTADILLA_ID, 15);
    }

    @Test
    void serieEnPorcentajeSinBaseConRmBaseDesactivadoDa409() {
        prensa.setActivo(false);
        Ejercicio tiron = new Ejercicio(15, "Tirón", "P");
        tiron.setRmBase(prensa);
        when(ejercicios.findById(15)).thenReturn(Optional.of(tiron));

        CrearPlantillaRequest request = new CrearPlantillaRequest("P", List.of(new CrearPlantillaRequest.Semana(
                List.of(new CrearPlantillaRequest.Dia(1, null, List.of(new CrearPlantillaRequest.Ejercicio(
                        15, null, List.of(serie(TipoCarga.PORCENTAJE_RM, 3, null, null, 90.0, null, null)))))))));

        assertThatThrownBy(() -> service.crear(entrenador, request)).isInstanceOf(ConflictoException.class);
        verify(plantillas, never()).save(any());
    }
}
