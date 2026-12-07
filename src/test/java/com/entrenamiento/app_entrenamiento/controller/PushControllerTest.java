package com.entrenamiento.app_entrenamiento.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Base64;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.SuscripcionPush;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.SuscripcionPushRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.service.CifradoPush;
import com.entrenamiento.app_entrenamiento.support.ApiTest;

// Avisos push (T144, decisión 159) sin claves VAPID en el servidor: alta, baja
// y reasignación de suscripciones, y preferencias por rol.
class PushControllerTest extends ApiTest {

    static final String SUSCRIPCIONES = "/api/yo/suscripciones-push";
    static final String PREFERENCIAS = "/api/yo/preferencias-avisos";
    static final String ENDPOINT = "https://push.ejemplo.test/send/abc123";

    @Autowired
    SuscripcionPushRepository suscripciones;

    @Autowired
    UsuarioRepository usuarios;

    private Usuario entrenador;
    private Usuario jugador;
    private Usuario admin;

    @BeforeEach
    void preparar() {
        entrenador = datos.entrenador();
        jugador = datos.jugadorDe(entrenador);
        admin = usuarios.save(new Usuario("Admin", "admin-push@test", "x", Rol.ADMIN, true));
    }

    static String b64(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    // p256dh y auth con el formato que manda el navegador.
    static String cuerpo(String endpoint) {
        return cuerpo(endpoint, b64(CifradoPush.aPunto(
                (java.security.interfaces.ECPublicKey) CifradoPush.nuevoParEfimero().getPublic())),
                b64(new byte[16]));
    }

    static String cuerpo(String endpoint, String p256dh, String auth) {
        return "{\"endpoint\": \"" + endpoint + "\", \"p256dh\": \"" + p256dh + "\", \"auth\": \"" + auth + "\"}";
    }

    private ResultActions suscribir(Usuario usuario, String cuerpo) throws Exception {
        return mvc.perform(post(SUSCRIPCIONES).with(conCredenciales(usuario))
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    // ---------- Clave pública ----------

    @Test
    void sinClavesLaClavePublicaEsNull() throws Exception {
        mvc.perform(get("/api/push/clave-publica").with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clavePublica").value(nullValue()));
    }

    @Test
    void laClavePublicaSinTokenDa401() throws Exception {
        mvc.perform(get("/api/push/clave-publica")).andExpect(status().isUnauthorized());
    }

    // ---------- Alta ----------

    @Test
    void suscribirGuardaLaSuscripcionDelUsuario() throws Exception {
        suscribir(jugador, cuerpo(ENDPOINT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.endpoint").value(ENDPOINT))
                .andExpect(jsonPath("$.creadoEn").isNotEmpty())
                .andExpect(jsonPath("$.p256dh").doesNotExist());

        assertThat(suscripciones.findByEndpoint(ENDPOINT)).get()
                .extracting(SuscripcionPush::getUsuarioId).isEqualTo(jugador.getId());
    }

    @Test
    void unEndpointQueNoEsHttpsDa400() throws Exception {
        suscribir(jugador, cuerpo("http://push.ejemplo.test/send/abc")).andExpect(status().isBadRequest());
        suscribir(jugador, cuerpo("no es una url")).andExpect(status().isBadRequest());
        suscribir(jugador, cuerpo("")).andExpect(status().isBadRequest());
        assertThat(suscripciones.findByUsuarioId(jugador.getId())).isEmpty();
    }

    @Test
    void clavesMalFormadasDan400() throws Exception {
        String valida = b64(CifradoPush.aPunto(
                (java.security.interfaces.ECPublicKey) CifradoPush.nuevoParEfimero().getPublic()));

        suscribir(jugador, cuerpo(ENDPOINT, "corta", b64(new byte[16]))).andExpect(status().isBadRequest());
        suscribir(jugador, cuerpo(ENDPOINT, "###", b64(new byte[16]))).andExpect(status().isBadRequest());
        suscribir(jugador, cuerpo(ENDPOINT, b64(new byte[65]), b64(new byte[16]))).andExpect(status().isBadRequest());
        suscribir(jugador, cuerpo(ENDPOINT, valida, b64(new byte[8]))).andExpect(status().isBadRequest());
        suscribir(jugador, cuerpo(ENDPOINT, valida, "###")).andExpect(status().isBadRequest());
        suscribir(jugador, "{\"endpoint\": \"" + ENDPOINT + "\"}").andExpect(status().isBadRequest());
        assertThat(suscripciones.findByUsuarioId(jugador.getId())).isEmpty();
    }

    @Test
    void suscribirSinTokenDa401() throws Exception {
        mvc.perform(post(SUSCRIPCIONES).contentType(MediaType.APPLICATION_JSON).content(cuerpo(ENDPOINT)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void elMismoEndpointSeReasignaAlUsuarioActualConClavesNuevas() throws Exception {
        suscribir(jugador, cuerpo(ENDPOINT)).andExpect(status().isOk());
        String nueva = cuerpo(ENDPOINT);

        suscribir(entrenador, nueva).andExpect(status().isOk());

        assertThat(suscripciones.findAll()).filteredOn(s -> s.getEndpoint().equals(ENDPOINT)).singleElement()
                .satisfies(s -> {
                    assertThat(s.getUsuarioId()).isEqualTo(entrenador.getId());
                    assertThat(nueva).contains(s.getP256dh()).contains(s.getAuth());
                });
        assertThat(suscripciones.findByUsuarioId(jugador.getId())).isEmpty();
    }

    // ---------- Baja ----------

    @Test
    void desuscribirBorraLaSuscripcionPropia() throws Exception {
        suscribir(jugador, cuerpo(ENDPOINT)).andExpect(status().isOk());

        mvc.perform(delete(SUSCRIPCIONES).with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"endpoint\": \"" + ENDPOINT + "\"}"))
                .andExpect(status().isNoContent());

        assertThat(suscripciones.findByEndpoint(ENDPOINT)).isEmpty();
    }

    @Test
    void desuscribirNoTocaLaSuscripcionDeOtro() throws Exception {
        suscribir(jugador, cuerpo(ENDPOINT)).andExpect(status().isOk());

        mvc.perform(delete(SUSCRIPCIONES).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"endpoint\": \"" + ENDPOINT + "\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(delete(SUSCRIPCIONES).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"endpoint\": \"https://no.existe/x\"}"))
                .andExpect(status().isNoContent());

        assertThat(suscripciones.findByEndpoint(ENDPOINT)).get()
                .extracting(SuscripcionPush::getUsuarioId).isEqualTo(jugador.getId());
    }

    @Test
    void desuscribirSinTokenDa401() throws Exception {
        mvc.perform(delete(SUSCRIPCIONES).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"endpoint\": \"" + ENDPOINT + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    // ---------- Prueba ----------

    @Test
    void laPruebaSinClavesEnElServidorDa409() throws Exception {
        mvc.perform(post(SUSCRIPCIONES + "/prueba").with(conCredenciales(jugador)))
                .andExpect(status().isConflict());
    }

    @Test
    void laPruebaSinTokenDa401() throws Exception {
        mvc.perform(post(SUSCRIPCIONES + "/prueba")).andExpect(status().isUnauthorized());
    }

    // ---------- Preferencias ----------

    @Test
    void elEntrenadorVeSeisTiposYTodosEncendidos() throws Exception {
        mvc.perform(get(PREFERENCIAS).with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipos", hasSize(6)))
                .andExpect(jsonPath("$.tipos[0].tipo").value("ENTRENAMIENTO_EMPEZADO"))
                .andExpect(jsonPath("$.tipos[4].tipo").value("COMENTARIO"))
                .andExpect(jsonPath("$.tipos[5].tipo").value("DOLOR_ALTO"))
                .andExpect(jsonPath("$.tipos[?(@.activo == false)]", hasSize(0)));
    }

    @Test
    void elJugadorVeDosTipos() throws Exception {
        mvc.perform(get(PREFERENCIAS).with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipos", hasSize(2)))
                .andExpect(jsonPath("$.tipos[0].tipo").value("CLIP_COMENTADO"))
                .andExpect(jsonPath("$.tipos[1].tipo").value("PLAN_ASIGNADO"));
    }

    @Test
    void elAdminNoTieneTipos() throws Exception {
        mvc.perform(get(PREFERENCIAS).with(conCredenciales(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipos", hasSize(0)));
    }

    @Test
    void apagarYLeerReemplazaLosApagados() throws Exception {
        mvc.perform(put(PREFERENCIAS).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"apagados\": [\"RM_NUEVO\", \"COMENTARIO\", \"RM_NUEVO\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipos[?(@.activo == false)]", hasSize(2)))
                .andExpect(jsonPath("$.tipos[?(@.tipo == 'RM_NUEVO')].activo").value(false));

        mvc.perform(get(PREFERENCIAS).with(conCredenciales(entrenador)))
                .andExpect(jsonPath("$.tipos[?(@.tipo == 'COMENTARIO')].activo").value(false))
                .andExpect(jsonPath("$.tipos[?(@.tipo == 'DIA_TERMINADO')].activo").value(true));
        // Las preferencias son de cada usuario.
        mvc.perform(get(PREFERENCIAS).with(conCredenciales(jugador)))
                .andExpect(jsonPath("$.tipos[?(@.activo == false)]", hasSize(0)));

        mvc.perform(put(PREFERENCIAS).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"apagados\": [\"CLIP_SUBIDO\"]}"))
                .andExpect(jsonPath("$.tipos[?(@.activo == false)]", hasSize(1)))
                .andExpect(jsonPath("$.tipos[?(@.tipo == 'RM_NUEVO')].activo").value(true));

        mvc.perform(put(PREFERENCIAS).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"apagados\": []}"))
                .andExpect(jsonPath("$.tipos[?(@.activo == false)]", hasSize(0)));
    }

    @Test
    void elEntrenadorPuedeApagarDolorAlto() throws Exception {
        mvc.perform(put(PREFERENCIAS).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"apagados\": [\"DOLOR_ALTO\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipos[?(@.tipo == 'DOLOR_ALTO')].activo").value(false));
    }

    @Test
    void unTipoDeOtroRolDa400() throws Exception {
        mvc.perform(put(PREFERENCIAS).with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"apagados\": [\"RM_NUEVO\"]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put(PREFERENCIAS).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"apagados\": [\"PLAN_ASIGNADO\"]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put(PREFERENCIAS).with(conCredenciales(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"apagados\": [\"COMENTARIO\"]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void sinLaListaDeApagadosDa400() throws Exception {
        mvc.perform(put(PREFERENCIAS).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void lasPreferenciasSinTokenDan401() throws Exception {
        mvc.perform(get(PREFERENCIAS)).andExpect(status().isUnauthorized());
        mvc.perform(put(PREFERENCIAS).contentType(MediaType.APPLICATION_JSON).content("{\"apagados\": []}"))
                .andExpect(status().isUnauthorized());
    }
}
