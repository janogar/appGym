package com.entrenamiento.app_entrenamiento.config;

import java.io.IOException;
import java.time.Duration;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

// Sirve la web (SPA) desde classpath:/static/, adonde ./mvnw package copia
// web/dist (decisión 87). Un archivo que existe se sirve tal cual; cualquier
// otra ruta devuelve index.html, para que recargar una ruta de la SPA
// funcione. /api/**, /actuator/** y Swagger no tienen fallback: lo que no
// existe ahí sigue dando 404. Tampoco lo tiene una ruta cuyo último tramo
// tiene extensión (/favicon.ico, /icono-viejo.png): es un archivo que falta,
// no una ruta de la SPA, y da 404. Sin index.html (./mvnw test o la API sola
// en desarrollo) no hay fallback.
@Configuration
public class SpaConfig implements WebMvcConfigurer {

    private static final String[] SIN_FALLBACK = { "api", "actuator", "v3/api-docs", "swagger-ui" };

    // Los archivos de /assets/ llevan un hash en el nombre (Vite): si cambian,
    // cambia el nombre. Se guardan en el navegador sin vencimiento (decisión
    // 116). El resto (index.html, rutas de la SPA, /api/**) no fija
    // Cache-Control y se queda con el no-store de Spring Security, que no pisa
    // el que pone este handler. Un asset que no existe da 404, sin fallback.
    private static final CacheControl CACHE_ASSETS = CacheControl.maxAge(Duration.ofDays(365))
            .cachePublic()
            .immutable();

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/assets/**")
                .addResourceLocations("classpath:/static/assets/")
                .setCacheControl(CACHE_ASSETS);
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
        return !tieneExtension(ruta);
    }

    private static boolean tieneExtension(String ruta) {
        String ultimoTramo = ruta.substring(ruta.lastIndexOf('/') + 1);
        return ultimoTramo.contains(".");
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
