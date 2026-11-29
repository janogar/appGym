package com.entrenamiento.app_entrenamiento.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import com.entrenamiento.app_entrenamiento.support.PostgresTestcontainersConfig;

// Carga de la web (decisión 116): las respuestas se comprimen y los archivos
// con hash de /assets/ se guardan sin vencimiento; index.html y la API siguen
// sin caché. La compresión la hace Tomcat (MockMvc no la ve): por eso este
// test levanta el servidor real, con los archivos de src/test/resources/static.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresTestcontainersConfig.class)
class CargaWebTest {

    private static final String SIN_CACHE = "no-store";

    @LocalServerPort
    private int puerto;

    private HttpResponse<byte[]> pedir(String ruta) throws Exception {
        return HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + ruta))
                        .header("Accept-Encoding", "gzip")
                        .build(),
                HttpResponse.BodyHandlers.ofByteArray());
    }

    private static String descomprimir(byte[] cuerpo) throws IOException {
        try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(cuerpo))) {
            return new String(gzip.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void unAssetLlegaComprimidoYSeGuardaSinVencimiento() throws Exception {
        HttpResponse<byte[]> respuesta = pedir("/assets/app-prueba.js");

        assertThat(respuesta.statusCode()).isEqualTo(200);
        assertThat(respuesta.headers().firstValue("Content-Encoding")).hasValue("gzip");
        assertThat(respuesta.headers().firstValue("Cache-Control"))
                .hasValue("max-age=31536000, public, immutable");
        assertThat(descomprimir(respuesta.body())).contains("asset de prueba (CargaWebTest)");
    }

    @Test
    void unAssetQueNoExisteDa404SinIndex() throws Exception {
        HttpResponse<byte[]> respuesta = pedir("/assets/no-existe.js");

        assertThat(respuesta.statusCode()).isEqualTo(404);
        assertThat(new String(respuesta.body(), StandardCharsets.UTF_8))
                .doesNotContain("index de prueba (SpaFallbackTest)");
    }

    @Test
    void indexYLasRutasDeLaSpaSiguenSinCache() throws Exception {
        for (String ruta : new String[] { "/index.html", "/jugadores/7/plan" }) {
            HttpResponse<byte[]> respuesta = pedir(ruta);

            assertThat(respuesta.statusCode()).isEqualTo(200);
            assertThat(respuesta.headers().firstValue("Cache-Control")).hasValueSatisfying(
                    valor -> assertThat(valor).contains(SIN_CACHE).doesNotContain("immutable"));
        }
    }

    @Test
    void laApiSigueSinCache() throws Exception {
        HttpResponse<byte[]> respuesta = pedir("/api/yo");

        assertThat(respuesta.statusCode()).isEqualTo(401);
        assertThat(respuesta.headers().firstValue("Cache-Control")).hasValueSatisfying(
                valor -> assertThat(valor).contains(SIN_CACHE));
    }

    // Un JSON grande (el de OpenAPI, público) también llega comprimido.
    @Test
    void unJsonGrandeLlegaComprimidoYSinCache() throws Exception {
        HttpResponse<byte[]> respuesta = pedir("/v3/api-docs");

        assertThat(respuesta.statusCode()).isEqualTo(200);
        assertThat(respuesta.headers().firstValue("Content-Encoding")).hasValue("gzip");
        assertThat(respuesta.headers().firstValue("Cache-Control")).hasValueSatisfying(
                valor -> assertThat(valor).contains(SIN_CACHE));
        assertThat(descomprimir(respuesta.body())).contains("\"openapi\"");
    }
}
