package com.entrenamiento.app_entrenamiento.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.jayway.jsonpath.JsonPath;

// Vocabulario aprendido por entrenador (T99, decisión 140).
class VocabularioEntrenadorControllerTest extends ApiTest {

    @Autowired UsuarioRepository usuarios;
    @Autowired EjercicioRepository ejercicios;
    @Autowired JdbcTemplate jdbc;

    private Usuario entrenador;
    private Usuario otroEntrenador;
    private Usuario admin;
    private Usuario jugador;
    private Ejercicio sentadilla;
    private Ejercicio arranque;
    private int plantillaId;
    private int diaId;
    private int planId;
    private int planDiaId;

    @BeforeEach
    void preparar() throws Exception {
        entrenador = datos.entrenador();
        otroEntrenador = datos.entrenador();
        admin = usuarios.save(new Usuario("Admin", "admin-vocab@test", "x", Rol.ADMIN, true));
        jugador = datos.jugadorDe(entrenador);
        sentadilla = ejercicios.save(new Ejercicio("Sentadilla", "P", entrenador));
        arranque = ejercicios.save(new Ejercicio("Arranque", "P", entrenador));

        String plantilla = mvc.perform(post("/api/plantillas").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Fuerza\",\"semanas\":[{\"dias\":[{\"numero\":1,\"ejercicios\":[]}]}]}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        plantillaId = JsonPath.read(plantilla, "$.id");
        diaId = JsonPath.read(plantilla, "$.semanas[0].dias[0].id");

        String asignados = mvc.perform(post("/api/plantillas/" + plantillaId + "/asignaciones")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jugadorIds\":[" + jugador.getId() + "],\"fechaInicio\":\"" + LocalDate.now() + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        planId = JsonPath.read(asignados, "$[0].id");
        String plan = mvc.perform(get("/api/jugadores/" + jugador.getId() + "/planes/" + planId)
                        .with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        planDiaId = JsonPath.read(plan, "$.semanas[0].dias[0].id");
    }

    @Test
    void guardaConfirmacionesEnPlantillaYPlanAsignadoYListaPorEntrenador() throws Exception {
        String cuerpoDia = """
                {
                  "ejercicios": [
                    {
                      "ejercicioId": %d,
                      "textoConfirmado": " Sentadíla ",
                      "series": [{"tipoCarga": "SIN_CARGA", "repeticiones": 5}]
                    },
                    {
                      "ejercicioId": %d,
                      "textoConfirmado": "Sentadilla",
                      "series": [{"tipoCarga": "SIN_CARGA", "repeticiones": 3}]
                    }
                  ]
                }
                """.formatted(sentadilla.getId(), sentadilla.getId());

        mvc.perform(put("/api/plantillas/" + plantillaId + "/dias/" + diaId + "/ejercicios")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoDia))
                .andExpect(status().isOk());

        // Segunda confirmación en el plan asignado.
        mvc.perform(put("/api/jugadores/" + jugador.getId() + "/planes/" + planId + "/dias/" + planDiaId + "/ejercicios")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoDia))
                .andExpect(status().isOk());

        // También desde "+ Ejercicio" y "+ Ejercicio al bloque".
        String unEjercicio = """
                {
                  "ejercicioId": %d,
                  "textoConfirmado": "arr",
                  "series": [{"tipoCarga": "SIN_CARGA", "repeticiones": 3}]
                }
                """.formatted(arranque.getId());
        String conEjercicio = mvc.perform(post("/api/plantillas/" + plantillaId + "/dias/" + diaId + "/ejercicios")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unEjercicio))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int ejercicioDiaId = JsonPath.read(conEjercicio, "$.semanas[0].dias[0].ejercicios[0].id");

        mvc.perform(post("/api/plantillas/" + plantillaId + "/ejercicios/" + ejercicioDiaId + "/bloque")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unEjercicio))
                .andExpect(status().isCreated());

        // Solo el propio entrenador lo ve; exacto ("Sentadilla") no se guardó.
        mvc.perform(get("/api/entrenador/vocabulario").with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].texto").value("arr"))
                .andExpect(jsonPath("$[0].ejercicioId").value(arranque.getId()))
                .andExpect(jsonPath("$[0].confirmaciones").value(2))
                .andExpect(jsonPath("$[1].texto").value("sentadila"))
                .andExpect(jsonPath("$[1].ejercicioId").value(sentadilla.getId()))
                .andExpect(jsonPath("$[1].confirmaciones").value(2));

