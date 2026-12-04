package com.entrenamiento.app_entrenamiento.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.ResultadoCircuito;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.ResultadoCircuitoRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManager;

// Resultado del circuito del plan asignado (T129, decisión 154).
class ResultadoCircuitoControllerTest extends ApiTest {

    @Autowired UsuarioRepository usuarios;
    @Autowired ResultadoCircuitoRepository resultados;
    @Autowired EntityManager em;
    @Autowired Clock clock;

    private Usuario entrenador;
    private Usuario jugador;
    private Usuario otroJugador;
    private Usuario admin;
    private Ejercicio sentadilla;
    private Ejercicio plancha;

    private LocalDate hoy;
    private int plantilla;
    private int plan;
    private int pasadoCircuito;
    private int hoyCircuito;
    private int hoySegundo;
    private int hoySuelto;
    private int futuroCircuito;

    @BeforeEach
    void preparar() throws Exception {
        entrenador = datos.entrenador();
        jugador = datos.jugadorDe(entrenador);
        otroJugador = datos.jugadorDe(entrenador);
        admin = usuarios.save(new Usuario("Admin", "admin-circuito@test", "x", Rol.ADMIN, true));
        sentadilla = datos.ejercicio("P");
        plancha = datos.ejercicio("WU");
        hoy = LocalDate.now(clock);

        plantilla = JsonPath.read(crearPlantilla(), "$.id");
        plan = asignar(jugador);
        String json = leer(admin, "/planes/" + plan).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        pasadoCircuito = JsonPath.read(json, "$.semanas[0].dias[0].ejercicios[0].id");
        hoyCircuito = JsonPath.read(json, "$.semanas[1].dias[0].ejercicios[0].id");
        hoySegundo = JsonPath.read(json, "$.semanas[1].dias[0].ejercicios[1].id");
        hoySuelto = JsonPath.read(json, "$.semanas[1].dias[0].ejercicios[2].id");
        futuroCircuito = JsonPath.read(json, "$.semanas[2].dias[0].ejercicios[0].id");
    }

