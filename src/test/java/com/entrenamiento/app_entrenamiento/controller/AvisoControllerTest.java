package com.entrenamiento.app_entrenamiento.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManager;

// Avisos (T143, decisión 159) contra PostgreSQL: se escriben con la acción que
// los origina, ENTRENAMIENTO_EMPEZADO y DIA_TERMINADO una sola vez por día, y
// cada usuario lee y marca leídos solo los suyos.
class AvisoControllerTest extends ApiTest {

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManager em;

    @Autowired
    Clock clock;

    private Usuario entrenador;
    private Usuario otroEntrenador;
    private Usuario jugador;
    private Usuario admin;
    private Ejercicio sentadilla;

    private LocalDate hoy;
    private int plantilla;
    private int plan;
    private int diaDeHoy;
    // Las dos series del ejercicio del día de hoy.
    private int serie1;
    private int serie2;

    @BeforeEach
    void preparar() throws Exception {
        entrenador = datos.entrenador();
        otroEntrenador = datos.entrenador();
        jugador = datos.jugadorDe(entrenador);
        admin = usuarios.save(new Usuario("Admin", "admin-avisos@test", "x", Rol.ADMIN, true));
        sentadilla = datos.ejercicio("P");
        hoy = LocalDate.now(clock);

        // Dos semanas desde hoy: la 1 tiene el día de hoy, con un ejercicio de 2 series.
        String dia = "{\"dias\": [{\"numero\": 1, \"ejercicios\": [{\"ejercicioId\": " + sentadilla.getId()
                + ", \"series\": [{\"tipoCarga\": \"SIN_CARGA\", \"repeticiones\": 5}, "
                + "{\"tipoCarga\": \"SIN_CARGA\", \"repeticiones\": 5}]}]}]}";
        String cuerpo = "{\"nombre\": \"Fuerza\", \"semanas\": [" + dia + ", " + dia + "]}";
        plantilla = JsonPath.read(mvc.perform(post("/api/plantillas").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");
        plan = asignar();
        String json = mvc.perform(get("/api/jugadores/" + jugador.getId() + "/planes/" + plan)
                        .with(conCredenciales(admin)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        diaDeHoy = JsonPath.read(json, "$.semanas[0].dias[0].id");
        serie1 = JsonPath.read(json, "$.semanas[0].dias[0].ejercicios[0].series[0].id");
        serie2 = JsonPath.read(json, "$.semanas[0].dias[0].ejercicios[0].series[1].id");
    }

    private int asignar() throws Exception {
        String respuesta = mvc.perform(post("/api/plantillas/" + plantilla + "/asignaciones")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jugadorIds\": [" + jugador.getId() + "], \"fechaInicio\": \"" + hoy + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        bajarALaBase();
        return JsonPath.read(respuesta, "$[0].id");
    }

    private String base() {
        return "/api/jugadores/" + jugador.getId() + "/planes/" + plan;
    }

    private void registrar(int serieId) throws Exception {
        mvc.perform(post(base() + "/series/" + serieId + "/resultado").with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": 100, \"repeticiones\": 5}"))
                .andExpect(status().isCreated());
    }

    private void botonTerminado() throws Exception {
        mvc.perform(post(base() + "/dias/" + diaDeHoy + "/terminado").with(conCredenciales(jugador)))
                .andExpect(status().isOk());
    }

    private ResultActions avisosDe(Usuario usuario) throws Exception {
        bajarALaBase();
        return mvc.perform(get("/api/yo/avisos").with(conCredenciales(usuario)));
    }

    private int contar(String tipo) {
        bajarALaBase();
        return jdbc.queryForObject("SELECT count(*) FROM aviso WHERE tipo = ? AND jugador_id = ?", Integer.class,
                tipo, jugador.getId());
    }

    private void bajarALaBase() {
        em.flush();
        em.createNativeQuery("SET CONSTRAINTS ALL IMMEDIATE").executeUpdate();
        em.createNativeQuery("SET CONSTRAINTS ALL DEFERRED").executeUpdate();
        em.clear();
    }

    // Entrenamiento empezado y día terminado

    @Test
    void dosResultadosDelMismoDiaDejanUnSoloEntrenamientoEmpezado() throws Exception {
        registrar(serie1);
        registrar(serie2);

        assertThat(contar("ENTRENAMIENTO_EMPEZADO")).isEqualTo(1);
        avisosDe(entrenador)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.tipo == 'ENTRENAMIENTO_EMPEZADO')]", hasSize(1)))
                .andExpect(jsonPath("$[?(@.tipo == 'ENTRENAMIENTO_EMPEZADO')].diaId").value(diaDeHoy))
                .andExpect(jsonPath("$[?(@.tipo == 'ENTRENAMIENTO_EMPEZADO')].planId").value(plan))
                .andExpect(jsonPath("$[?(@.tipo == 'ENTRENAMIENTO_EMPEZADO')].jugadorId").value(jugador.getId()));
    }

    @Test
    void completarTodasLasSeriesDejaUnDiaTerminadoYElBotonDespuesNoAgregaOtro() throws Exception {
        registrar(serie1);
        assertThat(contar("DIA_TERMINADO")).isZero();
        registrar(serie2);
        assertThat(contar("DIA_TERMINADO")).isEqualTo(1);

        botonTerminado();

        assertThat(contar("DIA_TERMINADO")).isEqualTo(1);
        assertThat(contar("ENTRENAMIENTO_EMPEZADO")).isEqualTo(1);
    }

    @Test
    void elBotonPrimeroYCompletarDespuesTampocoRepite() throws Exception {
        botonTerminado();
        assertThat(contar("DIA_TERMINADO")).isEqualTo(1);
        assertThat(contar("ENTRENAMIENTO_EMPEZADO")).isZero();

        registrar(serie1);
        registrar(serie2);

        assertThat(contar("DIA_TERMINADO")).isEqualTo(1);
        assertThat(contar("ENTRENAMIENTO_EMPEZADO")).isEqualTo(1);
    }

    @Test
    void deshacerElBotonYCompletarElDiaNoVuelveAAvisar() throws Exception {
        botonTerminado();
        mvc.perform(delete(base() + "/dias/" + diaDeHoy + "/terminado").with(conCredenciales(jugador)))
                .andExpect(status().isNoContent());

        registrar(serie1);
        registrar(serie2);

        assertThat(contar("DIA_TERMINADO")).isEqualTo(1);
    }

    @Test
    void unCircuitoConResultadoCuentaParaCompletarElDia() throws Exception {
        // Se suma un circuito de una serie al día de hoy: el día pasa a 3 series planificadas.
        String conCircuito = mvc.perform(post(base() + "/dias/" + diaDeHoy + "/ejercicios")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ejercicioId\": " + sentadilla.getId()
                                + ", \"circuito\": true, \"vueltas\": 3, "
                                + "\"series\": [{\"tipoCarga\": \"SIN_CARGA\", \"segundos\": 30}]}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int circuitoId = JsonPath.read(conCircuito, "$.semanas[0].dias[0].ejercicios[1].id");
        registrar(serie1);
        registrar(serie2);
        assertThat(contar("DIA_TERMINADO")).isZero();

        mvc.perform(post(base() + "/ejercicios/" + circuitoId + "/circuito").with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vueltasCompletadas\": 3, \"duracionSegundos\": 330, "
                                + "\"tiemposVueltas\": [100, 110, 120]}"))
                .andExpect(status().isCreated());

        assertThat(contar("DIA_TERMINADO")).isEqualTo(1);
        assertThat(contar("ENTRENAMIENTO_EMPEZADO")).isEqualTo(1);
    }

    // Dolor alto (T151)

    private void cargarSensacion(String metodo, int dolor) throws Exception {
        String ruta = base() + "/dias/" + diaDeHoy + "/sensacion";
        String cuerpo = "{\"cansancio\": 3, \"esfuerzo\": 4, \"dolor\": " + dolor + "}";
        var pedido = metodo.equals("POST") ? post(ruta) : put(ruta);
        mvc.perform(pedido.with(conCredenciales(jugador)).contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().is2xxSuccessful());
    }

    private void activarRpe() throws Exception {
        mvc.perform(patch("/api/jugadores/" + jugador.getId() + "/funciones").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rpe\": true}"))
                .andExpect(status().isOk());
    }

    @Test
    void elDolorAltoAvisaUnaSolaVezPorDiaAunqueSeEdite() throws Exception {
        activarRpe();
        cargarSensacion("POST", 4);
        assertThat(contar("DOLOR_ALTO")).isEqualTo(1);

        cargarSensacion("PUT", 2);
        cargarSensacion("PUT", 5);

        assertThat(contar("DOLOR_ALTO")).isEqualTo(1);
        avisosDe(entrenador)
                .andExpect(jsonPath("$[?(@.tipo == 'DOLOR_ALTO')]", hasSize(1)))
                .andExpect(jsonPath("$[?(@.tipo == 'DOLOR_ALTO')].diaId").value(diaDeHoy));
    }

    @Test
    void conDolorTresNoAvisaYLaEdicionDeTresACuatroSi() throws Exception {
        activarRpe();
        cargarSensacion("POST", 3);
        assertThat(contar("DOLOR_ALTO")).isZero();

        cargarSensacion("PUT", 4);

        assertThat(contar("DOLOR_ALTO")).isEqualTo(1);
    }

    // Otros tipos

    @Test
    void elComentarioEnAltaYEnEdicionDejaDosAvisos() throws Exception {
        String ruta = base() + "/dias/" + diaDeHoy + "/comentario";
        mvc.perform(post(ruta).with(conCredenciales(jugador)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"texto\": \"Bien\"}"))
                .andExpect(status().isCreated());
        mvc.perform(put(ruta).with(conCredenciales(jugador)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"texto\": \"Mejor\"}"))
                .andExpect(status().isOk());

        assertThat(contar("COMENTARIO")).isEqualTo(2);
        String json = avisosDe(entrenador)
                .andExpect(jsonPath("$[?(@.tipo == 'COMENTARIO')]", hasSize(2)))
                .andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<List<Integer>>read(json, "$[?(@.tipo == 'COMENTARIO')].diaId"))
                .containsExactly(diaDeHoy, diaDeHoy);
    }

