package com.entrenamiento.app_entrenamiento.controller;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManager;

// Progreso sobre el plan asignado (T31, decisión 76): cumplimiento y volumen
// por semana ISO de un plan, e historial con el peso máximo de un ejercicio,
// con resultados cargados por la API. Leen el jugador, su entrenador y el
// ADMIN.
class ProgresoPlanControllerTest extends ApiTest {

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    EntityManager em;

    @Autowired
    Clock clock;

    private Usuario entrenador;
    private Usuario otroEntrenador;
    private Usuario jugador;
    private Usuario otroJugador;
    private Usuario admin;
    private Ejercicio sentadilla;

    private LocalDate hoy;
    private int plantilla;
    private int plan;
    // Hace 7 días: kilos fijos y SIN_CARGA, las dos hechas. Hoy: dos series
    // con kilos fijos, una hecha. En 7 días: una serie.
    private int pasadaKilos;
    private int pasadaSinCarga;
    private int deHoy;

    @BeforeEach
    void preparar() throws Exception {
        entrenador = datos.entrenador();
        otroEntrenador = datos.entrenador();
        jugador = datos.jugadorDe(entrenador);
        otroJugador = datos.jugadorDe(entrenador);
        admin = usuarios.save(new Usuario("Admin", "admin-progreso@test", "x", Rol.ADMIN, true));
        sentadilla = datos.ejercicio("P");
        hoy = LocalDate.now(clock);

        plantilla = JsonPath.read(crearPlantilla(), "$.id");
        plan = asignar(jugador);
        String json = mvc.perform(get(ruta("/planes/" + plan)).with(conCredenciales(admin)))
                .andReturn().getResponse().getContentAsString();
        pasadaKilos = JsonPath.read(json, "$.semanas[0].dias[0].ejercicios[0].series[0].id");
        pasadaSinCarga = JsonPath.read(json, "$.semanas[0].dias[0].ejercicios[0].series[1].id");
        deHoy = JsonPath.read(json, "$.semanas[1].dias[0].ejercicios[0].series[0].id");

        registrar(pasadaKilos, 100, 5);
        registrar(pasadaSinCarga, 10, 3);
        registrar(deHoy, 80, 3);
        bajarALaBase();
    }

