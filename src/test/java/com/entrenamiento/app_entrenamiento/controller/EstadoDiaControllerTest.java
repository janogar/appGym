package com.entrenamiento.app_entrenamiento.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
import com.entrenamiento.app_entrenamiento.model.EstadoDia;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.EstadoDiaRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManager;

// Estado previo por día del plan asignado ("cómo llega"; T86, decisión 128):
// lo escribe solo el propio jugador cuando tiene la función rpe activa, en un
// día de hoy o pasado, uno por día; lo edita y borra sin plazo. Lo leen con el
// plan el jugador, su entrenador y el ADMIN, conservando los datos previos si
// la función se apaga.
class EstadoDiaControllerTest extends ApiTest {

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    EstadoDiaRepository estados;

    @Autowired
    EntityManager em;

    @Autowired
    Clock clock;

    private Usuario entrenador;
    private Usuario jugador;
    private Usuario otroJugador;
    private Usuario admin;
    private Ejercicio sentadilla;

    private LocalDate hoy;
    private int plantilla;
    private int plan;
    private int diaPasado;
    private int diaDeHoy;
    private int diaFuturo;

    @BeforeEach
    void preparar() throws Exception {
        entrenador = datos.entrenador();
        jugador = datos.jugadorDe(entrenador);
        otroJugador = datos.jugadorDe(entrenador);
        admin = usuarios.save(new Usuario("Admin", "admin-estado@test", "x", Rol.ADMIN, true));
        sentadilla = datos.ejercicio("P");
        hoy = LocalDate.now(clock);

        como(entrenador, conCuerpo(patch("/api/jugadores/" + jugador.getId() + "/funciones"), "{\"rpe\": true}"))
                .andExpect(status().isOk());

        plantilla = JsonPath.read(crearPlantilla(), "$.id");
        plan = asignar(jugador);
        String json = leer(admin, "/planes/" + plan).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        diaPasado = JsonPath.read(json, "$.semanas[0].dias[0].id");
        diaDeHoy = JsonPath.read(json, "$.semanas[1].dias[0].id");
        diaFuturo = JsonPath.read(json, "$.semanas[2].dias[0].id");
    }

