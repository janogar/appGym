package com.entrenamiento.app_entrenamiento.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Component;

// Firma de los enlaces de los clips (T89, decisión 123): HMAC-SHA256 del clip,
// el tipo de archivo (video o portada) y el instante de vencimiento, con la
// clave del JWT y un prefijo propio para que una firma no valga para otra cosa.
// Sin estado: el enlace se valida solo con la firma y la hora.
@Component
public class EnlacesClip {

    private final SecretKey clave;

    public EnlacesClip(SecretKey claveJwt) {
        this.clave = claveJwt;
    }

    public String firmar(int clipId, String tipo, long venceEpoch) {
        return HexFormat.of().formatHex(hmac(clipId, tipo, venceEpoch));
    }

    public boolean esValida(int clipId, String tipo, long venceEpoch, String firma) {
        if (firma == null) {
            return false;
        }
        byte[] esperada = firmar(clipId, tipo, venceEpoch).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(esperada, firma.getBytes(StandardCharsets.UTF_8));
    }

    private byte[] hmac(int clipId, String tipo, long venceEpoch) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(clave.getEncoded(), "HmacSHA256"));
            return mac.doFinal(("clip|" + clipId + "|" + tipo + "|" + venceEpoch).getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo firmar el enlace", e);
        }
    }
}