    // Semana 1 (pasado): circuito de 2 ejercicios.
    // Semana 2 (hoy): circuito de 2 ejercicios (5 vueltas) + 1 ejercicio suelto.
    // Semana 3 (futuro): circuito libre.
    private String crearPlantilla() throws Exception {
        String serie = "{\"tipoCarga\": \"SIN_CARGA\", \"segundos\": 30}";
        String ejCircuito = "{\"ejercicioId\": %d, \"circuito\": true, \"vueltas\": %s, \"series\": [" + serie + "]}";
        String ejCombinado = "{\"ejercicioId\": %d, \"combinadoConAnterior\": true, \"series\": [" + serie + "]}";
        String ejSuelto = "{\"ejercicioId\": %d, \"series\": [" + serie + "]}";

        String sem1 = "{\"dias\": [{\"numero\": 1, \"ejercicios\": ["
                + ejCircuito.formatted(sentadilla.getId(), "4") + ", "
                + ejCombinado.formatted(plancha.getId()) + "]}]}";
        String sem2 = "{\"dias\": [{\"numero\": 1, \"ejercicios\": ["
                + ejCircuito.formatted(sentadilla.getId(), "5") + ", "
                + ejCombinado.formatted(plancha.getId()) + ", "
                + ejSuelto.formatted(sentadilla.getId()) + "]}]}";
        String sem3 = "{\"dias\": [{\"numero\": 1, \"ejercicios\": ["
                + ejCircuito.formatted(sentadilla.getId(), "null") + "]}]}";

        String cuerpo = "{\"nombre\": \"Circuitos\", \"semanas\": [" + sem1 + ", " + sem2 + ", " + sem3 + "]}";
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

    private ResultActions leer(Usuario usuario, String ruta) throws Exception {
        return mvc.perform(get("/api/jugadores/" + jugador.getId() + ruta).with(conCredenciales(usuario)));
    }

    private String ruta(int jugadorId, int planId, int ejercicioId) {
        return "/api/jugadores/" + jugadorId + "/planes/" + planId + "/ejercicios/" + ejercicioId + "/circuito";
    }

    private String ruta(int ejercicioId) {
        return ruta(jugador.getId(), plan, ejercicioId);
    }

    private static MockHttpServletRequestBuilder conCuerpo(MockHttpServletRequestBuilder pedido, String cuerpo) {
        return pedido.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
    }

    private ResultActions como(Usuario usuario, MockHttpServletRequestBuilder pedido) throws Exception {
        return mvc.perform(pedido.with(conCredenciales(usuario)));
    }

    private void bajarALaBase() {
        em.flush();
        em.createNativeQuery("SET CONSTRAINTS ALL IMMEDIATE").executeUpdate();
        em.createNativeQuery("SET CONSTRAINTS ALL DEFERRED").executeUpdate();
        em.clear();
    }

    private ResultadoCircuito desdeLaBase(int ejercicioId) {
        bajarALaBase();
        return resultados.findByEjercicioDiaId(ejercicioId).orElseThrow();
    }

    @Test
    void elJugadorRegistraEditaYBorraYLaLecturaMarcaTodasLasSeriesDelCircuitoHechas() throws Exception {
        String cuerpo = "{\"vueltasCompletadas\": 5, \"duracionSegundos\": 1112, "
                + "\"tiemposVueltas\": [215, 220, 225, 230, 222]}";

        como(jugador, conCuerpo(post(ruta(hoyCircuito)), cuerpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ejercicioDiaId").value(hoyCircuito))
                .andExpect(jsonPath("$.fecha").value(hoy.toString()))
                .andExpect(jsonPath("$.vueltasCompletadas").value(5))
                .andExpect(jsonPath("$.duracionSegundos").value(1112))
                .andExpect(jsonPath("$.tiemposVueltas", contains(215, 220, 225, 230, 222)));

        ResultadoCircuito guardado = desdeLaBase(hoyCircuito);
        assertThat(guardado.getJugador().getId()).isEqualTo(jugador.getId());
        assertThat(guardado.getVueltasCompletadas()).isEqualTo(5);
        assertThat(guardado.getDuracionSegundos()).isEqualTo(1112);
        assertThat(guardado.getTiemposVueltas()).containsExactly(215, 220, 225, 230, 222);

        String diaHoy = "$.semanas[1].dias[0]";
        for (Usuario lector : List.of(jugador, entrenador, admin)) {
            for (String rutaPlan : List.of("/plan", "/planes/" + plan)) {
                leer(lector, rutaPlan)
                        .andExpect(status().isOk())
                        .andExpect(jsonPath(diaHoy + ".ejercicios[0].resultadoCircuito.vueltasCompletadas").value(5))
                        .andExpect(jsonPath(diaHoy + ".ejercicios[0].resultadoCircuito.duracionSegundos").value(1112))
                        .andExpect(jsonPath(diaHoy + ".ejercicios[0].resultadoCircuito.tiemposVueltas",
                                contains(215, 220, 225, 230, 222)))
                        .andExpect(jsonPath(diaHoy + ".ejercicios[0].series[0].hecha").value(true))
                        .andExpect(jsonPath(diaHoy + ".ejercicios[0].series[0].resultado").value(nullValue()))
                        .andExpect(jsonPath(diaHoy + ".ejercicios[1].resultadoCircuito").value(nullValue()))
                        .andExpect(jsonPath(diaHoy + ".ejercicios[1].series[0].hecha").value(true))
                        .andExpect(jsonPath(diaHoy + ".ejercicios[2].series[0].hecha").value(false));
            }
        }

        // Edición dentro de los 7 días.
        como(jugador, conCuerpo(put(ruta(hoyCircuito)),
                "{\"vueltasCompletadas\": 4, \"duracionSegundos\": 880, \"tiemposVueltas\": [210, 220, 225, 225]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vueltasCompletadas").value(4))
                .andExpect(jsonPath("$.duracionSegundos").value(880))
                .andExpect(jsonPath("$.tiemposVueltas", contains(210, 220, 225, 225)));

        // Borrado: vuelve a pendiente.
        como(jugador, delete(ruta(hoyCircuito))).andExpect(status().isNoContent());
        bajarALaBase();
        assertThat(resultados.findByEjercicioDiaId(hoyCircuito)).isEmpty();
        leer(jugador, "/plan")
                .andExpect(jsonPath(diaHoy + ".ejercicios[0].resultadoCircuito").value(nullValue()))
                .andExpect(jsonPath(diaHoy + ".ejercicios[0].series[0].hecha").value(false))
                .andExpect(jsonPath(diaHoy + ".ejercicios[1].series[0].hecha").value(false));
    }

    @Test
    void enUnDiaPasadoUsaLaFechaDelDiaYRechazaEditarOBorrarDespuesDe7Dias() throws Exception {
        como(jugador, conCuerpo(post(ruta(pasadoCircuito)),
                "{\"vueltasCompletadas\": 4, \"duracionSegundos\": 800}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fecha").value(hoy.minusDays(7).toString()))
                .andExpect(jsonPath("$.tiemposVueltas").isEmpty());
        bajarALaBase();

        em.createNativeQuery("UPDATE resultado_circuito SET registrado_en = now() - interval '9 days' "
                + "WHERE ejercicio_dia_id = " + pasadoCircuito).executeUpdate();

        como(jugador, conCuerpo(put(ruta(pasadoCircuito)),
                "{\"vueltasCompletadas\": 3, \"duracionSegundos\": 600}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        como(jugador, delete(ruta(pasadoCircuito))).andExpect(status().isBadRequest());
        assertThat(desdeLaBase(pasadoCircuito).getVueltasCompletadas()).isEqualTo(4);
    }

    @Test
    void validacionesYNoCabezaDan400SinGuardar() throws Exception {
        como(jugador, conCuerpo(post(ruta(futuroCircuito)), "{\"vueltasCompletadas\": 3, \"duracionSegundos\": 500}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

        for (int noCabeza : List.of(hoySegundo, hoySuelto)) {
            como(jugador, conCuerpo(post(ruta(noCabeza)), "{\"vueltasCompletadas\": 3, \"duracionSegundos\": 500}"))
                    .andExpect(status().isBadRequest());
        }

        for (String invalido : List.of(
                "{\"vueltasCompletadas\": 0, \"duracionSegundos\": 500}",
                "{\"vueltasCompletadas\": 3, \"duracionSegundos\": -1}",
                "{\"duracionSegundos\": 500}",
                "{\"vueltasCompletadas\": 3}",
                "{\"vueltasCompletadas\": 2, \"duracionSegundos\": 400, \"tiemposVueltas\": [200]}",
                "{\"vueltasCompletadas\": 1, \"duracionSegundos\": 200, \"tiemposVueltas\": [-5]}")) {
            como(jugador, conCuerpo(post(ruta(hoyCircuito)), invalido)).andExpect(status().isBadRequest());
        }

        bajarALaBase();
        assertThat(resultados.findByEjercicioDiaId(hoyCircuito)).isEmpty();
        assertThat(resultados.findByEjercicioDiaId(futuroCircuito)).isEmpty();
    }

    @Test
    void dobleRegistroPlanInactivoYJugadorDesactivadoDan409() throws Exception {
        como(jugador, conCuerpo(post(ruta(pasadoCircuito)), "{\"vueltasCompletadas\": 4, \"duracionSegundos\": 800}"))
                .andExpect(status().isCreated());
        bajarALaBase();

        como(jugador, conCuerpo(post(ruta(pasadoCircuito)), "{\"vueltasCompletadas\": 4, \"duracionSegundos\": 850}"))
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

        // Jugador desactivado: lectura sigue, escritura da 409, al reactivar vuelve a escribir.
        como(entrenador, post("/api/jugadores/" + jugador.getId() + "/desactivar")).andExpect(status().isOk());
        como(jugador, conCuerpo(post(ruta(hoyCircuito)), "{\"vueltasCompletadas\": 5, \"duracionSegundos\": 900}"))
                .andExpect(status().isConflict());
        como(jugador, conCuerpo(put(ruta(pasadoCircuito)), "{\"vueltasCompletadas\": 4, \"duracionSegundos\": 820}"))
                .andExpect(status().isConflict());
        como(jugador, delete(ruta(pasadoCircuito))).andExpect(status().isConflict());
        leer(entrenador, "/plan").andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].resultadoCircuito.duracionSegundos").value(800));

        como(entrenador, post("/api/jugadores/" + jugador.getId() + "/reactivar")).andExpect(status().isOk());
        como(jugador, conCuerpo(post(ruta(hoyCircuito)), "{\"vueltasCompletadas\": 5, \"duracionSegundos\": 900}"))
                .andExpect(status().isCreated());

        // Plan inactivo: 409 en POST, PUT y DELETE.
        asignar(jugador);
        como(jugador, conCuerpo(post(ruta(hoyCircuito)), "{\"vueltasCompletadas\": 5, \"duracionSegundos\": 900}"))
                .andExpect(status().isConflict());
        como(jugador, conCuerpo(put(ruta(pasadoCircuito)), "{\"vueltasCompletadas\": 4, \"duracionSegundos\": 810}"))
                .andExpect(status().isConflict());
        como(jugador, delete(ruta(pasadoCircuito))).andExpect(status().isConflict());
    }

    @Test
    void permisos401_403Y404() throws Exception {
        como(jugador, conCuerpo(post(ruta(pasadoCircuito)), "{\"vueltasCompletadas\": 4, \"duracionSegundos\": 800}"))
                .andExpect(status().isCreated());

        String cuerpo = "{\"vueltasCompletadas\": 5, \"duracionSegundos\": 900}";
        mvc.perform(conCuerpo(post(ruta(hoyCircuito)), cuerpo)).andExpect(status().isUnauthorized());
        mvc.perform(conCuerpo(put(ruta(pasadoCircuito)), cuerpo)).andExpect(status().isUnauthorized());
        mvc.perform(delete(ruta(pasadoCircuito))).andExpect(status().isUnauthorized());

        for (Usuario usuario : List.of(entrenador, admin, otroJugador)) {
            como(usuario, conCuerpo(post(ruta(hoyCircuito)), cuerpo))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
            como(usuario, conCuerpo(put(ruta(pasadoCircuito)), cuerpo)).andExpect(status().isForbidden());
            como(usuario, delete(ruta(pasadoCircuito))).andExpect(status().isForbidden());
        }

        como(jugador, conCuerpo(put(ruta(hoyCircuito)), cuerpo)).andExpect(status().isNotFound());
        como(jugador, delete(ruta(hoyCircuito))).andExpect(status().isNotFound());

        int otroPlan = asignar(otroJugador);
        int ajenoCircuito = JsonPath.read(mvc.perform(get("/api/jugadores/" + otroJugador.getId() + "/planes/"
                        + otroPlan).with(conCredenciales(admin))).andReturn().getResponse().getContentAsString(),
                "$.semanas[1].dias[0].ejercicios[0].id");

        for (String inexistente : List.of(
                ruta(ajenoCircuito),
                ruta(999999),
                ruta(jugador.getId(), 999999, hoyCircuito),
                ruta(jugador.getId(), otroPlan, ajenoCircuito),
                ruta(999999, plan, hoyCircuito))) {
            como(jugador, conCuerpo(post(inexistente), cuerpo))
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        }
    }
}
