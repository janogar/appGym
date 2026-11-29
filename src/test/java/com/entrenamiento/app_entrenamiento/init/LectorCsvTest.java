package com.entrenamiento.app_entrenamiento.init;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.StringReader;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Lector del CSV de ejercicios (T68): comillas, "", campos vacíos, BOM y fin de línea. */
class LectorCsvTest {

    private static List<List<String>> leer(String texto) throws IOException {
        return LectorCsv.leer(new StringReader(texto));
    }

    @Test
    void unaComaDentroDeComillasNoCortaElCampo() throws IOException {
        assertThat(leer("\"BANCO PLANO, BODOQUE, ROLO\",P,\r\n"))
                .containsExactly(List.of("BANCO PLANO, BODOQUE, ROLO", "P", ""));
    }

    @Test
    void dosComillasDentroDeComillasSonUnaComilla() throws IOException {
        assertThat(leer("\"ROTACION \"\"W\"\" CON SOGA\",WU,\n\"PARED\"\"\",WU,\n"))
                .containsExactly(
                        List.of("ROTACION \"W\" CON SOGA", "WU", ""),
                        List.of("PARED\"", "WU", ""));
    }

    @Test
    void conservaLosCamposVacios() throws IOException {
        assertThat(leer("A,,\n,P,x\n\"\",WU,"))
                .containsExactly(
                        List.of("A", "", ""),
                        List.of("", "P", "x"),
                        List.of("", "WU", ""));
    }

    @Test
    void ignoraElBomDelPrincipio() throws IOException {
        assertThat(leer("﻿nombre,tipo,video\r\nSENTADILLA,P,https://v\r\n"))
                .containsExactly(
                        List.of("nombre", "tipo", "video"),
                        List.of("SENTADILLA", "P", "https://v"));
    }

    @Test
    void salteaLasLineasVacias() throws IOException {
        assertThat(leer("A,P\r\n\r\nB,WU")).containsExactly(List.of("A", "P"), List.of("B", "WU"));
    }

    @Test
    void unaComillaSinCerrarEsUnError() {
        assertThatThrownBy(() -> leer("\"SIN CERRAR,P,\n"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
