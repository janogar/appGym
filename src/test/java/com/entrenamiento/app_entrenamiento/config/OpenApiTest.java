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
                if (ruta.getKey().equals("/api/registro") || ruta.getKey().equals("/api/auth/logout")) {
                    assertThat(respuestas).as(nombre).doesNotContainKey("401");
                } else {
                    assertThat(respuestas).as(nombre).containsKey("401");
                }
                if (ruta.getKey().startsWith("/api/auth/")) {
                    assertThat(operacion.getValue().get("security")).as(nombre).asList().isEmpty();
                }
                if (operacion.getKey().equals("get")) {
                    assertThat(respuestas).as(nombre).doesNotContainKeys("400", "409");
                }
                operaciones++;
            }
        }

        assertThat(operaciones).isEqualTo(83);
    }

    @Test
    void quitarUnEjercicioDelDiaDocumenta204() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/jugadores/{jugadorId}/dias/{dia}/ejercicios/{ejercicioDelDiaId}']"
                        + ".delete.responses['204']").exists());
    }
}
