package com.entrenamiento.app_entrenamiento.config;

import java.util.Iterator;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.ProblemDetail;

import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverter;
import io.swagger.v3.core.converter.ModelConverterContext;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

// Documentación OpenAPI. La API usa un access token JWT (Bearer); en Swagger UI
// se pega en "Authorize" el accessToken de POST /api/auth/login.
@Configuration
public class OpenApiConfig {

    public static final String ESQUEMA_BEARER = "bearer";

    private static final String PROBLEM_JSON = "application/problem+json";

    private static final String PAQUETE_DTO = "com.entrenamiento.app_entrenamiento.dto";

    @Bean
    public OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("App de entrenamiento")
                        .description("API REST de la app de entrenamiento. Un usuario con debeCambiarPassword=true "
                                + "(primer ADMIN, entrenador nuevo o contraseña reseteada) recibe 403 en todo "
                                + "/api/** salvo POST /api/yo/password y POST /api/auth/logout, hasta cambiar "
                                + "la contraseña.")
                        .version("0.0.1"))
                .components(new Components()
                        .addSecuritySchemes(ESQUEMA_BEARER, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(ESQUEMA_BEARER));
    }

    // Los errores de /api/** son ProblemDetail (decisión 40). Los controllers
    // declaran solo el código y la descripción; acá se les pone el esquema.
    @Bean
    public OpenApiCustomizer erroresComoProblemDetail() {
        return openApi -> {
            ModelConverters.getInstance().read(ProblemDetail.class)
                    .forEach(openApi.getComponents()::addSchemas);
            Content problema = new Content().addMediaType(PROBLEM_JSON, new MediaType()
                    .schema(new Schema<>().$ref("#/components/schemas/ProblemDetail")));
            openApi.getPaths().values().forEach(ruta -> ruta.readOperations().forEach(operacion ->
                    operacion.getResponses().forEach((codigo, respuesta) -> {
                        if (codigo.startsWith("4")) {
                            respuesta.setContent(problema);
                        }
                    })));
        };
    }

    // Un record anidado de los DTO se publica con el nombre de su clase de
    // afuera seguido del suyo (PlanAsignadoResponseDia), decisión 95: springdoc
    // nombra por el nombre simple y juntaba en un solo schema records distintos
    // con el mismo nombre (Dia, Semana, Serie…). Los de primer nivel no cambian.
    @Bean
    public ModelConverter nombresDeRecordsAnidados() {
        return new ModelConverter() {
            @Override
            public Schema<?> resolve(AnnotatedType tipo, ModelConverterContext contexto,
                    Iterator<ModelConverter> cadena) {
                if (tipo.getType() != null && (tipo.getName() == null || tipo.getName().isBlank())) {
                    Class<?> clase = Json.mapper().constructType(tipo.getType()).getRawClass();
                    Class<?> deAfuera = clase.getEnclosingClass();
                    if (clase.isRecord() && deAfuera != null
                            && clase.getPackageName().equals(PAQUETE_DTO)
                            && !clase.isAnnotationPresent(io.swagger.v3.oas.annotations.media.Schema.class)) {
                        tipo.name(deAfuera.getSimpleName() + clase.getSimpleName());
                    }
                }
                return cadena.hasNext() ? cadena.next().resolve(tipo, contexto, cadena) : null;
            }
        };
    }
}
