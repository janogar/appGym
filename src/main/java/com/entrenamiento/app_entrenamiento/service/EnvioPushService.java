package com.entrenamiento.app_entrenamiento.service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.entrenamiento.app_entrenamiento.model.SuscripcionPush;
import com.entrenamiento.app_entrenamiento.repository.AvisoApagadoRepository;
import com.entrenamiento.app_entrenamiento.repository.SuscripcionPushRepository;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import tools.jackson.databind.json.JsonMapper;

// Envío de avisos push (T144, decisión 159): Web Push con VAPID (RFC 8292) y el
// mensaje cifrado con RFC 8291 (CifradoPush). Las claves vienen del entorno
// (app.push.*). Sin ellas no manda nada; con claves inválidas la app no arranca.
// Una suscripción que el servicio de push da por muerta (404 o 410) se borra;
// cualquier otro fallo se registra y no corta las demás suscripciones.
@Service
public class EnvioPushService {

    private static final Logger LOG = LoggerFactory.getLogger(EnvioPushService.class);

    private static final Duration VIDA_JWT = Duration.ofHours(12);
    private static final Duration ESPERA_CONEXION = Duration.ofSeconds(5);
    private static final Duration ESPERA_RESPUESTA = Duration.ofSeconds(10);
    private static final String TITULO = "Erreme";

    private final AvisoApagadoRepository apagados;
    private final SuscripcionPushRepository suscripciones;
    private final JsonMapper jsonMapper;
    private final Clock clock;
    private final HttpClient cliente = HttpClient.newBuilder().connectTimeout(ESPERA_CONEXION).build();

    // null sin claves (el envío queda apagado).
    private final ECKey clave;
    private final String clavePublica;
    private final String sujeto;

    public EnvioPushService(
            AvisoApagadoRepository apagados,
            SuscripcionPushRepository suscripciones,
            JsonMapper jsonMapper,
            Clock clock,
            @Value("${app.push.clave-publica:}") String clavePublica,
            @Value("${app.push.clave-privada:}") String clavePrivada,
            @Value("${app.push.sujeto:}") String sujeto) {

        this.apagados = apagados;
        this.suscripciones = suscripciones;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
        if (clavePublica.isBlank() || clavePrivada.isBlank() || sujeto.isBlank()) {
            LOG.warn("Avisos push apagados: faltan VAPID_PUBLIC_KEY, VAPID_PRIVATE_KEY o VAPID_SUBJECT");
            this.clave = null;
            this.clavePublica = null;
            this.sujeto = null;
        } else {
            this.clave = armarClave(clavePublica.trim(), clavePrivada.trim());
            this.clavePublica = clavePublica.trim();
            this.sujeto = validarSujeto(sujeto.trim());
        }
    }

    public boolean configurado() {
        return clave != null;
    }

    // Clave pública VAPID en base64url, o null sin claves.
    public String clavePublica() {
        return clavePublica;
    }

    // Manda el aviso a todas las suscripciones del destinatario, salvo que
    // haya apagado ese tipo. Corre en otro hilo: no lanza.
    public void enviar(AvisoGuardado aviso) {
        if (!configurado()) {
            return;
        }
        try {
            if (apagados.existsByUsuarioIdAndTipo(aviso.destinatarioId(), aviso.tipo())) {
                return;
            }
            List<SuscripcionPush> destinos = suscripciones.findByUsuarioId(aviso.destinatarioId());
            if (destinos.isEmpty()) {
                return;
            }
            byte[] payload = jsonMapper.writeValueAsBytes(payloadDe(aviso));
            destinos.forEach(destino -> mandar(destino, payload));
        } catch (RuntimeException e) {
            LOG.warn("No se pudo mandar el aviso push {}", aviso.avisoId(), e);
        }
    }

    // Prueba del botón "Probar avisos": a todas las suscripciones del usuario,
    // sin mirar sus preferencias. Devuelve a cuántas intentó mandar.
    public int enviarPrueba(int usuarioId) {
        if (!configurado()) {
            throw new ConflictoException("Los avisos push no están configurados en el servidor");
        }
        List<SuscripcionPush> destinos = suscripciones.findByUsuarioId(usuarioId);
        if (destinos.isEmpty()) {
            return 0;
        }
        Map<String, Object> mensaje = new LinkedHashMap<>();
        mensaje.put("tipo", "PRUEBA");
        mensaje.put("titulo", TITULO);
        mensaje.put("cuerpo", "Los avisos funcionan en este celular");
        byte[] payload = jsonMapper.writeValueAsBytes(mensaje);
        destinos.forEach(destino -> mandar(destino, payload));
        return destinos.size();
    }

    private Map<String, Object> payloadDe(AvisoGuardado aviso) {
        Map<String, Object> mensaje = new LinkedHashMap<>();
        mensaje.put("avisoId", aviso.avisoId());
        mensaje.put("tipo", aviso.tipo());
        mensaje.put("jugadorId", aviso.jugadorId());
        mensaje.put("jugadorNombre", aviso.jugadorNombre());
        mensaje.put("planId", aviso.planId());
        mensaje.put("diaId", aviso.diaId());
        mensaje.put("clipId", aviso.clipId());
        mensaje.put("ejercicioId", aviso.ejercicioId());
        mensaje.put("ejercicioNombre", aviso.ejercicioNombre());
        mensaje.put("titulo", TITULO);
        mensaje.put("cuerpo", cuerpoDe(aviso));
        return mensaje;
    }

