package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;

class ConversorFfmpegTest {

    @Test
    void parseaDuracionDeSalidaDeFfmpeg() {
        String salida = """
                Input #0, mov,mp4,m4a,3gp,3g2,mj2, from 'clip.mov':
                  Duration: 00:00:12.48, start: 0.000000, bitrate: 4512 kb/s
                  Stream #0:0[0x1](und): Video: h264 (High) (avc1 / 0x31637661), yuv420p, 1080x1920
                """;
        assertThat(ConversorFfmpeg.parsearDuracion(salida)).isEqualTo(12.48);
    }

    @Test
    void rechazaArchivoSinPistaDeVideoODuracion() {
        assertThatThrownBy(() -> ConversorFfmpeg.parsearDuracion("Duration: 00:00:10.00\nStream #0:0: Audio: aac"))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> ConversorFfmpeg.parsearDuracion("Invalid data found when processing input"))
                .isInstanceOf(DatosInvalidosException.class);
    }
}
