package com.entrenamiento.app_entrenamiento.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import com.entrenamiento.app_entrenamiento.support.ApiTest;

// La documentación OpenAPI es pública y declara el esquema de seguridad basic.
class OpenApiTest extends ApiTest {

    @Test
    void apiDocsRespondeSinCredencialesYDeclaraEsquemaBasic() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.basic.type").value("http"))
                .andExpect(jsonPath("$.components.securitySchemes.basic.scheme").value("basic"));
    }
}
