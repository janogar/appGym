package com.entrenamiento.app_entrenamiento.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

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

// Panel del entrenador "Hoy / esta semana" (T83, decisión 125).
class PanelEntrenadorControllerTest extends ApiTest {

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    EntityManager em;

    @Autowired
    Clock clock;

    private Usuario entrenador;
    private Usuario otroEntrenador;
    private Usuario admin;
    private Usuario jugadorA;
    private Usuario jugadorB;
    private Usuario jugadorC;
    private Usuario jugadorDesactivado;
    private Usuario jugadorAjeno;
    private Ejercicio sentadilla;
    private LocalDate hoy;
    private LocalDate lunes;

    @BeforeEach
    void preparar() {
        entrenador = datos.entrenador();
        otroEntrenador = datos.entrenador();
        admin = usuarios.save(new Usuario("Admin", "admin-panel@test", "x", Rol.ADMIN, true));
        jugadorA = crearJugador(entrenador, "Ana", "Pérez", true);
        jugadorB = crearJugador(entrenador, "Bruno", null, true);
        jugadorC = crearJugador(entrenador, "Carla", "Suárez", true);
        jugadorDesactivado = crearJugador(entrenador, "Diego", "Baja", true);
        jugadorAjeno = crearJugador(otroEntrenador, "Eva", null, true);
        sentadilla = datos.ejercicio("P");
        hoy = LocalDate.now(clock);
        lunes = hoy.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private Usuario crearJugador(Usuario deEntrenador, String nombre, String apellido, boolean activo) {
        Usuario u = new Usuario(nombre, nombre.toLowerCase() + "-" + System.nanoTime() + "@test", "hash", Rol.JUGADOR, activo);
        u.setApellido(apellido);
        u.setEntrenador(deEntrenador);
        return usuarios.save(u);
    }

    private void bajarALaBase() {
        em.flush();
        em.createNativeQuery("SET CONSTRAINTS ALL IMMEDIATE").executeUpdate();
        em.createNativeQuery("SET CONSTRAINTS ALL DEFERRED").executeUpdate();
        em.clear();
    }

    private int crearPlanConUnDia(
            Usuario deEntrenador, Usuario jugador, LocalDate fechaInicio, int numeroDia, String tipoCarga, int series)
            throws Exception {
        StringBuilder listaSeries = new StringBuilder();
        for (int i = 0; i < series; i++) {
            if (i > 0) {
                listaSeries.append(",");
            }
            listaSeries.append("{\"tipoCarga\": \"").append(tipoCarga).append("\", \"repeticiones\": 5}");
        }
        String plantillaBody = "{\"nombre\": \"Plan " + jugador.getNombre() + "\", \"semanas\": [{\"dias\": [{"
                + "\"numero\": " + numeroDia + ", \"nombre\": \"Fuerza\", \"ejercicios\": [{"
                + "\"ejercicioId\": " + sentadilla.getId() + ", \"series\": [" + listaSeries + "]}]}]}]}";
        String plantillaJson = mvc.perform(post("/api/plantillas").with(conCredenciales(deEntrenador))
                        .contentType(MediaType.APPLICATION_JSON).content(plantillaBody))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int plantillaId = JsonPath.read(plantillaJson, "$.id");

        String asignadoJson = mvc.perform(post("/api/plantillas/" + plantillaId + "/asignaciones")
                        .with(conCredenciales(deEntrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jugadorIds\": [" + jugador.getId() + "], \"fechaInicio\": \"" + fechaInicio + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        bajarALaBase();
        return JsonPath.read(asignadoJson, "$[0].id");
    }

    private String leerPlan(Usuario jugador, int planId) throws Exception {
        return mvc.perform(get("/api/jugadores/" + jugador.getId() + "/planes/" + planId)
                        .with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private ResultActions pedirPanel(Usuario usuario) throws Exception {
        return mvc.perform(get("/api/entrenador/panel").with(conCredenciales(usuario)));
    }

    @Test
    void devuelveJugadoresActivosConHoySemanaCumplimientoRmYComentarios() throws Exception {
        // Jugador A: día hoy (SIN_CARGA, 2 series), completa ambas -> 100 %, entrenó hoy.
        // Además tiene un RM de esta semana y uno de la semana pasada (que no entra), y un comentario sin leer.
        int numeroHoy = hoy.getDayOfWeek().getValue();
        int planA = crearPlanConUnDia(entrenador, jugadorA, lunes, numeroHoy, "SIN_CARGA", 2);
        String jsonA = leerPlan(jugadorA, planA);
        int diaA = JsonPath.read(jsonA, "$.semanas[0].dias[0].id");
        int serieA1 = JsonPath.read(jsonA, "$.semanas[0].dias[0].ejercicios[0].series[0].id");
        int serieA2 = JsonPath.read(jsonA, "$.semanas[0].dias[0].ejercicios[0].series[1].id");

        for (int serieId : new int[] { serieA1, serieA2 }) {
            mvc.perform(post("/api/jugadores/" + jugadorA.getId() + "/planes/" + planA + "/series/" + serieId + "/resultado")
                            .with(conCredenciales(jugadorA))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"peso\": 0, \"repeticiones\": 5}"))
                    .andExpect(status().isCreated());
        }
        mvc.perform(post("/api/jugadores/" + jugadorA.getId() + "/rm")
                        .with(conCredenciales(jugadorA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ejercicioId\": " + sentadilla.getId() + ", \"peso\": 90, \"fecha\": \"" + lunes.minusDays(2) + "\"}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/jugadores/" + jugadorA.getId() + "/rm")
                        .with(conCredenciales(jugadorA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ejercicioId\": " + sentadilla.getId() + ", \"peso\": 105, \"fecha\": \"" + hoy + "\"}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/jugadores/" + jugadorA.getId() + "/planes/" + planA + "/dias/" + diaA + "/comentario")
                        .with(conCredenciales(jugadorA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"texto\": \"Excelente sesión\"}"))
                .andExpect(status().isCreated());

        // Jugador B: plan con día futuro movido por el entrenador a hoy, 2 series sin hacer -> 0 % (< 70 %, cumplimientoBajo=true).
        int planB = crearPlanConUnDia(entrenador, jugadorB, lunes.plusDays(7), 1, "SIN_CARGA", 2);
        String jsonB = leerPlan(jugadorB, planB);
        int diaB = JsonPath.read(jsonB, "$.semanas[0].dias[0].id");
        mvc.perform(post("/api/jugadores/" + jugadorB.getId() + "/planes/" + planB + "/dias/" + diaB + "/mover")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fecha\": \"" + hoy + "\"}"))
                .andExpect(status().isOk());

        // Jugador C: sin plan activo. Desactivado y ajeno: también con plan para verificar que no aparecen.
        crearPlanConUnDia(entrenador, jugadorDesactivado, lunes, numeroHoy, "SIN_CARGA", 1);
        mvc.perform(post("/api/jugadores/" + jugadorDesactivado.getId() + "/desactivar")
                        .with(conCredenciales(entrenador)))
                .andExpect(status().isOk());
        crearPlanConUnDia(otroEntrenador, jugadorAjeno, lunes, numeroHoy, "SIN_CARGA", 1);
        bajarALaBase();

        pedirPanel(entrenador)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hoy").value(hoy.toString()))
                .andExpect(jsonPath("$.inicioSemana").value(lunes.toString()))
                .andExpect(jsonPath("$.finSemana").value(lunes.plusDays(6).toString()))
                .andExpect(jsonPath("$.jugadores", hasSize(3)))
                .andExpect(jsonPath("$.jugadores[0].id").value(jugadorA.getId()))
                .andExpect(jsonPath("$.jugadores[0].planActivoId").value(planA))
                .andExpect(jsonPath("$.jugadores[0].tieneDiaHoy").value(true))
                .andExpect(jsonPath("$.jugadores[0].entrenoHoy").value(true))
                .andExpect(jsonPath("$.jugadores[0].diasPlanificadosSemana").value(1))
                .andExpect(jsonPath("$.jugadores[0].diasEntrenadosSemana").value(1))
                .andExpect(jsonPath("$.jugadores[0].seriesPlanificadasSemana").value(2))
                .andExpect(jsonPath("$.jugadores[0].seriesHechasSemana").value(2))
                .andExpect(jsonPath("$.jugadores[0].cumplimientoSemana").value(100.0))
                .andExpect(jsonPath("$.jugadores[0].cumplimientoBajo").value(false))
                .andExpect(jsonPath("$.jugadores[0].rmNuevos", hasSize(1)))
                .andExpect(jsonPath("$.jugadores[0].rmNuevos[0].peso").value(105.0))
                .andExpect(jsonPath("$.jugadores[0].comentariosSinLeer", hasSize(1)))
                .andExpect(jsonPath("$.jugadores[0].comentariosSinLeer[0].texto").value("Excelente sesión"))
                .andExpect(jsonPath("$.jugadores[1].id").value(jugadorB.getId()))
                .andExpect(jsonPath("$.jugadores[1].tieneDiaHoy").value(true))
                .andExpect(jsonPath("$.jugadores[1].entrenoHoy").value(false))
                .andExpect(jsonPath("$.jugadores[1].cumplimientoSemana").value(0.0))
                .andExpect(jsonPath("$.jugadores[1].cumplimientoBajo").value(true))
                .andExpect(jsonPath("$.jugadores[2].id").value(jugadorC.getId()))
                .andExpect(jsonPath("$.jugadores[2].planActivoId").value(nullValue()))
                .andExpect(jsonPath("$.jugadores[2].cumplimientoSemana").value(nullValue()))
                .andExpect(jsonPath("$.jugadores[2].cumplimientoBajo").value(false));

        // Marcar leído lo saca del panel; editar el comentario lo vuelve a mostrar.
        mvc.perform(post("/api/jugadores/" + jugadorA.getId() + "/planes/" + planA + "/dias/" + diaA + "/comentario/leido")
                        .with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leidoEn").isNotEmpty());
        bajarALaBase();

        pedirPanel(entrenador)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jugadores[0].comentariosSinLeer", hasSize(0)));

        mvc.perform(put("/api/jugadores/" + jugadorA.getId() + "/planes/" + planA + "/dias/" + diaA + "/comentario")
                        .with(conCredenciales(jugadorA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"texto\": \"Me dolió un poco el hombro\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leidoEn").value(nullValue()));
        bajarALaBase();

        pedirPanel(entrenador)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jugadores[0].comentariosSinLeer", hasSize(1)))
                .andExpect(jsonPath("$.jugadores[0].comentariosSinLeer[0].texto").value("Me dolió un poco el hombro"))
                .andExpect(jsonPath("$.jugadores[0].comentariosSinLeer[0].editadoEn").isNotEmpty());
    }

    @Test
    void unCircuitoConResultadoCuentaComoEntrenadoHoyYEnElCumplimientoSemanal() throws Exception {
        int numeroHoy = hoy.getDayOfWeek().getValue();
        String serie = "{\"tipoCarga\": \"SIN_CARGA\", \"segundos\": 30}";
        String plantillaBody = "{\"nombre\": \"Circuito panel\", \"semanas\": [{\"dias\": [{"
                + "\"numero\": " + numeroHoy + ", \"ejercicios\": ["
                + "{\"ejercicioId\": " + sentadilla.getId()
                + ", \"circuito\": true, \"vueltas\": 3, \"series\": [" + serie + "]}, "
                + "{\"ejercicioId\": " + sentadilla.getId()
                + ", \"combinadoConAnterior\": true, \"series\": [" + serie + "]}"
                + "]}]}]}";
        String plantillaJson = mvc.perform(post("/api/plantillas").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content(plantillaBody))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int plantillaId = JsonPath.read(plantillaJson, "$.id");
        String asignadoJson = mvc.perform(post("/api/plantillas/" + plantillaId + "/asignaciones")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jugadorIds\": [" + jugadorC.getId() + "], \"fechaInicio\": \"" + lunes + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int planC = JsonPath.read(asignadoJson, "$[0].id");
        bajarALaBase();

        // Antes de registrar el circuito: tiene día hoy, no entrenó, 0/2 = 0 %.
        pedirPanel(entrenador)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jugadores[2].id").value(jugadorC.getId()))
                .andExpect(jsonPath("$.jugadores[2].tieneDiaHoy").value(true))
                .andExpect(jsonPath("$.jugadores[2].entrenoHoy").value(false))
                .andExpect(jsonPath("$.jugadores[2].seriesPlanificadasSemana").value(2))
                .andExpect(jsonPath("$.jugadores[2].seriesHechasSemana").value(0))
                .andExpect(jsonPath("$.jugadores[2].cumplimientoSemana").value(0.0))
                .andExpect(jsonPath("$.jugadores[2].cumplimientoBajo").value(true));

        int circuitoId = JsonPath.read(leerPlan(jugadorC, planC), "$.semanas[0].dias[0].ejercicios[0].id");
        mvc.perform(post("/api/jugadores/" + jugadorC.getId() + "/planes/" + planC + "/ejercicios/"
                        + circuitoId + "/circuito")
                        .with(conCredenciales(jugadorC))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vueltasCompletadas\": 3, \"duracionSegundos\": 540}"))
                .andExpect(status().isCreated());
        bajarALaBase();

        // Con el circuito hecho: entrenó hoy y cuenta ambas series (2/2 = 100 %).
        pedirPanel(entrenador)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jugadores[2].id").value(jugadorC.getId()))
                .andExpect(jsonPath("$.jugadores[2].tieneDiaHoy").value(true))
                .andExpect(jsonPath("$.jugadores[2].entrenoHoy").value(true))
                .andExpect(jsonPath("$.jugadores[2].diasPlanificadosSemana").value(1))
                .andExpect(jsonPath("$.jugadores[2].diasEntrenadosSemana").value(1))
                .andExpect(jsonPath("$.jugadores[2].seriesPlanificadasSemana").value(2))
                .andExpect(jsonPath("$.jugadores[2].seriesHechasSemana").value(2))
                .andExpect(jsonPath("$.jugadores[2].cumplimientoSemana").value(100.0))
                .andExpect(jsonPath("$.jugadores[2].cumplimientoBajo").value(false));
    }

    @Test
    void otroRolRecibe403YSinCredenciales401() throws Exception {
        pedirPanel(jugadorA)
                .andExpect(status().isForbidden())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        pedirPanel(admin)
                .andExpect(status().isForbidden())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        mvc.perform(get("/api/entrenador/panel"))
                .andExpect(status().isUnauthorized());
    }
}