        mvc.perform(get("/api/entrenador/vocabulario").with(conCredenciales(otroEntrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void unGuardadoFallidoNoGuardaVocabulario() throws Exception {
        String invalido = """
                {
                  "ejercicios": [
                    {
                      "ejercicioId": %d,
                      "textoConfirmado": "sentadila",
                      "series": [{"tipoCarga": "PORCENTAJE_RM", "repeticiones": 5}]
                    }
                  ]
                }
                """.formatted(sentadilla.getId());

        mvc.perform(put("/api/plantillas/" + plantillaId + "/dias/" + diaId + "/ejercicios")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalido))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/api/entrenador/vocabulario").with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void permisosYBorradoDeVocabulario() throws Exception {
        mvc.perform(get("/api/entrenador/vocabulario")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/entrenador/vocabulario/1")).andExpect(status().isUnauthorized());
        for (Usuario sinPermiso : List.of(admin, jugador)) {
            mvc.perform(get("/api/entrenador/vocabulario").with(conCredenciales(sinPermiso)))
                    .andExpect(status().isForbidden());
            mvc.perform(delete("/api/entrenador/vocabulario/1").with(conCredenciales(sinPermiso)))
                    .andExpect(status().isForbidden());
        }

        mvc.perform(post("/api/plantillas/" + plantillaId + "/dias/" + diaId + "/ejercicios")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ejercicioId\":" + sentadilla.getId()
                                + ",\"textoConfirmado\":\"sentadila\",\"series\":[{\"tipoCarga\":\"SIN_CARGA\",\"repeticiones\":5}]}"))
                .andExpect(status().isCreated());
        String lista = mvc.perform(get("/api/entrenador/vocabulario").with(conCredenciales(entrenador)))
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(lista, "$[0].id");

        // Otro entrenador recibe 404.
        mvc.perform(delete("/api/entrenador/vocabulario/" + id).with(conCredenciales(otroEntrenador)))
                .andExpect(status().isNotFound());

        mvc.perform(delete("/api/entrenador/vocabulario/" + id).with(conCredenciales(entrenador)))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/entrenador/vocabulario").with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void borrarEjercicioSinUsoBorraSuVocabularioYDesactivarLoConservaConEstado() throws Exception {
        Ejercicio sinUso = ejercicios.save(new Ejercicio("Prensa inclinada", "P", entrenador));
        jdbc.update("INSERT INTO vocabulario_entrenador (entrenador_id, texto, ejercicio_id, confirmaciones, actualizado_en) "
                + "VALUES (?, 'prensa inc', ?, 2, now()), (?, 'arr', ?, 1, now())",
                entrenador.getId(), sinUso.getId(), entrenador.getId(), arranque.getId());

        mvc.perform(delete("/api/ejercicios/" + sinUso.getId()).with(conCredenciales(entrenador)))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/ejercicios/" + arranque.getId() + "/desactivar").with(conCredenciales(admin)))
                .andExpect(status().isOk());

        mvc.perform(get("/api/entrenador/vocabulario").with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].texto").value("arr"))
                .andExpect(jsonPath("$[0].ejercicioActivo").value(false));
    }

    @Test
    void unificarEjerciciosSumaColisionesPasaEntradasYBorraExactosDelQueQueda() throws Exception {
        Ejercicio duplicado = ejercicios.save(new Ejercicio("Sentadilla trasera", "P", entrenador));
        jdbc.update("INSERT INTO vocabulario_entrenador (entrenador_id, texto, ejercicio_id, confirmaciones, actualizado_en) "
                + "VALUES (?, 'sentadila', ?, 2, '2026-12-01T10:00:00Z'), "
                + "(?, 'sentadila', ?, 3, '2026-12-01T12:00:00Z'), "
                + "(?, 'sentadilla', ?, 4, '2026-12-01T11:00:00Z'), "
                + "(?, 'sq', ?, 1, '2026-12-01T09:00:00Z')",
                entrenador.getId(), sentadilla.getId(),
                entrenador.getId(), duplicado.getId(),
                entrenador.getId(), duplicado.getId(),
                entrenador.getId(), duplicado.getId());

        mvc.perform(post("/api/ejercicios/" + duplicado.getId() + "/unificar")
                        .with(conCredenciales(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ejercicioId\":" + sentadilla.getId() + "}"))
                .andExpect(status().isOk());

        String respuesta = mvc.perform(get("/api/entrenador/vocabulario").with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Map<String, Object>> entradas = JsonPath.read(respuesta, "$");
        assertThat(entradas).hasSize(2);
        assertThat(entradas.get(0)).containsEntry("texto", "sentadila").containsEntry("confirmaciones", 5);
        assertThat(entradas.get(0).get("actualizadoEn").toString()).startsWith("2026-12-01T12:00:00");
        assertThat(entradas.get(1)).containsEntry("texto", "sq").containsEntry("confirmaciones", 1)
                .containsEntry("ejercicioId", sentadilla.getId());
    }
}
