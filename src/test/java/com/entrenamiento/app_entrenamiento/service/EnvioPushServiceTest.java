package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.interfaces.ECPublicKey;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.entrenamiento.app_entrenamiento.model.SuscripcionPush;
import com.entrenamiento.app_entrenamiento.model.TipoAviso;
import com.entrenamiento.app_entrenamiento.repository.AvisoApagadoRepository;
import com.entrenamiento.app_entrenamiento.repository.SuscripcionPushRepository;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// Envío de avisos push (T144, decisión 159) contra un servicio de push simulado
// con el HttpServer del JDK: cabeceras VAPID, cuerpo cifrado que el "celular"
// descifra, y qué hace con las respuestas 404, 410 y 500.
class EnvioPushServiceTest {

    private static final int DESTINATARIO = 1;
    private static final Instant AHORA = Instant.parse("2026-12-01T12:00:00Z");
    private static final Clock RELOJ = Clock.fixed(AHORA, ZoneOffset.UTC);

    // Un pedido recibido por el servicio de push simulado.
    private record Pedido(String metodo, String ruta, com.sun.net.httpserver.Headers cabeceras, byte[] cuerpo) {
    }

    private final JsonMapper json = JsonMapper.builder().build();
    private final AvisoApagadoRepository apagados = mock(AvisoApagadoRepository.class);
    private final SuscripcionPushRepository suscripciones = mock(SuscripcionPushRepository.class);
    private final List<Pedido> pedidos = new CopyOnWriteArrayList<>();
    private final AtomicInteger estado = new AtomicInteger(201);

    private HttpServer servidor;
    private KeyPair vapid;
    private KeyPair celular;
    private byte[] authDelCelular;
    private EnvioPushService envio;

    @BeforeEach
    void preparar() throws Exception {
        servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        servidor.createContext("/", intercambio -> {
            pedidos.add(new Pedido(intercambio.getRequestMethod(), intercambio.getRequestURI().getPath(),
                    intercambio.getRequestHeaders(), intercambio.getRequestBody().readAllBytes()));
            intercambio.sendResponseHeaders(estado.get(), -1);
            intercambio.close();
        });
        servidor.start();

        vapid = CifradoPush.nuevoParEfimero();
        celular = CifradoPush.nuevoParEfimero();
        authDelCelular = new byte[16];
        new java.security.SecureRandom().nextBytes(authDelCelular);
        envio = nuevoEnvio(publicaVapid(), privadaVapid(), "mailto:avisos@erreme.test");
    }

    @AfterEach
    void cerrar() {
        servidor.stop(0);
    }

    private EnvioPushService nuevoEnvio(String publica, String privada, String sujeto) {
        return new EnvioPushService(apagados, suscripciones, json, RELOJ, publica, privada, sujeto);
    }

    private String publicaVapid() {
        return b64(CifradoPush.aPunto((ECPublicKey) vapid.getPublic()));
    }

    private String privadaVapid() {
        byte[] d = ((java.security.interfaces.ECPrivateKey) vapid.getPrivate()).getS().toByteArray();
        byte[] escalar = new byte[32];
        System.arraycopy(d, Math.max(0, d.length - 32), escalar, 32 - Math.min(32, d.length), Math.min(32, d.length));
        return b64(escalar);
    }

