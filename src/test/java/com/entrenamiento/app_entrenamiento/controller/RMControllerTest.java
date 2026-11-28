package com.entrenamiento.app_entrenamiento.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManager;

// RM del jugador: lectura del jugador o su entrenador, carga, edición y
// borrado del propio jugador (decisiones 41 y 79), RM vigente según la
// decisión 28.
class RMControllerTest extends ApiTest {

    @Autowired
    EntityManager em;

    @Autowired
    Clock clock;

    private Usuario entrenador;
    private Usuario jugador;
    private Ejercicio sentadilla;

    @BeforeEach
    void preparar() {
        entrenador = datos.entrenador();
        jugador = datos.jugadorDe(entrenador);
        sentadilla = datos.ejercicio("P");
    }

    private String ruta(Usuario jugador) {
        return "/api/jugadores/" + jugador.getId() + "/rm";
    }

    private MockHttpServletRequestBuilder cargar(Usuario jugador, String cuerpo) {
        return post(ruta(jugador)).contentType(MediaType.APPLICATION_JSON).content(cuerpo);
    }

    private String rm(String peso, LocalDate fecha) {
        return "{\"ejercicioId\": " + sentadilla.getId() + ", \"peso\": " + peso
                + (fecha == null ? "" : ", \"fecha\": \"" + fecha + "\"") + "}";
    }

    // ---------- POST ----------