    @Test
    void unRMManualAvisaAlEntrenadorConElEjercicio() throws Exception {
        mvc.perform(post("/api/jugadores/" + jugador.getId() + "/rm").with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ejercicioId\": " + sentadilla.getId() + ", \"peso\": 120}"))
                .andExpect(status().isCreated());

        avisosDe(entrenador)
                .andExpect(jsonPath("$[?(@.tipo == 'RM_NUEVO')]", hasSize(1)))
                .andExpect(jsonPath("$[?(@.tipo == 'RM_NUEVO')].ejercicioId").value(sentadilla.getId()))
                .andExpect(jsonPath("$[?(@.tipo == 'RM_NUEVO')].ejercicioNombre").value(sentadilla.getNombre()));
    }

    @Test
    void unRMAutomaticoPorUnResultadoDeUnaRepeticionAvisaYUnaEdicionDelRMNo() throws Exception {
        mvc.perform(post(base() + "/series/" + serie1 + "/resultado").with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": 150, \"repeticiones\": 1}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rmActualizado").value(true));
        assertThat(contar("RM_NUEVO")).isEqualTo(1);

        int rmId = JsonPath.read(mvc.perform(get("/api/jugadores/" + jugador.getId() + "/rm")
                        .with(conCredenciales(jugador)))
                .andReturn().getResponse().getContentAsString(), "$[0].historial[0].id");
        mvc.perform(put("/api/jugadores/" + jugador.getId() + "/rm/" + rmId).with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": 155, \"fecha\": \"" + hoy + "\"}"))
                .andExpect(status().isOk());

        assertThat(contar("RM_NUEVO")).isEqualTo(1);
    }

    @Test
    void asignarUnPlanAvisaAlJugadorYNoAlEntrenador() throws Exception {
        avisosDe(jugador)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].tipo").value("PLAN_ASIGNADO"))
                .andExpect(jsonPath("$[0].planId").value(plan))
                .andExpect(jsonPath("$[0].jugadorId").value(jugador.getId()))
                .andExpect(jsonPath("$[0].leidoEn").value(nullValue()));
        avisosDe(entrenador).andExpect(jsonPath("$[?(@.tipo == 'PLAN_ASIGNADO')]", hasSize(0)));
    }

    // Lectura y leído: cada uno ve solo lo suyo

    @Test
    void cadaUsuarioVeSoloSusAvisos() throws Exception {
        registrar(serie1);

        avisosDe(entrenador)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].tipo").value("ENTRENAMIENTO_EMPEZADO"))
                .andExpect(jsonPath("$[0].jugadorNombre").value(jugador.getNombre()));
        avisosDe(jugador)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].tipo").value("PLAN_ASIGNADO"));
        avisosDe(otroEntrenador).andExpect(jsonPath("$", hasSize(0)));
        avisosDe(admin).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void losAvisosVanDelMasNuevoAlMasViejo() throws Exception {
        registrar(serie1);
        mvc.perform(post(base() + "/dias/" + diaDeHoy + "/comentario").with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"texto\": \"Bien\"}"))
                .andExpect(status().isCreated());

        avisosDe(entrenador)
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].tipo").value("COMENTARIO"))
                .andExpect(jsonPath("$[1].tipo").value("ENTRENAMIENTO_EMPEZADO"));
    }

    @Test
    void sinCredencialesDa401() throws Exception {
        mvc.perform(get("/api/yo/avisos")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/yo/avisos/1/leido")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/yo/avisos/leidos")).andExpect(status().isUnauthorized());
    }

    @Test
    void elDestinatarioMarcaLeidoYEsIdempotenteYOtrosNo() throws Exception {
        registrar(serie1);
        int avisoId = JsonPath.read(avisosDe(entrenador).andReturn().getResponse().getContentAsString(), "$[0].id");
        String ruta = "/api/yo/avisos/" + avisoId + "/leido";

        for (Usuario otro : List.of(jugador, otroEntrenador, admin)) {
            mvc.perform(post(ruta).with(conCredenciales(otro))).andExpect(status().isForbidden());
        }
        mvc.perform(post("/api/yo/avisos/999999/leido").with(conCredenciales(entrenador)))
                .andExpect(status().isNotFound());

        String primera = mvc.perform(post(ruta).with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(avisoId))
                .andExpect(jsonPath("$.leidoEn").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        mvc.perform(post(ruta).with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leidoEn").value((String) JsonPath.read(primera, "$.leidoEn")));
        avisosDe(entrenador).andExpect(jsonPath("$[0].leidoEn").isNotEmpty());
    }

    @Test
    void marcarTodosLeidosSoloMarcaLosSinLeerDelUsuarioYEsIdempotente() throws Exception {
        registrar(serie1);
        mvc.perform(post(base() + "/dias/" + diaDeHoy + "/comentario").with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"texto\": \"Bien\"}"))
                .andExpect(status().isCreated());
        String lista = avisosDe(entrenador).andReturn().getResponse().getContentAsString();
        int yaLeido = JsonPath.read(lista, "$[1].id");
        String leidoEn = JsonPath.read(
                mvc.perform(post("/api/yo/avisos/" + yaLeido + "/leido").with(conCredenciales(entrenador)))
                        .andReturn().getResponse().getContentAsString(),
                "$.leidoEn");

        mvc.perform(post("/api/yo/avisos/leidos").with(conCredenciales(entrenador)))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/yo/avisos/leidos").with(conCredenciales(entrenador)))
                .andExpect(status().isNoContent());

        avisosDe(entrenador)
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].leidoEn").isNotEmpty())
                .andExpect(jsonPath("$[1].leidoEn").value(leidoEn));
        avisosDe(jugador).andExpect(jsonPath("$[0].leidoEn").value(nullValue()));
    }
}
