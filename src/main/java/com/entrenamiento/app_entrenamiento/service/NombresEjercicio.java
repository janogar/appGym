package com.entrenamiento.app_entrenamiento.service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

// Nombres de ejercicios iguales o parecidos (T82). Normaliza para comparar:
// sin tildes ni mayúsculas, los signos como espacios salvo el "+" (une
// ejercicios: cuenta), las abreviaturas del gimnasio completas, el plural en
// singular y sin palabras de unión. La similitud es de texto, en memoria: sin
// pg_trgm, IA ni servicios externos.
final class NombresEjercicio {

    // Las abreviaturas que usa el catálogo, escritas completas. "C" es "C/",
    // "con": después se saca como palabra de unión.
    private static final Map<String, String> ABREVIATURAS = Map.ofEntries(
            Map.entry("ABD", "ABDOMINAL"),
            Map.entry("ACT", "ACTIVACION"),
            Map.entry("C", "CON"),
            Map.entry("CAB", "CABALLETE"),
            Map.entry("COLG", "COLGADO"),
            Map.entry("EXT", "EXTENSION"),
            Map.entry("FZA", "FUERZA"),
            Map.entry("ISO", "ISOMETRICO"),
            Map.entry("LANZ", "LANZAMIENTO"),
            Map.entry("LAT", "LATERAL"),
            Map.entry("MANC", "MANCUERNA"),
            Map.entry("POS", "POSICION"),
            Map.entry("POST", "POSTERIOR"),
            Map.entry("POT", "POTENCIA"),
            Map.entry("ROT", "ROTACION"));

    private static final Set<String> DE_UNION = Set.of("DE", "DEL", "CON", "AL", "EL", "LA", "LOS", "LAS");

    // Consonantes tras las que el plural es "-es" (ABDOMINALES, FLEXIONES).
    private static final String PLURAL_ES = "LNRDJ";

    private NombresEjercicio() {
    }

    static String normalizar(String nombre) {
        String sinTildes = Normalizer.normalize(nombre == null ? "" : nombre, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toUpperCase(Locale.ROOT);
        String conEspacios = sinTildes.replace("+", " + ").replaceAll("[^A-Z0-9+]+", " ").trim();

        List<String> palabras = new ArrayList<>();
        for (String palabra : conEspacios.split(" ")) {
            if (palabra.isEmpty()) {
                continue;
            }
            String completa = singular(ABREVIATURAS.getOrDefault(palabra, palabra));
            completa = ABREVIATURAS.getOrDefault(completa, completa);
            if (!DE_UNION.contains(completa)) {
                palabras.add(completa);
            }
        }
        return String.join(" ", palabras);
    }

    // De 0 a 100 entre dos nombres ya normalizados: lo más alto entre la
    // distancia de edición (errores de tipeo) y los trigramas en común (palabras
    // de más o en otro orden).
    static int similitud(String a, String b) {
        if (a.isEmpty() || b.isEmpty()) {
            return 0;
        }
        if (a.equals(b)) {
            return 100;
        }
        double edicion = 1.0 - (double) levenshtein(a, b) / Math.max(a.length(), b.length());
        return (int) Math.round(100 * Math.max(edicion, trigramas(a, b)));
    }

    private static String singular(String palabra) {
        if (palabra.length() <= 3 || !palabra.endsWith("S") || palabra.endsWith("SS")) {
            return palabra;
        }
        if (palabra.endsWith("ES") && PLURAL_ES.indexOf(palabra.charAt(palabra.length() - 3)) >= 0) {
            return palabra.substring(0, palabra.length() - 2);
        }
        return palabra.substring(0, palabra.length() - 1);
    }

    private static int levenshtein(String a, String b) {
        int[] anterior = new int[b.length() + 1];
        int[] actual = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            anterior[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            actual[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cambio = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                actual[j] = Math.min(Math.min(actual[j - 1] + 1, anterior[j] + 1), anterior[j - 1] + cambio);
            }
            int[] tmp = anterior;
            anterior = actual;
            actual = tmp;
        }
        return anterior[b.length()];
    }

    // Trigramas de cada palabra con dos espacios adelante y uno atrás, como
    // pg_trgm: los compartidos sobre todos los distintos.
    private static double trigramas(String a, String b) {
        Set<String> de = trigramasDe(a);
        Set<String> otros = trigramasDe(b);
        Set<String> todos = new HashSet<>(de);
        todos.addAll(otros);
        de.retainAll(otros);
        return todos.isEmpty() ? 0 : (double) de.size() / todos.size();
    }

    private static Set<String> trigramasDe(String texto) {
        Set<String> trigramas = new HashSet<>();
        for (String palabra : texto.split(" ")) {
            String conBordes = "  " + palabra + " ";
            for (int i = 0; i + 3 <= conBordes.length(); i++) {
                trigramas.add(conBordes.substring(i, i + 3));
            }
        }
        return trigramas;
    }
}