    static String cuerpoDe(AvisoGuardado aviso) {
        String jugador = aviso.jugadorNombre();
        return switch (aviso.tipo()) {
            case ENTRENAMIENTO_EMPEZADO -> jugador + " empezó a entrenar";
            case DIA_TERMINADO -> jugador + " terminó el día";
            case RM_NUEVO -> aviso.ejercicioNombre() == null
                    ? jugador + " tiene un RM nuevo"
                    : jugador + " tiene un RM nuevo en " + aviso.ejercicioNombre();
            case CLIP_SUBIDO -> jugador + " subió un video";
            case COMENTARIO -> jugador + " dejó un comentario";
            case CLIP_COMENTADO -> "Tu entrenador comentó tu video";
            case DOLOR_ALTO -> jugador + " terminó con " + aviso.detalle();
            case PLAN_ASIGNADO -> "Tenés un plan nuevo";
        };
    }

    private void mandar(SuscripcionPush destino, byte[] payload) {
        try {
            byte[] cuerpo = CifradoPush.cifrar(payload,
                    Base64.getUrlDecoder().decode(destino.getP256dh()),
                    Base64.getUrlDecoder().decode(destino.getAuth()));
            URI endpoint = URI.create(destino.getEndpoint());
            HttpRequest pedido = HttpRequest.newBuilder(endpoint)
                    .timeout(ESPERA_RESPUESTA)
                    .header("Authorization", "vapid t=" + jwtVapid(endpoint) + ", k=" + clavePublica)
                    .header("TTL", "86400")
                    .header("Urgency", "normal")
                    .header("Content-Encoding", "aes128gcm")
                    .header("Content-Type", "application/octet-stream")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(cuerpo))
                    .build();
            int estado = cliente.send(pedido, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (estado == 404 || estado == 410) {
                suscripciones.deleteById(destino.getId());
            } else if (estado < 200 || estado >= 300) {
                LOG.warn("El servicio de push respondió {} a la suscripción {}", estado, destino.getId());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            LOG.warn("Envío push interrumpido (suscripción {})", destino.getId());
        } catch (IOException | RuntimeException e) {
            LOG.warn("No se pudo mandar el push a la suscripción {}", destino.getId(), e);
        }
    }

    // JWT VAPID: audiencia = origen del servicio de push, vence en 12 horas.
    private String jwtVapid(URI endpoint) {
        try {
            String origen = endpoint.getScheme() + "://" + endpoint.getHost()
                    + (endpoint.getPort() == -1 ? "" : ":" + endpoint.getPort());
            SignedJWT jwt = firmar(new JWTClaimsSet.Builder()
                    .audience(origen)
                    .expirationTime(Date.from(clock.instant().plus(VIDA_JWT)))
                    .subject(sujeto)
                    .build());
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException("No se pudo firmar el JWT VAPID", e);
        }
    }

    private SignedJWT firmar(JWTClaimsSet claims) throws JOSEException {
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.ES256).type(JOSEObjectType.JWT).build(), claims);
        jwt.sign(new ECDSASigner(clave));
        return jwt;
    }

    // Claves inválidas: la app no arranca, como con JWT_SECRET. Además de leerlas,
    // firma y verifica un JWT para asegurar que la privada corresponde a la pública.
    private static ECKey armarClave(String publica, String privada) {
        try {
            byte[] punto = Base64.getUrlDecoder().decode(publica);
            byte[] escalar = Base64.getUrlDecoder().decode(privada);
            if (punto.length != CifradoPush.LARGO_PUNTO || escalar.length != CifradoPush.LARGO_ESCALAR) {
                throw new IllegalStateException("VAPID_PUBLIC_KEY debe tener 65 bytes y VAPID_PRIVATE_KEY 32 "
                        + "(base64url sin relleno)");
            }
            ECKey ecKey = new ECKey.Builder(Curve.P_256, CifradoPush.clavePublica(punto))
                    .privateKey(CifradoPush.clavePrivada(escalar))
                    .build();
            SignedJWT prueba = new SignedJWT(new JWSHeader(JWSAlgorithm.ES256),
                    new JWTClaimsSet.Builder().subject("prueba").build());
            prueba.sign(new ECDSASigner(ecKey));
            if (!prueba.verify(new ECDSAVerifier(ecKey.toPublicJWK()))) {
                throw new IllegalStateException("VAPID_PRIVATE_KEY no corresponde a VAPID_PUBLIC_KEY");
            }
            return ecKey;
        } catch (IllegalArgumentException | java.security.GeneralSecurityException | JOSEException e) {
            throw new IllegalStateException("VAPID_PUBLIC_KEY o VAPID_PRIVATE_KEY inválidas", e);
        }
    }

    private static String validarSujeto(String sujeto) {
        if (!sujeto.startsWith("mailto:") && !sujeto.startsWith("https:")) {
            throw new IllegalStateException("VAPID_SUBJECT debe empezar con mailto: o https:");
        }
        return sujeto;
    }
}
