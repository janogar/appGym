package com.entrenamiento.app_entrenamiento.config;

import java.io.IOException;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

// Sirve la web (SPA) desde classpath:/static/, adonde ./mvnw package copia
// web/dist (decisión 87). Un archivo que existe se sirve tal cual; cualquier
// otra ruta devuelve index.html, para que recargar una ruta de la SPA
// funcione. /api/**, /actuator/** y Swagger no tienen fallback: lo que no
// existe ahí sigue dando 404. Sin index.html (./mvnw test o la API sola en
// desarrollo) no hay fallback.
@Configuration
public class SpaConfig implements WebMvcConfigurer {

    private static final String[] SIN_FALLBACK = { "api", "actuator", "v3/api-docs", "swagger-ui" };

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/")
                .resourceChain(true)
                .addResolver(new FallbackIndexResolver());
    }

    static boolean tieneFallback(String ruta) {
        for (String prefijo : SIN_FALLBACK) {
            if (ruta.equals(prefijo) || ruta.startsWith(prefijo + "/")) {
                return false;
            }
        }
        return true;
    }

    private static class FallbackIndexResolver extends PathResourceResolver {

        @Override
        protected Resource getResource(String ruta, Resource ubicacion) throws IOException {
            Resource archivo = super.getResource(ruta, ubicacion);
            if (archivo != null || !tieneFallback(ruta)) {
                return archivo;
            }
            return super.getResource("index.html", ubicacion);
        }
    }
}
