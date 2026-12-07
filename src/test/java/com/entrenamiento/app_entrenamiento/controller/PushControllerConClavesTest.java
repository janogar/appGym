package com.entrenamiento.app_entrenamiento.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.KeyPair;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.entrenamiento.app_entrenamiento.model.SuscripcionPush;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.SuscripcionPushRepository;
import com.entrenamiento.app_entrenamiento.service.CifradoPush;
import com.entrenamiento.app_entrenamiento.support.ApiTest;

// Avisos push (T144, decisión 159) con claves VAPID generadas para el test.
class PushControllerConClavesTest extends ApiTest {

    private static final KeyPair VAPID = CifradoPush.nuevoParEfimero();
    private static final String PUBLICA = PushControllerTest.b64(CifradoPush.aPunto((ECPublicKey) VAPID.getPublic()));

    @DynamicPropertySource
    static void claves(DynamicPropertyRegistry registro) {
        byte[] d = ((ECPrivateKey) VAPID.getPrivate()).getS().toByteArray();
        byte[] escalar = new byte[32];
        int largo = Math.min(32, d.length);
        System.arraycopy(d, d.length - largo, escalar, 32 - largo, largo);
        registro.add("app.push.clave-publica", () -> PUBLICA);
        registro.add("app.push.clave-privada", () -> PushControllerTest.b64(escalar));
        registro.add("app.push.sujeto", () -> "mailto:avisos@erreme.test");
    }

    @Autowired
    SuscripcionPushRepository suscripciones;

    @Test
    void conClavesDevuelveLaClavePublica() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());

        mvc.perform(get("/api/push/clave-publica").with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clavePublica").value(PUBLICA));
    }

    @Test
    void laPruebaSinSuscripcionesDa200Con0() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());

        mvc.perform(post(PushControllerTest.SUSCRIPCIONES + "/prueba").with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enviadas").value(0));
    }

    // El servicio de push no responde (puerto cerrado): el intento cuenta y no rompe el pedido.
    @Test
    void laPruebaCuentaLasSuscripcionesAunqueElServicioNoResponda() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());
        byte[] p256dh = CifradoPush.aPunto((ECPublicKey) CifradoPush.nuevoParEfimero().getPublic());
        suscripciones.save(new SuscripcionPush(jugador.getId(), "http://localhost:1/push/x",
                PushControllerTest.b64(p256dh), PushControllerTest.b64(new byte[16]), Instant.now()));

        mvc.perform(post(PushControllerTest.SUSCRIPCIONES + "/prueba").with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enviadas").value(1));
    }
}
