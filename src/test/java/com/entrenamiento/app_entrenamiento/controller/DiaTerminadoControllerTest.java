package com.entrenamiento.app_entrenamiento.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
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

// Botón "Día terminado" (T143, decisión 159): lo toca solo el propio jugador,
// en un día de hoy o pasado de su plan activo; deshacerlo no vuelve a avisar.
class DiaTerminadoControllerTest extends ApiTest {

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    JdbcTemplate jdbc;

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
        admin = usuarios.save(new Usuario("Admin", "admin-terminado@test", "x", Rol.ADMIN, true));
        sentadilla = datos.ejercicio("P");
        hoy = LocalDate.now(clock);

        String dia = "{\"dias\": [{\"numero\": 1, \"ejercicios\": [{\"ejercicioId\": " + sentadilla.getId()
                + ", \"series\": [{\"tipoCarga\": \"SIN_CARGA\", \"repeticiones\": 5}]}]}]}";
        String cuerpo = "{\"nombre\": \"Fuerza\", \"semanas\": [" + dia + ", " + dia + ", " + dia + "]}";
        plantilla = JsonPath.read(mvc.perform(post("/api/plantillas").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");
        plan = asignar();
        String json = mvc.perform(get("/api/jugadores/" + jugador.getId() + "/planes/" + plan)
                        .with(conCredenciales(admin)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        diaPasado = JsonPath.read(json, "$.semanas[0].dias[0].id");
        diaDeHoy = JsonPath.read(json, "$.semanas[1].dias[0].id");
        diaFuturo = JsonPath.read(json, "$.semanas[2].dias[0].id");
    }

    // Tres semanas desde hace 7 días: el día 1 de cada una es pasado, hoy y futuro.
    private int asignar() throws Exception {
        String respuesta = mvc.perform(post("/api/plantillas/" + plantilla + "/asignaciones")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jugadorIds\": [" + jugador.getId() + "], \"fechaInicio\": \""
                                + hoy.minusDays(7) + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        bajarALaBase();
        return JsonPath.read(respuesta, "$[0].id");
    }

    private String ruta(int planId, int diaId) {
        return "/api/jugadores/" + jugador.getId() + "/planes/" + planId + "/dias/" + diaId + "/terminado";
    }

    private ResultActions marcar(Usuario usuario, int diaId) throws Exception {
        return mvc.perform(post(ruta(plan, diaId)).with(conCredenciales(usuario)));
    }

    private ResultActions quitar(Usuario usuario, int diaId) throws Exception {
        return mvc.perform(delete(ruta(plan, diaId)).with(conCredenciales(usuario)));
    }

    // Escribe en la base y descarta lo que hay en memoria: lo que se lee después sale de la base.
    private void bajarALaBase() {
        em.flush();
        em.createNativeQuery("SET CONSTRAINTS ALL IMMEDIATE").executeUpdate();
        em.createNativeQuery("SET CONSTRAINTS ALL DEFERRED").executeUpdate();
        em.clear();
    }

    private Timestamp terminadoEn(int diaId) {
        bajarALaBase();
        return jdbc.queryForObject("SELECT terminado_en FROM plan_asignado_dia WHERE id = ?", Timestamp.class, diaId);
    }

    private int avisosTerminado() {
        bajarALaBase();
        return jdbc.queryForObject("SELECT count(*) FROM aviso WHERE tipo = 'DIA_TERMINADO' AND jugador_id = ?",
                Integer.class, jugador.getId());
    }

    @Test
    void elJugadorMarcaUnDiaDeHoyYUnoPasado() throws Exception {
        for (int dia : List.of(diaDeHoy, diaPasado)) {
            marcar(jugador, dia)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.diaId").value(dia))
                    .andExpect(jsonPath("$.terminadoEn").isNotEmpty());
            assertThat(terminadoEn(dia)).isNotNull();
        }
        assertThat(terminadoEn(diaFuturo)).isNull();
    }

    @Test
    void marcarDosVecesConservaElPrimerInstanteYAvisaUnaVez() throws Exception {
        marcar(jugador, diaDeHoy).andExpect(status().isOk());
        Timestamp primero = terminadoEn(diaDeHoy);
        marcar(jugador, diaDeHoy).andExpect(status().isOk());

        assertThat(terminadoEn(diaDeHoy)).isEqualTo(primero);
        assertThat(avisosTerminado()).isEqualTo(1);
    }

    @Test
    void unDiaFuturoDa400EnMarcarYEnQuitar() throws Exception {
        marcar(jugador, diaFuturo)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        quitar(jugador, diaFuturo).andExpect(status().isBadRequest());

        assertThat(terminadoEn(diaFuturo)).isNull();
        assertThat(avisosTerminado()).isZero();
    }

    @Test
    void elEntrenadorElAdminYOtroJugadorReciben403() throws Exception {
        for (Usuario sinPermiso : List.of(entrenador, admin, otroJugador)) {
            marcar(sinPermiso, diaDeHoy).andExpect(status().isForbidden());
            quitar(sinPermiso, diaDeHoy).andExpect(status().isForbidden());
        }
        assertThat(terminadoEn(diaDeHoy)).isNull();
    }

    @Test
    void sinCredencialesDa401() throws Exception {
        mvc.perform(post(ruta(plan, diaDeHoy))).andExpect(status().isUnauthorized());
        mvc.perform(delete(ruta(plan, diaDeHoy))).andExpect(status().isUnauthorized());
    }

    @Test
    void unPlanInactivoDa409() throws Exception {
        asignar();

        marcar(jugador, diaDeHoy).andExpect(status().isConflict());
        quitar(jugador, diaDeHoy).andExpect(status().isConflict());
        assertThat(terminadoEn(diaDeHoy)).isNull();
    }

    @Test
    void unDiaOUnPlanInexistentesDan404() throws Exception {
        marcar(jugador, 999999).andExpect(status().isNotFound());
        mvc.perform(post(ruta(999999, diaDeHoy)).with(conCredenciales(jugador))).andExpect(status().isNotFound());
        mvc.perform(delete(ruta(999999, diaDeHoy)).with(conCredenciales(jugador))).andExpect(status().isNotFound());
    }

    @Test
    void quitarLaMarcaEsIdempotenteYMarcarDeNuevoNoVuelveAAvisar() throws Exception {
        marcar(jugador, diaDeHoy).andExpect(status().isOk());
        assertThat(avisosTerminado()).isEqualTo(1);

        quitar(jugador, diaDeHoy).andExpect(status().isNoContent());
        assertThat(terminadoEn(diaDeHoy)).isNull();
        quitar(jugador, diaDeHoy).andExpect(status().isNoContent());
        assertThat(avisosTerminado()).isEqualTo(1);

        marcar(jugador, diaDeHoy).andExpect(status().isOk());
        assertThat(terminadoEn(diaDeHoy)).isNotNull();
        assertThat(avisosTerminado()).isEqualTo(1);
    }
}
