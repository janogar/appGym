package com.entrenamiento.app_entrenamiento.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.jayway.jsonpath.JsonPath;

// La documentación OpenAPI es pública y declara el esquema de seguridad bearer (JWT).
class OpenApiTest extends ApiTest {

    @Test
    void apiDocsRespondeSinCredencialesYDeclaraEsquemaBearer() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearer.type").value("http"))
                .andExpect(jsonPath("$.components.securitySchemes.bearer.scheme").value("bearer"))
                .andExpect(jsonPath("$.components.securitySchemes.bearer.bearerFormat").value("JWT"))
                .andExpect(jsonPath("$.components.securitySchemes.basic").doesNotExist());
    }

    // La app se llama Erreme (decisión 102).
    @Test
    void elTituloEsErreme() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.info.title").value("Erreme"));
    }

    // Los records anidados de los DTO llevan el nombre de su clase de afuera
    // (decisión 95): los tres Dia son schemas distintos y el del plan asignado
    // trae fechaActual y movidoPorEntrenador (T47).
    @Test
    void losRecordsAnidadosTienenSchemasPropios() throws Exception {
        String dia = "$.components.schemas.PlanAsignadoResponseDia.properties";
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath(dia + ".fechaActual").exists())
                .andExpect(jsonPath(dia + ".movidoPorEntrenador.type").value("boolean"))
                .andExpect(jsonPath("$.components.schemas.PlanAsignadoResponseSemana.properties.dias.items['$ref']")
                        .value("#/components/schemas/PlanAsignadoResponseDia"))
                .andExpect(jsonPath("$.components.schemas.PlantillaResponseDia").exists())
                .andExpect(jsonPath("$.components.schemas.CrearPlantillaRequestDia").exists())
                .andExpect(jsonPath("$.components.schemas.Dia").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.PlanAsignadoResponse").exists());
    }

    // El 403 por debeCambiarPassword=true rige para toda la API (decisión 15).
    @Test
    void laDescripcionDocumentaEl403PorDebeCambiarPassword() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.info.description").value(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("debeCambiarPassword"),
                        org.hamcrest.Matchers.containsString("403"),
                        org.hamcrest.Matchers.containsString("POST /api/yo/password"))));
    }

    // Cada operación de /api/** tiene resumen, un código de éxito y sus errores
    // como ProblemDetail; 401 en todas salvo el registro y el logout. Login,
    // refresh y logout son públicos (sin requisito de seguridad).
    @Test
    void cadaEndpointDeLaApiTieneResumenYSusCodigos() throws Exception {
        String json = mvc.perform(get("/v3/api-docs"))
                .andReturn().getResponse().getContentAsString();
        Map<String, Map<String, Map<String, Object>>> rutas = JsonPath.read(json, "$.paths");

        int operaciones = 0;
        for (var ruta : rutas.entrySet()) {
            if (!ruta.getKey().startsWith("/api/")) {
                continue;
            }
            for (var operacion : ruta.getValue().entrySet()) {
                String nombre = operacion.getKey().toUpperCase() + " " + ruta.getKey();
                @SuppressWarnings("unchecked")
                Map<String, Map<String, Object>> respuestas =
                        (Map<String, Map<String, Object>>) operacion.getValue().get("responses");

                assertThat((String) operacion.getValue().get("summary")).as(nombre).isNotBlank();
                assertThat(respuestas.keySet()).as(nombre).anyMatch(codigo -> codigo.startsWith("2"));
                respuestas.forEach((codigo, respuesta) -> {
                    assertThat((String) respuesta.get("description")).as(nombre + " " + codigo).isNotBlank();
                    if (codigo.startsWith("4")) {
                        assertThat(respuesta).as(nombre + " " + codigo).extractingByKey("content")
                                .asString().contains("application/problem+json", "ProblemDetail");
                    }
                });
                if (ruta.getKey().equals("/api/registro") || ruta.getKey().equals("/api/auth/logout")
                        || ruta.getKey().equals("/api/clips/{clipId}/{tipo}")) {
                    assertThat(respuestas).as(nombre).doesNotContainKey("401");
                } else {
                    assertThat(respuestas).as(nombre).containsKey("401");
                }
                if (ruta.getKey().startsWith("/api/auth/")) {
                    assertThat(operacion.getValue().get("security")).as(nombre).asList().isEmpty();
                }
                // GET /api/usuarios da 400 con un rol inexistente (decisión 109).
                if (operacion.getKey().equals("get")) {
                    assertThat(respuestas).as(nombre).doesNotContainKey("409");
                    if (!ruta.getKey().equals("/api/usuarios")) {
                        assertThat(respuestas).as(nombre).doesNotContainKey("400");
                    }
                }
                operaciones++;
            }
        }

        assertThat(operaciones).isEqualTo(152);
    }

    // Endpoints y schemas del panel del entrenador (T83, decisión 125).
    @Test
    void elPanelDelEntrenadorYElLeidoEstanEnElEsquema() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/entrenador/panel'].get").exists())
                .andExpect(jsonPath("$.paths['/api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/comentario/leido'].post")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.PanelEntrenadorResponse").exists())
                .andExpect(jsonPath("$.components.schemas.PanelEntrenadorResponseJugador").exists())
                .andExpect(jsonPath("$.components.schemas.PanelEntrenadorResponseRmNuevo").exists())
                .andExpect(jsonPath("$.components.schemas.PanelEntrenadorResponseComentarioSinLeer").exists())
                .andExpect(jsonPath("$.components.schemas.ComentarioDiaResponse.properties.leidoEn").exists());
    }

    // Endpoints y schemas de funciones por jugador y peso corporal (T85, decisión 127).
    @Test
    void funcionesYPesoCorporalEstanEnElEsquema() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/jugadores/{id}/funciones'].patch").exists())
                .andExpect(jsonPath("$.paths['/api/jugadores/{jugadorId}/peso-corporal'].get").exists())
                .andExpect(jsonPath("$.paths['/api/jugadores/{jugadorId}/peso-corporal'].post").exists())
                .andExpect(jsonPath("$.paths['/api/jugadores/{jugadorId}/peso-corporal/{pesoId}'].put").exists())
                .andExpect(jsonPath("$.paths['/api/jugadores/{jugadorId}/peso-corporal/{pesoId}'].delete").exists())
                .andExpect(jsonPath("$.components.schemas.UsuarioResponseFunciones").exists())
                .andExpect(jsonPath("$.components.schemas.FuncionesJugadorRequest").exists())
                .andExpect(jsonPath("$.components.schemas.RegistroPesoCorporalResponse").exists());
    }

    // Endpoints y schemas de RPE opcional y estado previo del día (T86, decisión 128).
    @Test
    void rpeYEstadoDiaEstanEnElEsquema() throws Exception {
        String rutaEstado = "/api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/estado";
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['" + rutaEstado + "'].post").exists())
                .andExpect(jsonPath("$.paths['" + rutaEstado + "'].put").exists())
                .andExpect(jsonPath("$.paths['" + rutaEstado + "'].delete").exists())
                .andExpect(jsonPath("$.components.schemas.EstadoDiaRequest").exists())
                .andExpect(jsonPath("$.components.schemas.EstadoDiaResponse").exists())
                .andExpect(jsonPath("$.components.schemas.PlanAsignadoResponseEstadoDia").exists())
                .andExpect(jsonPath("$.components.schemas.PlanAsignadoResponseDia.properties.estado").exists())
                .andExpect(jsonPath("$.components.schemas.ResultadoPlanRequest.properties.rpe").exists())
                .andExpect(jsonPath("$.components.schemas.ResultadoPlanResponse.properties.rpe").exists())
                .andExpect(jsonPath("$.components.schemas.PlanAsignadoResponseResultado.properties.rpe").exists());
    }

    // Endpoints y schemas de la sensación al terminar el día (T149, decisión 160).
    @Test
    void sensacionDiaEstaEnElEsquema() throws Exception {
        String rutaSensacion = "/api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/sensacion";
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['" + rutaSensacion + "'].post").exists())
                .andExpect(jsonPath("$.paths['" + rutaSensacion + "'].put").exists())
                .andExpect(jsonPath("$.paths['" + rutaSensacion + "'].delete").exists())
                .andExpect(jsonPath("$.components.schemas.SensacionDiaRequest").exists())
                .andExpect(jsonPath("$.components.schemas.SensacionDiaResponse").exists())
                .andExpect(jsonPath("$.components.schemas.PlanAsignadoResponseSensacionDia").exists())
                .andExpect(jsonPath("$.components.schemas.PlanAsignadoResponseDia.properties.sensacion").exists());
    }

    // Videos del catálogo en YouTube (T87, decisión 129).
    @Test
    void videoDeEjerciciosEstaEnElEsquema() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.components.schemas.CrearEjercicioRequest.properties.video").exists())
                .andExpect(jsonPath("$.components.schemas.EjercicioResponse.properties.video").exists())
                .andExpect(jsonPath("$.components.schemas.PlantillaResponseEjercicio.properties.ejercicioVideo").exists())
                .andExpect(jsonPath("$.components.schemas.PlanAsignadoResponseEjercicio.properties.ejercicioVideo")
                        .exists());
    }

    // Vocabulario aprendido por entrenador (T99, decisión 140).
    @Test
    void vocabularioDelEntrenadorEstaEnElEsquema() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/entrenador/vocabulario'].get").exists())
                .andExpect(jsonPath("$.paths['/api/entrenador/vocabulario/{id}'].delete").exists())
                .andExpect(jsonPath("$.components.schemas.VocabularioEntrenadorResponse").exists())
                .andExpect(jsonPath("$.components.schemas.CrearPlantillaRequestEjercicio.properties.textoConfirmado")
                        .exists());
    }

    // Circuitos en plantillas y planes asignados (T128, decisión 153).
    @Test
    void circuitosEstanEnElEsquema() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/plantillas/{id}/ejercicios/{ejercicioId}/circuito/vueltas'].patch")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/plantillas/{id}/ejercicios/{ejercicioId}/circuito/deshacer'].post")
                        .exists())
                .andExpect(jsonPath(
                        "$.paths['/api/jugadores/{jugadorId}/planes/{planId}/ejercicios/{ejercicioId}/circuito/vueltas'].patch")
                        .exists())
                .andExpect(jsonPath(
                        "$.paths['/api/jugadores/{jugadorId}/planes/{planId}/ejercicios/{ejercicioId}/circuito/deshacer'].post")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.CircuitoVueltasRequest.properties.vueltas").exists())
                .andExpect(jsonPath("$.components.schemas.CrearPlantillaRequestEjercicio.properties.circuito")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.CrearPlantillaRequestEjercicio.properties.vueltas")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.PlantillaResponseEjercicio.properties.circuito").exists())
                .andExpect(jsonPath("$.components.schemas.PlantillaResponseEjercicio.properties.vueltas").exists())
                .andExpect(jsonPath("$.components.schemas.PlanAsignadoResponseEjercicio.properties.circuito").exists())
                .andExpect(jsonPath("$.components.schemas.PlanAsignadoResponseEjercicio.properties.vueltas").exists());
    }

    // Resultado del circuito (T129, decisión 154).
    @Test
    void resultadoDelCircuitoEstaEnElEsquema() throws Exception {
        String ruta = "/api/jugadores/{jugadorId}/planes/{planId}/ejercicios/{ejercicioId}/circuito";
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['" + ruta + "'].post").exists())
                .andExpect(jsonPath("$.paths['" + ruta + "'].put").exists())
                .andExpect(jsonPath("$.paths['" + ruta + "'].delete").exists())
                .andExpect(jsonPath("$.components.schemas.ResultadoCircuitoRequest.properties.vueltasCompletadas")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.ResultadoCircuitoRequest.properties.duracionSegundos")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.ResultadoCircuitoRequest.properties.tiemposVueltas")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.ResultadoCircuitoResponse").exists())
                .andExpect(jsonPath("$.components.schemas.PlanAsignadoResponseResultadoCircuito").exists())
                .andExpect(jsonPath("$.components.schemas.PlanAsignadoResponseEjercicio.properties.resultadoCircuito")
                        .exists());
    }

    // Avisos y botón "Día terminado" (T143, decisión 159).
    @Test
    void avisosYDiaTerminadoEstanEnElEsquema() throws Exception {
        String terminado = "/api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/terminado";
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['" + terminado + "'].post").exists())
                .andExpect(jsonPath("$.paths['" + terminado + "'].delete").exists())
                .andExpect(jsonPath("$.paths['/api/yo/avisos'].get").exists())
                .andExpect(jsonPath("$.paths['/api/yo/avisos/{id}/leido'].post").exists())
                .andExpect(jsonPath("$.components.schemas.AvisoResponse.properties.tipo").exists())
                .andExpect(jsonPath("$.components.schemas.AvisoResponse.properties.jugadorNombre").exists())
                .andExpect(jsonPath("$.components.schemas.AvisoResponse.properties.leidoEn").exists())
                .andExpect(jsonPath("$.components.schemas.DiaTerminadoResponse.properties.diaId").exists())
                .andExpect(jsonPath("$.components.schemas.DiaTerminadoResponse.properties.terminadoEn").exists());
    }

    // Endpoints y schemas de los avisos push (T144, decisión 159).
    @Test
    void losAvisosPushEstanEnElEsquema() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/push/clave-publica'].get").exists())
                .andExpect(jsonPath("$.paths['/api/yo/suscripciones-push'].post").exists())
                .andExpect(jsonPath("$.paths['/api/yo/suscripciones-push'].delete").exists())
                .andExpect(jsonPath("$.paths['/api/yo/suscripciones-push/prueba'].post").exists())
                .andExpect(jsonPath("$.paths['/api/yo/preferencias-avisos'].get").exists())
                .andExpect(jsonPath("$.paths['/api/yo/preferencias-avisos'].put").exists())
                .andExpect(jsonPath("$.paths['/api/auth/logout'].post.requestBody").exists())
                .andExpect(jsonPath("$.paths['/api/auth/logout'].post.requestBody.required").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.SuscripcionPushRequest.properties.endpoint").exists())
                .andExpect(jsonPath("$.components.schemas.SuscripcionPushRequest.properties.p256dh").exists())
                .andExpect(jsonPath("$.components.schemas.SuscripcionPushResponse.properties.creadoEn").exists())
                .andExpect(jsonPath("$.components.schemas.PreferenciasAvisosResponse.properties.tipos").exists())
                .andExpect(jsonPath("$.components.schemas.PreferenciasAvisosRequest.properties.apagados").exists())
                .andExpect(jsonPath("$.components.schemas.ClavePublicaPushResponse.properties.clavePublica")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.LogoutRequest.properties.endpointPush").exists());
    }
}