    private static String b64(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String urlDelServidor() {
        return "http://localhost:" + servidor.getAddress().getPort();
    }

    private SuscripcionPush suscripcion(int id, String endpoint) {
        SuscripcionPush suscripcion = new SuscripcionPush(DESTINATARIO, endpoint,
                b64(CifradoPush.aPunto((ECPublicKey) celular.getPublic())), b64(authDelCelular), AHORA);
        ReflectionTestUtils.setField(suscripcion, "id", id);
        return suscripcion;
    }

    private void conUnaSuscripcion() {
        when(suscripciones.findByUsuarioId(DESTINATARIO))
                .thenReturn(List.of(suscripcion(5, urlDelServidor() + "/push/abc")));
    }

    private static AvisoGuardado aviso(TipoAviso tipo) {
        return new AvisoGuardado(9, DESTINATARIO, tipo, 20, "Ana Pérez", 50, 401, null, 10, "Sentadilla", null);
    }

    // Descifra el cuerpo aes128gcm con la clave privada del "celular" (RFC 8291).
    private JsonNode descifrar(byte[] cuerpo) throws Exception {
        byte[] sal = Arrays.copyOfRange(cuerpo, 0, 16);
        int idlen = cuerpo[20] & 0xff;
        byte[] publicaServidor = Arrays.copyOfRange(cuerpo, 21, 21 + idlen);
        byte[] cifrado = Arrays.copyOfRange(cuerpo, 21 + idlen, cuerpo.length);

        KeyAgreement acuerdo = KeyAgreement.getInstance("ECDH");
        acuerdo.init(celular.getPrivate());
        acuerdo.doPhase(CifradoPush.clavePublica(publicaServidor), true);
        byte[] secreto = acuerdo.generateSecret();

        byte[] infoClave = concatenar("WebPush: info\0".getBytes(StandardCharsets.US_ASCII),
                CifradoPush.aPunto((ECPublicKey) celular.getPublic()), publicaServidor);
        byte[] ikm = Arrays.copyOf(hmac(hmac(authDelCelular, secreto), concatenar(infoClave, new byte[] {1})), 32);
        byte[] prk = hmac(sal, ikm);
        byte[] cek = Arrays.copyOf(hmac(prk,
                concatenar("Content-Encoding: aes128gcm\0".getBytes(StandardCharsets.US_ASCII), new byte[] {1})), 16);
        byte[] nonce = Arrays.copyOf(hmac(prk,
                concatenar("Content-Encoding: nonce\0".getBytes(StandardCharsets.US_ASCII), new byte[] {1})), 12);

        Cipher cifrador = Cipher.getInstance("AES/GCM/NoPadding");
        cifrador.init(Cipher.DECRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(128, nonce));
        byte[] claro = cifrador.doFinal(cifrado);
        assertThat(claro[claro.length - 1]).isEqualTo((byte) 0x02);
        return json.readTree(Arrays.copyOf(claro, claro.length - 1));
    }

    private static byte[] hmac(byte[] clave, byte[] datos) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(clave, "HmacSHA256"));
        return mac.doFinal(datos);
    }

    private static byte[] concatenar(byte[]... partes) {
        List<Byte> bytes = new ArrayList<>();
        for (byte[] parte : partes) {
            for (byte b : parte) {
                bytes.add(b);
            }
        }
        byte[] resultado = new byte[bytes.size()];
        for (int i = 0; i < resultado.length; i++) {
            resultado[i] = bytes.get(i);
        }
        return resultado;
    }

    // ---------- Envío ----------

    @Test
    void mandaElAvisoConLasCabecerasVapidYElCuerpoCifrado() throws Exception {
        conUnaSuscripcion();

        envio.enviar(aviso(TipoAviso.RM_NUEVO));

        assertThat(pedidos).hasSize(1);
        Pedido pedido = pedidos.get(0);
        assertThat(pedido.metodo()).isEqualTo("POST");
        assertThat(pedido.ruta()).isEqualTo("/push/abc");
        assertThat(pedido.cabeceras().getFirst("TTL")).isEqualTo("86400");
        assertThat(pedido.cabeceras().getFirst("Content-Encoding")).isEqualTo("aes128gcm");
        assertThat(pedido.cabeceras().getFirst("Content-Type")).isEqualTo("application/octet-stream");
        assertThat(pedido.cabeceras().getFirst("Urgency")).isEqualTo("normal");

        String autorizacion = pedido.cabeceras().getFirst("Authorization");
        assertThat(autorizacion).startsWith("vapid t=").contains(", k=" + publicaVapid());
        String jwt = autorizacion.substring("vapid t=".length(), autorizacion.indexOf(", k="));
        SignedJWT firmado = SignedJWT.parse(jwt);
        ECKey publica = new ECKey.Builder(Curve.P_256, (ECPublicKey) vapid.getPublic()).build();
        assertThat(firmado.verify(new ECDSAVerifier(publica))).isTrue();
        assertThat(firmado.getHeader().getAlgorithm().getName()).isEqualTo("ES256");
        assertThat(firmado.getJWTClaimsSet().getAudience()).containsExactly(urlDelServidor());
        assertThat(firmado.getJWTClaimsSet().getSubject()).isEqualTo("mailto:avisos@erreme.test");
        assertThat(firmado.getJWTClaimsSet().getExpirationTime())
                .isEqualTo(Date.from(AHORA.plusSeconds(12 * 3600)));

        JsonNode mensaje = descifrar(pedido.cuerpo());
        assertThat(mensaje.get("avisoId").asInt()).isEqualTo(9);
        assertThat(mensaje.get("tipo").asString()).isEqualTo("RM_NUEVO");
        assertThat(mensaje.get("jugadorNombre").asString()).isEqualTo("Ana Pérez");
        assertThat(mensaje.get("diaId").asInt()).isEqualTo(401);
        assertThat(mensaje.get("clipId").isNull()).isTrue();
        assertThat(mensaje.get("ejercicioNombre").asString()).isEqualTo("Sentadilla");
        assertThat(mensaje.get("titulo").asString()).isEqualTo("Erreme");
        assertThat(mensaje.get("cuerpo").asString()).isEqualTo("Ana Pérez tiene un RM nuevo en Sentadilla");
        verify(suscripciones, never()).deleteById(anyInt());
    }

    @Test
    void elCuerpoDeCadaTipoEstaEnEspanol() {
        assertThat(EnvioPushService.cuerpoDe(aviso(TipoAviso.ENTRENAMIENTO_EMPEZADO)))
                .isEqualTo("Ana Pérez empezó a entrenar");
        assertThat(EnvioPushService.cuerpoDe(aviso(TipoAviso.DIA_TERMINADO))).isEqualTo("Ana Pérez terminó el día");
        assertThat(EnvioPushService.cuerpoDe(aviso(TipoAviso.CLIP_SUBIDO))).isEqualTo("Ana Pérez subió un video");
        assertThat(EnvioPushService.cuerpoDe(aviso(TipoAviso.COMENTARIO))).isEqualTo("Ana Pérez dejó un comentario");
        assertThat(EnvioPushService.cuerpoDe(new AvisoGuardado(
                9, DESTINATARIO, TipoAviso.DOLOR_ALTO, 20, "Ana Pérez", 50, 401, null, null, null, "dolor 4 (rodilla)")))
                .isEqualTo("Ana Pérez terminó con dolor 4 (rodilla)");
        assertThat(EnvioPushService.cuerpoDe(aviso(TipoAviso.CLIP_COMENTADO)))
                .isEqualTo("Tu entrenador comentó tu video");
        assertThat(EnvioPushService.cuerpoDe(aviso(TipoAviso.PLAN_ASIGNADO))).isEqualTo("Tenés un plan nuevo");
    }

    @Test
    void unaRespuesta404BorraLaSuscripcion() {
        conUnaSuscripcion();
        estado.set(404);

        envio.enviar(aviso(TipoAviso.COMENTARIO));

        assertThat(pedidos).hasSize(1);
        verify(suscripciones).deleteById(5);
    }

    @Test
    void unaRespuesta410BorraLaSuscripcion() {
        conUnaSuscripcion();
        estado.set(410);

        envio.enviar(aviso(TipoAviso.COMENTARIO));

        verify(suscripciones).deleteById(5);
    }

    @Test
    void unaRespuesta500NoBorraLaSuscripcion() {
        conUnaSuscripcion();
        estado.set(500);

        envio.enviar(aviso(TipoAviso.COMENTARIO));

        assertThat(pedidos).hasSize(1);
        verify(suscripciones, never()).deleteById(anyInt());
    }

    @Test
    void unaSuscripcionCaidaNoCortaLasDemas() {
        when(suscripciones.findByUsuarioId(DESTINATARIO)).thenReturn(List.of(
                suscripcion(5, "http://localhost:1/inalcanzable"),
                suscripcion(6, urlDelServidor() + "/push/b")));

        envio.enviar(aviso(TipoAviso.COMENTARIO));

        assertThat(pedidos).hasSize(1);
        assertThat(pedidos.get(0).ruta()).isEqualTo("/push/b");
        verify(suscripciones, never()).deleteById(anyInt());
    }

    @Test
    void unTipoApagadoNoSeEnvia() {
        conUnaSuscripcion();
        when(apagados.existsByUsuarioIdAndTipo(DESTINATARIO, TipoAviso.RM_NUEVO)).thenReturn(true);

        envio.enviar(aviso(TipoAviso.RM_NUEVO));

        assertThat(pedidos).isEmpty();
    }

    @Test
    void dolorAltoApagadoNoSeEnvia() {
        conUnaSuscripcion();
        when(apagados.existsByUsuarioIdAndTipo(DESTINATARIO, TipoAviso.DOLOR_ALTO)).thenReturn(true);

        envio.enviar(aviso(TipoAviso.DOLOR_ALTO));

        assertThat(pedidos).isEmpty();
    }

    @Test
    void sinClavesNoEnvia() {
        conUnaSuscripcion();
        EnvioPushService sinClaves = nuevoEnvio("", "", "");

        sinClaves.enviar(aviso(TipoAviso.RM_NUEVO));

        assertThat(sinClaves.configurado()).isFalse();
        assertThat(sinClaves.clavePublica()).isNull();
        assertThat(pedidos).isEmpty();
        verify(suscripciones, never()).findByUsuarioId(anyInt());
    }

    @Test
    void conAlgunaClaveVaciaQuedaApagado() {
        assertThat(nuevoEnvio(publicaVapid(), privadaVapid(), "").configurado()).isFalse();
        assertThat(nuevoEnvio(publicaVapid(), "", "mailto:a@b.c").configurado()).isFalse();
    }

    @Test
    void conClavesInvalidasNoArranca() {
        assertThatThrownBy(() -> nuevoEnvio("no-es-una-clave", privadaVapid(), "mailto:a@b.c"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> nuevoEnvio(publicaVapid(), b64(new byte[32]), "mailto:a@b.c"))
                .isInstanceOf(IllegalStateException.class);
        // Privada de otro par: no corresponde a la pública.
        KeyPair otro = CifradoPush.nuevoParEfimero();
        byte[] d = ((java.security.interfaces.ECPrivateKey) otro.getPrivate()).getS().toByteArray();
        byte[] escalar = new byte[32];
        System.arraycopy(d, Math.max(0, d.length - 32), escalar, 32 - Math.min(32, d.length), Math.min(32, d.length));
        assertThatThrownBy(() -> nuevoEnvio(publicaVapid(), b64(escalar), "mailto:a@b.c"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> nuevoEnvio(publicaVapid(), privadaVapid(), "avisos@erreme.test"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void unEventoSinSuscripcionesNoMandaNada() {
        when(suscripciones.findByUsuarioId(DESTINATARIO)).thenReturn(List.of());

        envio.enviar(aviso(TipoAviso.RM_NUEVO));

        assertThat(pedidos).isEmpty();
    }

    // ---------- Prueba ----------

    @Test
    void laPruebaMandaATodasLasSuscripcionesSinMirarPreferencias() throws Exception {
        conUnaSuscripcion();
        when(apagados.existsByUsuarioIdAndTipo(anyInt(), any())).thenReturn(true);

        int enviadas = envio.enviarPrueba(DESTINATARIO);

        assertThat(enviadas).isEqualTo(1);
        assertThat(pedidos).hasSize(1);
        JsonNode mensaje = descifrar(pedidos.get(0).cuerpo());
        assertThat(mensaje.get("tipo").asString()).isEqualTo("PRUEBA");
        assertThat(mensaje.get("titulo").asString()).isEqualTo("Erreme");
        assertThat(mensaje.get("cuerpo").asString()).isEqualTo("Los avisos funcionan en este celular");
    }

    @Test
    void laPruebaSinSuscripcionesDa0() {
        when(suscripciones.findByUsuarioId(DESTINATARIO)).thenReturn(List.of());

        assertThat(envio.enviarPrueba(DESTINATARIO)).isZero();
        assertThat(pedidos).isEmpty();
    }

    @Test
    void laPruebaSinClavesDa409() {
        EnvioPushService sinClaves = nuevoEnvio("", "", "");

        assertThatThrownBy(() -> sinClaves.enviarPrueba(DESTINATARIO)).isInstanceOf(ConflictoException.class)
                .hasMessage("Los avisos push no están configurados en el servidor");
    }

}
