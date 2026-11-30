package com.entrenamiento.app_entrenamiento.controller;

import static org.assertj.core.api.Assertions.assertThat;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.ComentarioDiaRepository;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSeriePlanRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManager;

// El ADMIN lee los datos de cualquier jugador sin verificar propiedad, pero no
// edita el plan asignado ni carga resultados o comentarios, ni carga, edita o
// borra RM (decisiones 13 y 79).
class AdminAccesoControllerTest extends ApiTest {

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    ResultadoSeriePlanRepository resultados;

    @Autowired
    ComentarioDiaRepository comentarios;

    @Autowired
    RegistroRMRepository registrosRM;

    @Autowired
    EntityManager em;

    @Autowired
    Clock clock;

    private Usuario admin;
    private Usuario entrenador;
    private Usuario jugador;
    private Ejercicio sentadilla;
    private LocalDate hoy;
    private int plan;
    private int dia;
    private int serie;

    // Un jugador con un plan de una semana que empieza hoy: un día con una
    // serie de sentadilla.
    @BeforeEach
    void preparar() throws Exception {
        admin = usuarios.save(new Usuario("Admin", "admin-acceso@test", "x", Rol.ADMIN, true));
        entrenador = datos.entrenador();
        jugador = datos.jugadorDe(entrenador);
        sentadilla = datos.ejercicio("P");
        hoy = LocalDate.now(clock);

        String plantilla = mvc.perform(post("/api/plantillas").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Fuerza\", \"semanas\": [{\"dias\": [{\"numero\": 1, "
                                + "\"ejercicios\": [{\"ejercicioId\": " + sentadilla.getId() + ", \"series\": "
                                + "[{\"tipoCarga\": \"KILOS_FIJOS\", \"kilos\": 100, \"repeticiones\": 5}]}]}]}]}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int plantillaId = JsonPath.read(plantilla, "$.id");
        String asignados = mvc.perform(post("/api/plantillas/" + plantillaId + "/asignaciones")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jugadorIds\": [" + jugador.getId() + "], \"fechaInicio\": \"" + hoy + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        bajarALaBase();
        plan = JsonPath.read(asignados, "$[0].id");

        String json = mvc.perform(get(base() + "/planes/" + plan).with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        dia = JsonPath.read(json, "$.semanas[0].dias[0].id");
        serie = JsonPath.read(json, "$.semanas[0].dias[0].ejercicios[0].series[0].id");
    }

    // Escribe en la base y comprueba los UNIQUE diferidos (el test nunca
    // confirma su transacción); lo que se lee después sale de la base.
    private void bajarALaBase() {
        em.flush();
        em.createNativeQuery("SET CONSTRAINTS ALL IMMEDIATE").executeUpdate();
        em.createNativeQuery("SET CONSTRAINTS ALL DEFERRED").executeUpdate();
        em.clear();
    }

    private String base() {
        return "/api/jugadores/" + jugador.getId();
    }

    private static MockHttpServletRequestBuilder conCuerpo(MockHttpServletRequestBuilder pedido, String cuerpo) {
        return pedido.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
    }

    @Test
    void elAdminLeeElPlanElRMYElProgresoDeCualquierJugador() throws Exception {
        List<String> rutas = List.of(
                base(),
                base() + "/rm",
                base() + "/peso-corporal",
                base() + "/plan",
                base() + "/planes",
                base() + "/planes/" + plan,
                base() + "/planes/" + plan + "/progreso",
                base() + "/progreso/ejercicios/" + sentadilla.getId());

        for (String ruta : rutas) {
            mvc.perform(get(ruta).with(conCredenciales(admin)))
                    .andExpect(status().isOk());
        }
        mvc.perform(get(base()).with(conCredenciales(admin)))
                .andExpect(jsonPath("$.id").value(jugador.getId()));
        mvc.perform(get(base() + "/plan").with(conCredenciales(admin)))
                .andExpect(jsonPath("$.id").value(plan));
    }

    @Test
    void elAdminRecibe404ConUnJugadorInexistente() throws Exception {
        mvc.perform(get("/api/jugadores/999999/plan").with(conCredenciales(admin)))
                .andExpect(status().isNotFound());
    }

    @Test
    void elAdminNoEditaElPlan() throws Exception {
        mvc.perform(conCuerpo(patch(base() + "/planes/" + plan + "/dias/" + dia), "{\"nombre\": \"Del admin\"}")
                        .with(conCredenciales(admin)))
                .andExpect(status().isForbidden());
        mvc.perform(conCuerpo(post(base() + "/planes/" + plan + "/dias/" + dia + "/mover"),
                        "{\"fecha\": \"" + hoy.plusDays(1) + "\"}")
                        .with(conCredenciales(admin)))
                .andExpect(status().isForbidden());

        mvc.perform(get(base() + "/planes/" + plan).with(conCredenciales(admin)))
                .andExpect(jsonPath("$.semanas[0].dias[0].fechaActual").value(hoy.toString()));
    }

    @Test
    void elAdminNoCargaResultados() throws Exception {
        long antes = resultados.count();

        mvc.perform(conCuerpo(post(base() + "/planes/" + plan + "/series/" + serie + "/resultado"),
                        "{\"peso\": 80, \"repeticiones\": 5}")
                        .with(conCredenciales(admin)))
                .andExpect(status().isForbidden());

        assertThat(resultados.count()).isEqualTo(antes);
    }

    @Test
    void elAdminNoComenta() throws Exception {
        long antes = comentarios.count();

        mvc.perform(conCuerpo(post(base() + "/planes/" + plan + "/dias/" + dia + "/comentario"),
                        "{\"texto\": \"Del admin\"}")
                        .with(conCredenciales(admin)))
                .andExpect(status().isForbidden());

        assertThat(comentarios.count()).isEqualTo(antes);
    }

    @Test
    void elAdminNoCargaRM() throws Exception {
        long antes = registrosRM.count();

        mvc.perform(conCuerpo(post(base() + "/rm"), "{\"ejercicioId\": " + sentadilla.getId() + ", \"peso\": 100}")
                        .with(conCredenciales(admin)))
                .andExpect(status().isForbidden());

        assertThat(registrosRM.count()).isEqualTo(antes);
    }

    @Test
    void elAdminNoEditaNiBorraRM() throws Exception {
        String json = mvc.perform(conCuerpo(post(base() + "/rm"),
                        "{\"ejercicioId\": " + sentadilla.getId() + ", \"peso\": 100, \"fecha\": \"" + hoy + "\"}")
                        .with(conCredenciales(jugador)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        bajarALaBase();
        int rm = JsonPath.read(json, "$.id");

        mvc.perform(conCuerpo(put(base() + "/rm/" + rm), "{\"peso\": 120, \"fecha\": \"" + hoy + "\"}")
                        .with(conCredenciales(admin)))
                .andExpect(status().isForbidden());
        mvc.perform(delete(base() + "/rm/" + rm).with(conCredenciales(admin)))
                .andExpect(status().isForbidden());

        bajarALaBase();
        assertThat(registrosRM.findById(rm)).hasValueSatisfying(r -> assertThat(r.getPeso()).isEqualTo(100));
    }

    @Test
    void elAdminNoCambiaFuncionesNiEscribePesoCorporal() throws Exception {
        mvc.perform(conCuerpo(patch(base() + "/funciones"), "{\"pesoCorporal\": true}")
                        .with(conCredenciales(admin)))
                .andExpect(status().isForbidden());
        mvc.perform(conCuerpo(post(base() + "/peso-corporal"), "{\"peso\": 80}")
                        .with(conCredenciales(admin)))
                .andExpect(status().isForbidden());
        mvc.perform(conCuerpo(put(base() + "/peso-corporal/1"), "{\"peso\": 80, \"fecha\": \"" + hoy + "\"}")
                        .with(conCredenciales(admin)))
                .andExpect(status().isForbidden());
        mvc.perform(delete(base() + "/peso-corporal/1").with(conCredenciales(admin)))
                .andExpect(status().isForbidden());
    }
}
