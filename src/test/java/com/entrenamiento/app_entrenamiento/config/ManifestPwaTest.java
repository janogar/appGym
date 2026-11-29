package com.entrenamiento.app_entrenamiento.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import com.entrenamiento.app_entrenamiento.support.PostgresTestcontainersConfig;

// La PWA (decisión 113): con el manifest de prueba de src/test/resources/static,
// /manifest.webmanifest se sirve como archivo estático, con su tipo, y no cae en
// el fallback a index.html de SpaConfig. El tipo sale de server.mime-mappings,
// que solo aplica el servidor real (MockMvc no lo usa): por eso este test lo levanta.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresTestcontainersConfig.class)
class ManifestPwaTest {

    @LocalServerPort
    private int puerto;

    @Test
    void elManifestSeSirveConSuTipoYNoComoIndex() throws Exception {
        HttpResponse<String> respuesta = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + "/manifest.webmanifest")).build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(respuesta.statusCode()).isEqualTo(200);
        assertThat(respuesta.headers().firstValue("Content-Type")).hasValue("application/manifest+json");
        assertThat(respuesta.body())
                .contains("manifest de prueba (ManifestPwaTest)")
                .doesNotContain("index de prueba (SpaFallbackTest)");
    }
}
