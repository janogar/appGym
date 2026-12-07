package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.interfaces.ECPublicKey;
import java.util.Base64;

import org.junit.jupiter.api.Test;

// Cifrado del mensaje push (T144, decisión 159) con el ejemplo de la sección 5
// y el apéndice del RFC 8291: el cuerpo tiene que coincidir byte a byte.
class CifradoPushTest {

    private static final String MENSAJE = "When I grow up, I want to be a watermelon";
    private static final String AS_PRIVADA = "yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw";
    private static final String AS_PUBLICA =
            "BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8";
    private static final String UA_PUBLICA =
            "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";
    private static final String AUTH = "BTBZMqHH6r4Tts7J_aSIgg";
    private static final String SAL = "DGv6ra1nlYgDCS1FRnbzlw";
    private static final String CUERPO_ESPERADO =
            "DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6Tlz"
                    + "AC8wEqKK6PBru3jl7A_yl95bQpu6cVPTpK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN";

    private static byte[] b64(String valor) {
        return Base64.getUrlDecoder().decode(valor);
    }

    @Test
    void coincideConElVectorDelRfc8291() throws Exception {
        KeyPair servidor = new KeyPair(
                CifradoPush.clavePublica(b64(AS_PUBLICA)), CifradoPush.clavePrivada(b64(AS_PRIVADA)));

        byte[] cuerpo = CifradoPush.cifrar(MENSAJE.getBytes(StandardCharsets.US_ASCII),
                b64(UA_PUBLICA), b64(AUTH), servidor, b64(SAL));

        assertThat(cuerpo).isEqualTo(b64(CUERPO_ESPERADO));
    }

    @Test
    void laClavePublicaVuelveAlMismoPunto() throws Exception {
        ECPublicKey clave = CifradoPush.clavePublica(b64(AS_PUBLICA));

        assertThat(CifradoPush.aPunto(clave)).isEqualTo(b64(AS_PUBLICA));
    }

    @Test
    void elCuerpoLlevaSalRegistroYClaveEfimeraNuevasEnCadaMensaje() throws Exception {
        byte[] uno = CifradoPush.cifrar("hola".getBytes(StandardCharsets.UTF_8), b64(UA_PUBLICA), b64(AUTH));
        byte[] otro = CifradoPush.cifrar("hola".getBytes(StandardCharsets.UTF_8), b64(UA_PUBLICA), b64(AUTH));

        assertThat(uno).hasSize(16 + 4 + 1 + 65 + 4 + 1 + 16);
        assertThat(uno[16 + 2]).isEqualTo((byte) 0x10);
        assertThat(uno[16 + 4]).isEqualTo((byte) 65);
        assertThat(uno[16 + 5]).isEqualTo((byte) 0x04);
        assertThat(uno).isNotEqualTo(otro);
    }

    @Test
    void unPayloadQueNoEntraEnUnRegistroDaError() {
        assertThatThrownBy(() -> CifradoPush.cifrar(new byte[5000], b64(UA_PUBLICA), b64(AUTH)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