    @Test
    void elJugadorCargaUnRM() throws Exception {
        LocalDate fecha = LocalDate.now().minusDays(3);

        mvc.perform(cargar(jugador, rm("120.5", fecha)).with(conCredenciales(jugador)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.ejercicioId").value(sentadilla.getId()))
                .andExpect(jsonPath("$.ejercicioNombre").value(sentadilla.getNombre()))
                .andExpect(jsonPath("$.peso").value(120.5))
                .andExpect(jsonPath("$.fecha").value(fecha.toString()));
    }

    @Test
    void sinFechaUsaLaDeHoy() throws Exception {
        mvc.perform(cargar(jugador, rm("100", null)).with(conCredenciales(jugador)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fecha").value(LocalDate.now().toString()));
    }

    @Test
    void pesoMenorOIgualACeroDa400() throws Exception {
        mvc.perform(cargar(jugador, rm("0", null)).with(conCredenciales(jugador)))
                .andExpect(status().isBadRequest());
        mvc.perform(cargar(jugador, rm("-10", null)).with(conCredenciales(jugador)))
                .andExpect(status().isBadRequest());
        mvc.perform(cargar(jugador, "{\"ejercicioId\": " + sentadilla.getId() + "}").with(conCredenciales(jugador)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fechaFuturaDa400() throws Exception {
        mvc.perform(cargar(jugador, rm("100", LocalDate.now().plusDays(1))).with(conCredenciales(jugador)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void elEntrenadorNoCargaRMs() throws Exception {
        mvc.perform(cargar(jugador, rm("100", null)).with(conCredenciales(entrenador)))
                .andExpect(status().isForbidden());
    }

    @Test
    void otroJugadorNoCargaRMs() throws Exception {
        Usuario otro = datos.jugadorDe(entrenador);

        mvc.perform(cargar(jugador, rm("100", null)).with(conCredenciales(otro)))
                .andExpect(status().isForbidden());
    }

    @Test
    void ejercicioInexistenteDa404() throws Exception {
        mvc.perform(cargar(jugador, "{\"ejercicioId\": " + Integer.MAX_VALUE + ", \"peso\": 100}")
                .with(conCredenciales(jugador)))
                .andExpect(status().isNotFound());
    }

    // ---------- GET ----------

    @Test
    void elJugadorYSuEntrenadorVenElVigenteYElHistorial() throws Exception {
        LocalDate hace10 = LocalDate.now().minusDays(10);
        mvc.perform(cargar(jugador, rm("100", hace10)).with(conCredenciales(jugador)))
                .andExpect(status().isCreated());
        mvc.perform(cargar(jugador, rm("90", LocalDate.now().minusDays(2))).with(conCredenciales(jugador)))
                .andExpect(status().isCreated());
        mvc.perform(cargar(jugador, rm("80", LocalDate.now().minusDays(30))).with(conCredenciales(jugador)))
                .andExpect(status().isCreated());

        for (Usuario lector : new Usuario[] { jugador, entrenador }) {
            mvc.perform(get(ruta(jugador)).with(conCredenciales(lector)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(1))
                    .andExpect(jsonPath("$[0].ejercicioId").value(sentadilla.getId()))
                    .andExpect(jsonPath("$[0].ejercicioNombre").value(sentadilla.getNombre()))
                    .andExpect(jsonPath("$[0].vigente.peso").value(90.0))
                    .andExpect(jsonPath("$[0].historial.length()").value(3))
                    .andExpect(jsonPath("$[0].historial[0].peso").value(90.0))
                    .andExpect(jsonPath("$[0].historial[1].peso").value(100.0))
                    .andExpect(jsonPath("$[0].historial[2].peso").value(80.0));
        }
    }

    @Test
    void conLaMismaFechaElVigenteEsElUltimoCargado() throws Exception {
        LocalDate fecha = LocalDate.now().minusDays(1);
        mvc.perform(cargar(jugador, rm("100", fecha)).with(conCredenciales(jugador)));
        mvc.perform(cargar(jugador, rm("95", fecha)).with(conCredenciales(jugador)));

        mvc.perform(get(ruta(jugador)).with(conCredenciales(jugador)))
                .andExpect(jsonPath("$[0].vigente.peso").value(95.0));
    }

    @Test
    void sinRMsDevuelveListaVacia() throws Exception {
        mvc.perform(get(ruta(jugador)).with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void entrenadorAjenoYOtroJugadorReciben403() throws Exception {
        Usuario otroEntrenador = datos.entrenador();
        Usuario otroJugador = datos.jugadorDe(entrenador);

        mvc.perform(get(ruta(jugador)).with(conCredenciales(otroEntrenador)))
                .andExpect(status().isForbidden());
        mvc.perform(get(ruta(jugador)).with(conCredenciales(otroJugador)))
                .andExpect(status().isForbidden());
    }

    @Test
    void jugadorInexistenteDa404() throws Exception {
        mvc.perform(get("/api/jugadores/" + Integer.MAX_VALUE + "/rm").with(conCredenciales(entrenador)))
                .andExpect(status().isNotFound());
    }

    // ---------- PUT y DELETE (T34, decisión 79) ----------

    private LocalDate hoy() {
        return LocalDate.now(clock);
    }

    // Carga un RM como el jugador y devuelve su id.
    private int cargado(Usuario jugador, String peso, LocalDate fecha) throws Exception {
        String json = mvc.perform(cargar(jugador, rm(peso, fecha)).with(conCredenciales(jugador)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        bajarALaBase();
        return JsonPath.read(json, "$.id");
    }

    private MockHttpServletRequestBuilder editar(Usuario jugador, int rmId, String cuerpo) {
        return put(ruta(jugador) + "/" + rmId).contentType(MediaType.APPLICATION_JSON).content(cuerpo);
    }

    private static String edicion(String peso, LocalDate fecha) {
        return "{\"peso\": " + peso + ", \"fecha\": \"" + fecha + "\"}";
    }

    private MockHttpServletRequestBuilder borrar(Usuario jugador, int rmId) {
        return delete(ruta(jugador) + "/" + rmId);
    }

    // Lo que se lee después sale de la base (el test nunca confirma su transacción).
    private void bajarALaBase() {
        em.flush();
        em.clear();
    }

    private String rmsLeidos() throws Exception {
        bajarALaBase();
        return mvc.perform(get(ruta(jugador)).with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void elJugadorEditaUnRM() throws Exception {
        int id = cargado(jugador, "100", hoy().minusDays(5));

        mvc.perform(editar(jugador, id, edicion("110.5", hoy().minusDays(3))).with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.ejercicioId").value(sentadilla.getId()))
                .andExpect(jsonPath("$.ejercicioNombre").value(sentadilla.getNombre()))
                .andExpect(jsonPath("$.peso").value(110.5))
                .andExpect(jsonPath("$.fecha").value(hoy().minusDays(3).toString()));

        String json = rmsLeidos();
        assertThat((Integer) JsonPath.read(json, "$[0].historial.length()")).isEqualTo(1);
        assertThat((Double) JsonPath.read(json, "$[0].vigente.peso")).isEqualTo(110.5);
        assertThat((String) JsonPath.read(json, "$[0].vigente.fecha")).isEqualTo(hoy().minusDays(3).toString());
    }

    @Test
    void editarLaFechaCambiaElVigente() throws Exception {
        int viejo = cargado(jugador, "100", hoy().minusDays(10));
        cargado(jugador, "90", hoy().minusDays(2));

        mvc.perform(editar(jugador, viejo, edicion("100", hoy())).with(conCredenciales(jugador)))
                .andExpect(status().isOk());

        String json = rmsLeidos();
        assertThat((Integer) JsonPath.read(json, "$[0].vigente.id")).isEqualTo(viejo);
        assertThat((Double) JsonPath.read(json, "$[0].vigente.peso")).isEqualTo(100.0);
    }

    @Test
    void borrarElVigenteDejaElAnteriorYBorrarElUltimoDejaLaListaVacia() throws Exception {
        int viejo = cargado(jugador, "100", hoy().minusDays(10));
        int nuevo = cargado(jugador, "90", hoy().minusDays(2));

        mvc.perform(borrar(jugador, nuevo).with(conCredenciales(jugador)))
                .andExpect(status().isNoContent());

        String json = rmsLeidos();
        assertThat((Integer) JsonPath.read(json, "$[0].vigente.id")).isEqualTo(viejo);
        assertThat((Integer) JsonPath.read(json, "$[0].historial.length()")).isEqualTo(1);

        mvc.perform(borrar(jugador, viejo).with(conCredenciales(jugador)))
                .andExpect(status().isNoContent());

        assertThat((Integer) JsonPath.read(rmsLeidos(), "$.length()")).isZero();
    }

    @Test
    void editarConDatosInvalidosDa400SinCambios() throws Exception {
        int id = cargado(jugador, "100", hoy().minusDays(5));
        String antes = rmsLeidos();

        for (String cuerpo : new String[] {
                edicion("0", hoy()),
                edicion("-10", hoy()),
                "{\"fecha\": \"" + hoy() + "\"}",
                "{\"peso\": 110}",
                edicion("110", hoy().plusDays(1)) }) {
            mvc.perform(editar(jugador, id, cuerpo).with(conCredenciales(jugador)))
                    .andExpect(status().isBadRequest());
        }

        assertThat(rmsLeidos()).isEqualTo(antes);
    }

    @Test
    void elEntrenadorYOtroJugadorNoEditanNiBorranSinCambios() throws Exception {
        int id = cargado(jugador, "100", hoy().minusDays(5));
        String antes = rmsLeidos();
        Usuario otro = datos.jugadorDe(entrenador);

        for (Usuario quien : new Usuario[] { entrenador, otro }) {
            mvc.perform(editar(jugador, id, edicion("110", hoy())).with(conCredenciales(quien)))
                    .andExpect(status().isForbidden());
            mvc.perform(borrar(jugador, id).with(conCredenciales(quien)))
                    .andExpect(status().isForbidden());
        }

        assertThat(rmsLeidos()).isEqualTo(antes);
    }

    @Test
    void unRMInexistenteODeOtroJugadorDa404SinCambios() throws Exception {
        Usuario otro = datos.jugadorDe(entrenador);
        int delOtro = cargado(otro, "100", hoy());

        for (int id : new int[] { delOtro, Integer.MAX_VALUE }) {
            mvc.perform(editar(jugador, id, edicion("110", hoy())).with(conCredenciales(jugador)))
                    .andExpect(status().isNotFound());
            mvc.perform(borrar(jugador, id).with(conCredenciales(jugador)))
                    .andExpect(status().isNotFound());
        }
        mvc.perform(editar(jugador, delOtro, edicion("110", hoy()))
                        .with(conCredenciales(entrenador)))
                .andExpect(status().isForbidden());

        bajarALaBase();
        mvc.perform(get(ruta(otro)).with(conCredenciales(otro)))
                .andExpect(jsonPath("$[0].vigente.peso").value(100.0))
                .andExpect(jsonPath("$[0].historial.length()").value(1));
    }

    @Test
    void jugadorInexistenteDa404AlEditarYBorrar() throws Exception {
        int id = cargado(jugador, "100", hoy());

        mvc.perform(put("/api/jugadores/" + Integer.MAX_VALUE + "/rm/" + id)
                        .contentType(MediaType.APPLICATION_JSON).content(edicion("110", hoy()))
                        .with(conCredenciales(jugador)))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/jugadores/" + Integer.MAX_VALUE + "/rm/" + id).with(conCredenciales(jugador)))
                .andExpect(status().isNotFound());
    }

    // Un jugador desactivado está en modo lectura (decisiones 14 y 82): su
    // entrenador lee sus RM, pero cargar, editar y borrar dan 409 sin cambios.
    // Reactivado, vuelve a escribir.
    @Test
    void unJugadorDesactivadoDa409AlCargarEditarYBorrarHastaReactivarlo() throws Exception {
        int id = cargado(jugador, "100", hoy().minusDays(5));
        String antes = rmsLeidos();
        mvc.perform(post("/api/jugadores/" + jugador.getId() + "/desactivar").with(conCredenciales(entrenador)))
                .andExpect(status().isOk());

        mvc.perform(cargar(jugador, rm("120", hoy())).with(conCredenciales(jugador)))
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        mvc.perform(editar(jugador, id, edicion("110", hoy())).with(conCredenciales(jugador)))
                .andExpect(status().isConflict());
        mvc.perform(borrar(jugador, id).with(conCredenciales(jugador))).andExpect(status().isConflict());
        mvc.perform(get(ruta(jugador)).with(conCredenciales(entrenador))).andExpect(status().isOk());
        assertThat(rmsLeidos()).isEqualTo(antes);

        mvc.perform(post("/api/jugadores/" + jugador.getId() + "/reactivar").with(conCredenciales(entrenador)))
                .andExpect(status().isOk());
        mvc.perform(editar(jugador, id, edicion("110", hoy())).with(conCredenciales(jugador)))
                .andExpect(status().isOk());
    }

    @Test
    void sinTokenDa401AlEditarYBorrar() throws Exception {
        int id = cargado(jugador, "100", hoy());

        mvc.perform(editar(jugador, id, edicion("110", hoy()))).andExpect(status().isUnauthorized());
        mvc.perform(borrar(jugador, id)).andExpect(status().isUnauthorized());
    }

    // Plan de una semana que empieza hoy con un día y un ejercicio con estas
    // series. Devuelve su id.
    private int asignarPlanDeHoy(String series) throws Exception {
        String plantilla = mvc.perform(post("/api/plantillas").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Fuerza\", \"semanas\": [{\"dias\": [{\"numero\": 1, "
                                + "\"ejercicios\": [{\"ejercicioId\": " + sentadilla.getId()
                                + ", \"series\": [" + series + "]}]}]}]}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int plantillaId = JsonPath.read(plantilla, "$.id");
        String asignados = mvc.perform(post("/api/plantillas/" + plantillaId + "/asignaciones")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jugadorIds\": [" + jugador.getId() + "], \"fechaInicio\": \"" + hoy() + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        em.flush();
        em.createNativeQuery("SET CONSTRAINTS ALL IMMEDIATE").executeUpdate();
        em.createNativeQuery("SET CONSTRAINTS ALL DEFERRED").executeUpdate();
        em.clear();
        return JsonPath.read(asignados, "$[0].id");
    }

    private String planLeido() throws Exception {
        bajarALaBase();
        return mvc.perform(get("/api/jugadores/" + jugador.getId() + "/plan").with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    // Decisiones 28 y 29: los kilos del plan salen de los RM que quedan.
    @Test
    void losKilosDelPlanUsanElRMEditadoOBorrado() throws Exception {
        asignarPlanDeHoy("{\"tipoCarga\": \"PORCENTAJE_RM\", \"porcentaje\": 50, \"repeticiones\": 5}");
        String kilos = "$.semanas[0].dias[0].ejercicios[0].series[0].kilos";
        int id = cargado(jugador, "100", hoy());
        assertThat((Double) JsonPath.read(planLeido(), kilos)).isEqualTo(50.0);

        mvc.perform(editar(jugador, id, edicion("120", hoy())).with(conCredenciales(jugador)))
                .andExpect(status().isOk());
        assertThat((Double) JsonPath.read(planLeido(), kilos)).isEqualTo(60.0);

        mvc.perform(borrar(jugador, id).with(conCredenciales(jugador)))
                .andExpect(status().isNoContent());
        assertThat((Object) JsonPath.read(planLeido(), kilos)).isNull();
    }

    // Decisión 68: un RM que subió por un resultado se edita y se borra igual,
    // y el resultado no cambia.
    @Test
    void unRMQueSubioPorUnResultadoSeEditaYSeBorraSinTocarElResultado() throws Exception {
        int plan = asignarPlanDeHoy("{\"tipoCarga\": \"KILOS_FIJOS\", \"kilos\": 100, \"repeticiones\": 1}");
        String serie = "$.semanas[0].dias[0].ejercicios[0].series[0]";
        int serieId = JsonPath.read(planLeido(), serie + ".id");
        mvc.perform(post("/api/jugadores/" + jugador.getId() + "/planes/" + plan + "/series/" + serieId
                        + "/resultado")
                        .with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": 110, \"repeticiones\": 1}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rmActualizado").value(true));
        int id = JsonPath.read(rmsLeidos(), "$[0].vigente.id");

        mvc.perform(editar(jugador, id, edicion("105", hoy())).with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.peso").value(105.0));
        assertThat((Double) JsonPath.read(rmsLeidos(), "$[0].vigente.peso")).isEqualTo(105.0);

        mvc.perform(borrar(jugador, id).with(conCredenciales(jugador)))
                .andExpect(status().isNoContent());
        assertThat((Integer) JsonPath.read(rmsLeidos(), "$.length()")).isZero();

        String json = planLeido();
        assertThat((Boolean) JsonPath.read(json, serie + ".hecha")).isTrue();
        assertThat((Double) JsonPath.read(json, serie + ".resultado.peso")).isEqualTo(110.0);
    }
}