    private String crearPlantilla() throws Exception {
        String kilos = "{\"tipoCarga\": \"KILOS_FIJOS\", \"kilos\": 100, \"repeticiones\": 5}";
        String sinCarga = "{\"tipoCarga\": \"SIN_CARGA\", \"segundos\": 30}";
        String dia = "{\"dias\": [{\"numero\": 1, \"ejercicios\": [{\"ejercicioId\": " + sentadilla.getId()
                + ", \"series\": [%s]}]}]}";
        String cuerpo = "{\"nombre\": \"Fuerza\", \"semanas\": ["
                + dia.formatted(kilos + ", " + sinCarga) + ", "
                + dia.formatted(kilos + ", " + kilos) + ", "
                + dia.formatted(kilos) + "]}";
        return mvc.perform(post("/api/plantillas").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    private int asignar(Usuario delJugador) throws Exception {
        String respuesta = mvc.perform(post("/api/plantillas/" + plantilla + "/asignaciones")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jugadorIds\": [" + delJugador.getId() + "], \"fechaInicio\": \""
                                + hoy.minusDays(7) + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        bajarALaBase();
        return JsonPath.read(respuesta, "$[0].id");
    }

    private void registrar(int serieId, double peso, int repeticiones) throws Exception {
        mvc.perform(post(ruta("/planes/" + plan + "/series/" + serieId + "/resultado"))
                        .with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": " + peso + ", \"repeticiones\": " + repeticiones + "}"))
                .andExpect(status().isCreated());
    }

    private String ruta(String sufijo) {
        return "/api/jugadores/" + jugador.getId() + sufijo;
    }

    private ResultActions leer(Usuario usuario, String ruta) throws Exception {
        return mvc.perform(get(ruta).with(conCredenciales(usuario)));
    }

    // Escribe en la base, comprueba los UNIQUE diferidos y descarta lo que hay
    // en memoria: lo que se lee después sale de la base.
    private void bajarALaBase() {
        em.flush();
        em.createNativeQuery("SET CONSTRAINTS ALL IMMEDIATE").executeUpdate();
        em.createNativeQuery("SET CONSTRAINTS ALL DEFERRED").executeUpdate();
        em.clear();
    }

    private static LocalDate lunes(LocalDate fecha) {
        return fecha.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    // Progreso del plan

    @Test
    void elJugadorSuEntrenadorYElAdminLeenElCumplimientoYElVolumenPorSemana() throws Exception {
        LocalDate anterior = lunes(hoy.minusDays(7));
        for (Usuario lector : List.of(jugador, entrenador, admin)) {
            leer(lector, ruta("/planes/" + plan + "/progreso"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.planId").value(plan))
                    .andExpect(jsonPath("$.seriesPlanificadas").value(4))
                    .andExpect(jsonPath("$.seriesHechas").value(3))
                    .andExpect(jsonPath("$.porcentaje").value(75.0))
                    .andExpect(jsonPath("$.semanas[*].inicio")
                            .value(contains(anterior.toString(), lunes(hoy).toString())))
                    .andExpect(jsonPath("$.semanas[0].fin").value(anterior.plusDays(6).toString()))
                    .andExpect(jsonPath("$.semanas[*].seriesPlanificadas").value(contains(2, 2)))
                    .andExpect(jsonPath("$.semanas[*].seriesHechas").value(contains(2, 1)))
                    .andExpect(jsonPath("$.semanas[*].porcentaje").value(contains(100.0, 50.0)))
                    // 100 × 5 (la SIN_CARGA no suma) y 80 × 3.
                    .andExpect(jsonPath("$.semanas[*].volumen").value(contains(500.0, 240.0)));
        }
    }

    @Test
    void unPlanInactivoTambienSeLee() throws Exception {
        asignar(jugador);

        leer(jugador, ruta("/planes/" + plan + "/progreso"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seriesHechas").value(3));
    }

    @Test
    void unCircuitoConResultadoCuentaEnCumplimientoSinSumarVolumen() throws Exception {
        String serieKilos = "{\"tipoCarga\": \"KILOS_FIJOS\", \"kilos\": 80, \"repeticiones\": 10}";
        String cuerpo = "{\"nombre\": \"Circuito\", \"semanas\": [{\"dias\": [{\"numero\": 1, \"ejercicios\": ["
                + "{\"ejercicioId\": " + sentadilla.getId()
                + ", \"circuito\": true, \"vueltas\": 4, \"series\": [" + serieKilos + "]}, "
                + "{\"ejercicioId\": " + sentadilla.getId()
                + ", \"combinadoConAnterior\": true, \"series\": [" + serieKilos + "]}"
                + "]}]}]}";
        String plantillaCircuito = mvc.perform(post("/api/plantillas").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int plantillaCircuitoId = JsonPath.read(plantillaCircuito, "$.id");
        String asignado = mvc.perform(post("/api/plantillas/" + plantillaCircuitoId + "/asignaciones")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jugadorIds\": [" + jugador.getId() + "], \"fechaInicio\": \"" + hoy + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int planCircuito = JsonPath.read(asignado, "$[0].id");
        bajarALaBase();

        String planJson = leer(jugador, ruta("/planes/" + planCircuito))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        int ejercicioCabezaId = JsonPath.read(planJson, "$.semanas[0].dias[0].ejercicios[0].id");

        mvc.perform(post(ruta("/planes/" + planCircuito + "/ejercicios/" + ejercicioCabezaId + "/circuito"))
                        .with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vueltasCompletadas\": 4, \"duracionSegundos\": 720, "
                                + "\"tiemposVueltas\": [180, 180, 180, 180]}"))
                .andExpect(status().isCreated());
        bajarALaBase();

        leer(jugador, ruta("/planes/" + planCircuito + "/progreso"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seriesPlanificadas").value(2))
                .andExpect(jsonPath("$.seriesHechas").value(2))
                .andExpect(jsonPath("$.porcentaje").value(100.0))
                .andExpect(jsonPath("$.semanas[0].volumen").value(0.0));
    }

    // Historial de un ejercicio

    @Test
    void elHistorialTraeTodosLosResultadosYElPesoMaximo() throws Exception {
        for (Usuario lector : List.of(jugador, entrenador, admin)) {
            leer(lector, ruta("/progreso/ejercicios/" + sentadilla.getId()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.ejercicioId").value(sentadilla.getId()))
                    .andExpect(jsonPath("$.ejercicioNombre").value(sentadilla.getNombre()))
                    .andExpect(jsonPath("$.cantidadSeries").value(3))
                    .andExpect(jsonPath("$.pesoMaximo").value(100.0))
                    .andExpect(jsonPath("$.resultados[0].serieId").value(deHoy))
                    .andExpect(jsonPath("$.resultados[0].fecha").value(hoy.toString()))
                    .andExpect(jsonPath("$.resultados[*].planId").value(contains(plan, plan, plan)));
        }
    }

    @Test
    void siElEntrenadorQuitaUnaSerieSuResultadoSigueEnElHistorialPeroNoEnElPlan() throws Exception {
        mvc.perform(delete(ruta("/planes/" + plan + "/series/" + pasadaKilos)).with(conCredenciales(entrenador)))
                .andExpect(status().isOk());
        bajarALaBase();

        leer(jugador, ruta("/progreso/ejercicios/" + sentadilla.getId()))
                .andExpect(jsonPath("$.cantidadSeries").value(3))
                .andExpect(jsonPath("$.pesoMaximo").value(100.0))
                .andExpect(jsonPath("$.resultados[*].serieId").value(containsInAnyOrder(deHoy, pasadaSinCarga, null)));
        leer(jugador, ruta("/planes/" + plan + "/progreso"))
                .andExpect(jsonPath("$.seriesPlanificadas").value(3))
                .andExpect(jsonPath("$.seriesHechas").value(2))
                .andExpect(jsonPath("$.semanas[*].volumen").value(contains(0.0, 240.0)));
    }

    @Test
    void sinResultadosEnElEjercicioElPesoMaximoEsNull() throws Exception {
        Ejercicio otro = datos.ejercicio("P");

        leer(jugador, ruta("/progreso/ejercicios/" + otro.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cantidadSeries").value(0))
                .andExpect(jsonPath("$.pesoMaximo").value(nullValue()))
                .andExpect(jsonPath("$.resultados").isEmpty());
    }

    // Acceso y errores

    @Test
    void otroJugadorYUnEntrenadorAjenoReciben403() throws Exception {
        for (Usuario usuario : List.of(otroJugador, otroEntrenador)) {
            for (String ruta : List.of(ruta("/planes/" + plan + "/progreso"),
                    ruta("/progreso/ejercicios/" + sentadilla.getId()))) {
                leer(usuario, ruta)
                        .andExpect(status().isForbidden())
                        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
            }
        }
    }

    @Test
    void unPlanInexistenteODeOtroJugadorUnEjercicioOUnJugadorInexistenteDan404() throws Exception {
        int ajeno = asignar(otroJugador);
        for (String ruta : List.of(
                ruta("/planes/999999/progreso"),
                ruta("/planes/" + ajeno + "/progreso"),
                ruta("/progreso/ejercicios/999999"),
                "/api/jugadores/999999/planes/" + plan + "/progreso",
                "/api/jugadores/999999/progreso/ejercicios/" + sentadilla.getId())) {
            leer(admin, ruta)
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        }
    }

    @Test
    void sinCredencialesDa401() throws Exception {
        mvc.perform(get(ruta("/planes/" + plan + "/progreso"))).andExpect(status().isUnauthorized());
        mvc.perform(get(ruta("/progreso/ejercicios/" + sentadilla.getId()))).andExpect(status().isUnauthorized());
    }
}
