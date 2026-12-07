package com.entrenamiento.app_entrenamiento.service;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

// Cifrado del mensaje push, RFC 8291 con el content coding aes128gcm del RFC
// 8188 (T144, decisión 159). Solo el JDK: ECDH P-256, HKDF con HMAC-SHA256 y
// AES-128-GCM. Un solo registro de 4096 bytes: alcanza para el aviso, que es
// un JSON corto. Cuerpo: sal (16) | rs (4) | largo de la clave (1) = 65 |
// clave pública efímera del servidor (65) | texto cifrado.
public final class CifradoPush {

    public static final int LARGO_PUNTO = 65;
    public static final int LARGO_AUTH = 16;
    public static final int LARGO_ESCALAR = 32;

    private static final int TAMANO_REGISTRO = 4096;
    private static final int LARGO_ENCABEZADO = 16 + 4 + 1 + LARGO_PUNTO;
    private static final int LARGO_TAG = 16;
    // Cabe el payload, el delimitador (1) y la etiqueta de GCM en un registro.
    private static final int MAXIMO_PAYLOAD = TAMANO_REGISTRO - LARGO_TAG - 1;

    private static final SecureRandom ALEATORIO = new SecureRandom();

    private CifradoPush() {
    }

    // Con un par de claves efímero y una sal nuevos en cada mensaje.
    public static byte[] cifrar(byte[] payload, byte[] clavePublicaAgente, byte[] auth) {
        byte[] sal = new byte[16];
        ALEATORIO.nextBytes(sal);
        return cifrar(payload, clavePublicaAgente, auth, nuevoParEfimero(), sal);
    }

    // Con el par de claves y la sal dados: para probar con el vector del RFC.
    public static byte[] cifrar(
            byte[] payload, byte[] clavePublicaAgente, byte[] auth, KeyPair parServidor, byte[] sal) {

        if (payload.length > MAXIMO_PAYLOAD) {
            throw new IllegalArgumentException("El payload push no entra en un registro");
        }
        try {
            byte[] publicaServidor = aPunto((ECPublicKey) parServidor.getPublic());

            KeyAgreement acuerdo = KeyAgreement.getInstance("ECDH");
            acuerdo.init(parServidor.getPrivate());
            acuerdo.doPhase(clavePublica(clavePublicaAgente), true);
            byte[] secretoEcdh = acuerdo.generateSecret();

            byte[] prkClave = hmac(auth, secretoEcdh);
            byte[] infoClave = unir("WebPush: info\0".getBytes(StandardCharsets.US_ASCII),
                    clavePublicaAgente, publicaServidor);
            byte[] ikm = expandir(prkClave, infoClave, 32);

            byte[] prk = hmac(sal, ikm);
            byte[] cek = expandir(prk, "Content-Encoding: aes128gcm\0".getBytes(StandardCharsets.US_ASCII), 16);
            byte[] nonce = expandir(prk, "Content-Encoding: nonce\0".getBytes(StandardCharsets.US_ASCII), 12);

            // Único (y último) registro: el payload y el delimitador 0x02.
            byte[] claro = Arrays.copyOf(payload, payload.length + 1);
            claro[payload.length] = 0x02;
            Cipher cifrador = Cipher.getInstance("AES/GCM/NoPadding");
            cifrador.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(128, nonce));
            byte[] cifrado = cifrador.doFinal(claro);

            ByteArrayOutputStream cuerpo = new ByteArrayOutputStream(LARGO_ENCABEZADO + cifrado.length);
            cuerpo.writeBytes(sal);
            cuerpo.writeBytes(new byte[] {0, 0, 0x10, 0});
            cuerpo.write(LARGO_PUNTO);
            cuerpo.writeBytes(publicaServidor);
            cuerpo.writeBytes(cifrado);
            return cuerpo.toByteArray();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo cifrar el mensaje push", e);
        }
    }

    public static KeyPair nuevoParEfimero() {
        try {
            KeyPairGenerator generador = KeyPairGenerator.getInstance("EC");
            generador.initialize(new ECGenParameterSpec("secp256r1"), ALEATORIO);
            return generador.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo generar el par de claves", e);
        }
    }

    // Punto P-256 sin comprimir (0x04 | x | y, 65 bytes) a clave pública.
    public static ECPublicKey clavePublica(byte[] punto) throws GeneralSecurityException {
        if (punto.length != LARGO_PUNTO || punto[0] != 0x04) {
            throw new GeneralSecurityException("Punto P-256 sin comprimir inválido");
        }
        ECPoint w = new ECPoint(
                new BigInteger(1, Arrays.copyOfRange(punto, 1, 33)),
                new BigInteger(1, Arrays.copyOfRange(punto, 33, 65)));
        return (ECPublicKey) KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(w, parametrosP256()));
    }

    // Escalar de 32 bytes a clave privada.
    public static ECPrivateKey clavePrivada(byte[] escalar) throws GeneralSecurityException {
        return (ECPrivateKey) KeyFactory.getInstance("EC")
                .generatePrivate(new ECPrivateKeySpec(new BigInteger(1, escalar), parametrosP256()));
    }

    // Clave pública a punto sin comprimir de 65 bytes.
    public static byte[] aPunto(ECPublicKey clave) {
        byte[] punto = new byte[LARGO_PUNTO];
        punto[0] = 0x04;
        copiarSinSigno(clave.getW().getAffineX(), punto, 1);
        copiarSinSigno(clave.getW().getAffineY(), punto, 33);
        return punto;
    }

    private static ECParameterSpec parametrosP256() throws GeneralSecurityException {
        AlgorithmParameters parametros = AlgorithmParameters.getInstance("EC");
        parametros.init(new ECGenParameterSpec("secp256r1"));
        return parametros.getParameterSpec(ECParameterSpec.class);
    }

    // Entero a 32 bytes con ceros a la izquierda, sin el byte de signo.
    private static void copiarSinSigno(BigInteger valor, byte[] destino, int desde) {
        byte[] bytes = valor.toByteArray();
        int origen = Math.max(0, bytes.length - 32);
        int largo = bytes.length - origen;
        System.arraycopy(bytes, origen, destino, desde + 32 - largo, largo);
    }

    private static byte[] hmac(byte[] clave, byte[] datos) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(clave, "HmacSHA256"));
        return mac.doFinal(datos);
    }

    // HKDF-Expand para hasta 32 bytes: un solo bloque, T(1) = HMAC(PRK, info | 0x01).
    private static byte[] expandir(byte[] prk, byte[] info, int largo) throws GeneralSecurityException {
        return Arrays.copyOf(hmac(prk, unir(info, new byte[] {1})), largo);
    }

    private static byte[] unir(byte[]... partes) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        for (byte[] parte : partes) {
            salida.writeBytes(parte);
        }
        return salida.toByteArray();
    }
}