    private String crearPlantilla() throws Exception {
        String dia = "{\"dias\": [{\"numero\": 1, \"ejercicios\": [{\"ejercicioId\": " + sentadilla.getId()
                + ", \"series\": [{\"tipoCarga\": \"SIN_CARGA\", \"repeticiones\": 5}]}]}]}";
        String cuerpo = "{\"nombre\": \"Fuerza\", \"semanas\": [" + dia + ", " + dia + ", " + dia + "]}";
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

    private String ruta(int jugadorId, int planId, int diaId) {
        return "/api/jugadores/" + jugadorId + "/planes/" + planId + "/dias/" + diaId + "/estado";
    }

    private String ruta(int diaId) {
        return ruta(jugador.getId(), plan, diaId);
    }

    private static String cuerpo(int sueno, int fatiga, int dolor) {
        return "{\"sueno\": " + sueno + ", \"fatiga\": " + fatiga + ", \"dolor\": " + dolor + "}";
    }

    private static MockHttpServletRequestBuilder conCuerpo(MockHttpServletRequestBuilder pedido, String cuerpo) {
        return pedido.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
    }

    private ResultActions como(Usuario usuario, MockHttpServletRequestBuilder pedido) throws Exception {
        return mvc.perform(pedido.with(conCredenciales(usuario)));
    }

    private ResultActions cargar(int diaId, int sueno, int fatiga, int dolor) throws Exception {
        return como(jugador, conCuerpo(post(ruta(diaId)), cuerpo(sueno, fatiga, dolor)));
    }

    private void bajarALaBase() {
        em.flush();
        em.createNativeQuery("SET CONSTRAINTS ALL IMMEDIATE").executeUpdate();
        em.createNativeQuery("SET CONSTRAINTS ALL DEFERRED").executeUpdate();
        em.clear();
    }

    private EstadoDia desdeLaBase(int diaId) {
        bajarALaBase();
        return estados.findByDiaId(diaId).orElseThrow();
    }

    @Test
    void elJugadorCargaUnDiaDeHoyYLoLeenSuEntrenadorYElAdmin() throws Exception {
        cargar(diaDeHoy, 4, 2, 1)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.diaId").value(diaDeHoy))
                .andExpect(jsonPath("$.sueno").value(4))
                .andExpect(jsonPath("$.fatiga").value(2))
                .andExpect(jsonPath("$.dolor").value(1))
                .andExpect(jsonPath("$.creadoEn").isNotEmpty())
                .andExpect(jsonPath("$.editadoEn").value(nullValue()));

        EstadoDia guardado = desdeLaBase(diaDeHoy);
        assertThat(guardado.getSueno()).isEqualTo(4);
        assertThat(guardado.getFatiga()).isEqualTo(2);
        assertThat(guardado.getDolor()).isEqualTo(1);
        for (Usuario lector : List.of(jugador, entrenador, admin)) {
            leer(lector, "/plan")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.semanas[1].dias[0].estado.id").value(guardado.getId()))
                    .andExpect(jsonPath("$.semanas[1].dias[0].estado.sueno").value(4))
                    .andExpect(jsonPath("$.semanas[1].dias[0].estado.fatiga").value(2))
                    .andExpect(jsonPath("$.semanas[1].dias[0].estado.dolor").value(1))
                    .andExpect(jsonPath("$.semanas[1].dias[0].estado.editadoEn").value(nullValue()))
                    .andExpect(jsonPath("$.semanas[0].dias[0].estado").value(nullValue()));
        }
    }

    @Test
    void tambienUnDiaPasado() throws Exception {
        cargar(diaPasado, 3, 4, 2).andExpect(status().isCreated());

        assertThat(desdeLaBase(diaPasado).getFatiga()).isEqualTo(4);
    }

    @Test
    void unDiaFuturoODatosInvalidosDan400SinGuardar() throws Exception {
        cargar(diaFuturo, 4, 2, 1)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        for (String invalido : List.of(
                "{}",
                "{\"sueno\": 4, \"fatiga\": 2}",
                cuerpo(0, 2, 1),
                cuerpo(6, 2, 1),
                cuerpo(4, 0, 1),
                cuerpo(4, 6, 1),
                cuerpo(4, 2, 0),
                cuerpo(4, 2, 6))) {
            como(jugador, conCuerpo(post(ruta(diaDeHoy)), invalido)).andExpect(status().isBadRequest());
        }

        bajarALaBase();
        assertThat(estados.findByDiaId(diaFuturo)).isEmpty();
        assertThat(estados.findByDiaId(diaDeHoy)).isEmpty();
    }

    @Test
    void elMismoDiaDosVecesDa409() throws Exception {
        cargar(diaDeHoy, 4, 2, 1).andExpect(status().isCreated());
        bajarALaBase();

        cargar(diaDeHoy, 5, 1, 1)
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

        assertThat(desdeLaBase(diaDeHoy).getSueno()).isEqualTo(4);
        assertThat(estados.findAll()).hasSize(1);
    }

    @Test
    void elJugadorEditaQuedaLaFechaDeEdicionYLoBorra() throws Exception {
        cargar(diaPasado, 3, 3, 2).andExpect(status().isCreated());
        EstadoDia creado = desdeLaBase(diaPasado);

        como(jugador, conCuerpo(put(ruta(diaPasado)), cuerpo(5, 1, 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(creado.getId()))
                .andExpect(jsonPath("$.sueno").value(5))
                .andExpect(jsonPath("$.fatiga").value(1))
                .andExpect(jsonPath("$.dolor").value(1))
                .andExpect(jsonPath("$.editadoEn").isNotEmpty());
        EstadoDia editado = desdeLaBase(diaPasado);
        assertThat(editado.getSueno()).isEqualTo(5);
        assertThat(editado.getCreadoEn()).isEqualTo(creado.getCreadoEn());
        assertThat(editado.getEditadoEn()).isNotNull();

        como(jugador, delete(ruta(diaPasado))).andExpect(status().isNoContent());

        bajarALaBase();
        assertThat(estados.findByDiaId(diaPasado)).isEmpty();
        leer(jugador, "/plan").andExpect(jsonPath("$.semanas[0].dias[0].estado").value(nullValue()));
    }

    @Test
    void editarOBorrarUnDiaSinEstadoDa404() throws Exception {
        como(jugador, conCuerpo(put(ruta(diaDeHoy)), cuerpo(4, 2, 1))).andExpect(status().isNotFound());
        como(jugador, delete(ruta(diaDeHoy))).andExpect(status().isNotFound());
    }

    @Test
    void conFuncionApagadaDa409YConservaLoPrevioEnLectura() throws Exception {
        cargar(diaDeHoy, 4, 2, 1).andExpect(status().isCreated());
        bajarALaBase();

        como(entrenador, conCuerpo(patch("/api/jugadores/" + jugador.getId() + "/funciones"), "{\"rpe\": false}"))
                .andExpect(status().isOk());

        cargar(diaPasado, 3, 3, 3)
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        como(jugador, conCuerpo(put(ruta(diaDeHoy)), cuerpo(5, 1, 1))).andExpect(status().isConflict());
        como(jugador, delete(ruta(diaDeHoy))).andExpect(status().isConflict());

        for (Usuario lector : List.of(jugador, entrenador, admin)) {
            leer(lector, "/plan")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.semanas[1].dias[0].estado.sueno").value(4));
        }
        assertThat(desdeLaBase(diaDeHoy).getSueno()).isEqualTo(4);
    }

    @Test
    void elEntrenadorElAdminYOtroJugadorReciben403SinCambios() throws Exception {
        cargar(diaPasado, 4, 2, 1).andExpect(status().isCreated());
        bajarALaBase();

        for (Usuario usuario : List.of(entrenador, admin, otroJugador)) {
            como(usuario, conCuerpo(post(ruta(diaDeHoy)), cuerpo(4, 2, 1)))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
            como(usuario, conCuerpo(put(ruta(diaPasado)), cuerpo(5, 1, 1))).andExpect(status().isForbidden());
            como(usuario, delete(ruta(diaPasado))).andExpect(status().isForbidden());
        }

        bajarALaBase();
        assertThat(estados.findByDiaId(diaDeHoy)).isEmpty();
        assertThat(desdeLaBase(diaPasado).getSueno()).isEqualTo(4);
    }

    @Test
    void unPlanInactivoYUnJugadorDesactivadoDan409YSeLeen() throws Exception {
        cargar(diaPasado, 4, 2, 1).andExpect(status().isCreated());
        bajarALaBase();

        como(entrenador, post("/api/jugadores/" + jugador.getId() + "/desactivar")).andExpect(status().isOk());
        como(jugador, conCuerpo(post(ruta(diaDeHoy)), cuerpo(4, 2, 1))).andExpect(status().isConflict());
        como(jugador, conCuerpo(put(ruta(diaPasado)), cuerpo(5, 1, 1))).andExpect(status().isConflict());
        como(jugador, delete(ruta(diaPasado))).andExpect(status().isConflict());
        leer(entrenador, "/plan")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].estado.sueno").value(4));

        como(entrenador, post("/api/jugadores/" + jugador.getId() + "/reactivar")).andExpect(status().isOk());
        int planAnterior = plan;
        asignar(jugador);
        como(jugador, conCuerpo(post(ruta(jugador.getId(), planAnterior, diaDeHoy)), cuerpo(4, 2, 1)))
                .andExpect(status().isConflict());
        como(jugador, conCuerpo(put(ruta(jugador.getId(), planAnterior, diaPasado)), cuerpo(5, 1, 1)))
                .andExpect(status().isConflict());
        como(jugador, delete(ruta(jugador.getId(), planAnterior, diaPasado))).andExpect(status().isConflict());
        leer(jugador, "/planes/" + planAnterior)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].estado.sueno").value(4));
    }

    @Test
    void unDiaDeOtroPlanUnPlanAjenoOInexistenteDan404() throws Exception {
        int otroPlan = asignar(otroJugador);
        int diaAjeno = JsonPath.read(mvc.perform(get("/api/jugadores/" + otroJugador.getId() + "/planes/" + otroPlan)
                        .with(conCredenciales(admin)))
                .andReturn().getResponse().getContentAsString(), "$.semanas[1].dias[0].id");

        for (String ruta : List.of(
                ruta(diaAjeno),
                ruta(999999),
                ruta(jugador.getId(), 999999, diaDeHoy),
                ruta(jugador.getId(), otroPlan, diaAjeno),
                ruta(999999, plan, diaDeHoy))) {
            como(jugador, conCuerpo(post(ruta), cuerpo(4, 2, 1)))
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        }
        bajarALaBase();
        assertThat(estados.findByDiaId(diaAjeno)).isEmpty();
    }

    @Test
    void sinCredencialesDa401() throws Exception {
        mvc.perform(conCuerpo(post(ruta(diaDeHoy)), cuerpo(4, 2, 1))).andExpect(status().isUnauthorized());
        mvc.perform(conCuerpo(put(ruta(diaDeHoy)), cuerpo(4, 2, 1))).andExpect(status().isUnauthorized());
        mvc.perform(delete(ruta(diaDeHoy))).andExpect(status().isUnauthorized());
    }

    @Test
    void siElEntrenadorQuitaElDiaElEstadoSeBorra() throws Exception {
        cargar(diaDeHoy, 4, 2, 1).andExpect(status().isCreated());
        int id = desdeLaBase(diaDeHoy).getId();
        em.clear();

        como(entrenador, delete("/api/jugadores/" + jugador.getId() + "/planes/" + plan + "/dias/" + diaDeHoy))
                .andExpect(status().isOk());

        bajarALaBase();
        assertThat(estados.findById(id)).isEmpty();
    }
}
