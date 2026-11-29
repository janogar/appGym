package com.entrenamiento.app_entrenamiento.init;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;

// Lector mínimo de CSV para ejercicios.csv (T68): campos separados por coma,
// entre comillas si llevan comas o comillas, "" dentro de comillas es una
// comilla, fin de línea \n o \r\n y BOM opcional al principio. Las líneas
// vacías se saltean. Una comilla sin cerrar es un error.
public final class LectorCsv {

    private static final char BOM = '﻿';

    private LectorCsv() {
    }

    public static List<List<String>> leer(Reader entrada) throws IOException {
        List<List<String>> filas = new ArrayList<>();
        List<String> fila = new ArrayList<>();
        StringBuilder campo = new StringBuilder();
        boolean entreComillas = false;
        boolean primero = true;
        int c;
        while ((c = entrada.read()) != -1) {
            char ch = (char) c;
            if (primero) {
                primero = false;
                if (ch == BOM) {
                    continue;
                }
            }
            if (entreComillas) {
                if (ch != '"') {
                    campo.append(ch);
                    continue;
                }
                int siguiente = entrada.read();
                if (siguiente == '"') {
                    campo.append('"');
                    continue;
                }
                entreComillas = false;
                if (siguiente == -1) {
                    break;
                }
                c = siguiente;
                ch = (char) c;
            }
            switch (ch) {
                case '"' -> entreComillas = true;
                case ',' -> {
                    fila.add(campo.toString());
                    campo.setLength(0);
                }
                case '\r' -> {
                    // El \n que sigue cierra la fila.
                }
                case '\n' -> {
                    cerrarFila(filas, fila, campo);
                    fila = new ArrayList<>();
                }
                default -> campo.append(ch);
            }
        }
        if (entreComillas) {
            throw new IllegalArgumentException("Comilla sin cerrar en la fila " + (filas.size() + 1));
        }
        cerrarFila(filas, fila, campo);
        return filas;
    }

    private static void cerrarFila(List<List<String>> filas, List<String> fila, StringBuilder campo) {
        if (fila.isEmpty() && campo.isEmpty()) {
            return;
        }
        fila.add(campo.toString());
        campo.setLength(0);
        filas.add(fila);
    }
}
