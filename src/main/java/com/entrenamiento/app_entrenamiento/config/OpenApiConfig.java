package com.entrenamiento.app_entrenamiento.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

// Documentación OpenAPI. Durante el paso 3 la API usa HTTP Basic (decisión 38).
@Configuration
public class OpenApiConfig {

    public static final String ESQUEMA_BASIC = "basic";

    @Bean
    public OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("App de entrenamiento")
                        .description("API REST de la app de entrenamiento")
                        .version("0.0.1"))
                .components(new Components()
                        .addSecuritySchemes(ESQUEMA_BASIC, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("basic")))
                .addSecurityItem(new SecurityRequirement().addList(ESQUEMA_BASIC));
    }
}
