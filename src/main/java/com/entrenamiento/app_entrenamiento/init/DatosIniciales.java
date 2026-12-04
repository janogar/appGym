package com.entrenamiento.app_entrenamiento.init;

import com.entrenamiento.app_entrenamiento.model.*;
import com.entrenamiento.app_entrenamiento.repository.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.util.*;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.core.annotation.Order;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

// Carga inicial de ejercicios
@Component
@Order(1)
public class DatosIniciales implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DatosIniciales.class);

    private static final String ARCHIVO = "ejercicios.csv";

    private final EjercicioRepository ejercicioRepository;

    public DatosIniciales(
            EjercicioRepository ejercicioRepository) {

        this.ejercicioRepository = ejercicioRepository;
    }

    // Todo o nada (T68): si una fila falla, no se carga ningún ejercicio y el
    // error queda en el log; el arranque sigue.
    @Override
    @Transactional
    public void run(String... args) {

        if (ejercicioRepository.count() > 3) {
            return;
        }

        try (InputStream archivo = getClass()
                .getClassLoader()
                .getResourceAsStream(ARCHIVO)) {

            if (archivo == null) {
                log.warn("No se encontró ejercicios.csv");
                return;
            }

            List<Ejercicio> ejercicios = leer(new InputStreamReader(archivo, StandardCharsets.UTF_8));

            // Dos pasadas para que las referencias entre ejercicios recién creados
            // tengan ID antes de persistir rmBase y rmEstimadoDe.
            record Referencias(Ejercicio ejercicio, Ejercicio rmBase, Ejercicio rmEstimadoDe, Double porcentaje) {
            }
            List<Referencias> referencias = new ArrayList<>();
            for (Ejercicio e : ejercicios) {
                if (e.getRmBase() != null || e.getRmEstimadoDe() != null) {
                    referencias.add(new Referencias(e, e.getRmBase(), e.getRmEstimadoDe(), e.getRmEstimadoPorcentaje()));
                    e.setRmBase(null);
                    e.setRmEstimadoDe(null);
                    e.setRmEstimadoPorcentaje(null);
                }
            }

            ejercicioRepository.saveAll(ejercicios);
            if (!referencias.isEmpty()) {
                ejercicioRepository.flush();
                for (Referencias ref : referencias) {
                    ref.ejercicio().setRmBase(ref.rmBase());
                    ref.ejercicio().setRmEstimadoDe(ref.rmEstimadoDe());
                    ref.ejercicio().setRmEstimadoPorcentaje(ref.porcentaje());
                }
                ejercicioRepository.saveAll(ejercicios);
            }

            log.info("Ejercicios importados: {}", ejercicios.size());

        } catch (Exception e) {

            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            log.error("Error al importar ejercicios; no se cargó ninguno", e);
        }
    }

    // Filas del CSV (sin el encabezado) como ejercicios sin guardar.
    public static List<Ejercicio> leer(Reader entrada) throws IOException {

        List<List<String>> filas = LectorCsv.leer(entrada);

        List<Ejercicio> ejercicios = new ArrayList<>();
        Map<String, Ejercicio> porNombre = new HashMap<>();
        record Pendiente(Ejercicio ejercicio, String rmBase, String rmEstimadoDe, String porcentaje) {
        }
        List<Pendiente> pendientes = new ArrayList<>();

        for (List<String> datos : filas.subList(Math.min(1, filas.size()), filas.size())) {

            if (datos.size() < 2) {
                continue;
            }

            String nombre = datos.get(0).trim();

            String tipo = datos.get(1).trim();

            if (nombre.isEmpty()) {
                continue;
            }

            Ejercicio ejercicio = new Ejercicio(
                    nombre,
                    tipo);

            if (datos.size() >= 3) {

                String video = datos.get(2).trim();

                if (!video.isEmpty()) {
                    ejercicio.setVideo(video);
                }
            }

            String rmBase = columna(datos, 3);
            String rmEstimadoDe = columna(datos, 4);
            String porcentaje = columna(datos, 5);
            if (!rmBase.isEmpty() || !rmEstimadoDe.isEmpty() || !porcentaje.isEmpty()) {
                pendientes.add(new Pendiente(ejercicio, rmBase, rmEstimadoDe, porcentaje));
            }

            ejercicios.add(ejercicio);
            porNombre.put(nombre, ejercicio);
        }

        for (Pendiente p : pendientes) {
            if (!p.rmBase().isEmpty()) {
                Ejercicio base = porNombre.get(p.rmBase());
                if (base == null || base == p.ejercicio()) {
                    throw new IllegalArgumentException(
                            "rm_base inválido para " + p.ejercicio().getNombre() + ": " + p.rmBase());
                }
                p.ejercicio().setRmBase(base);
            }
            if (p.rmEstimadoDe().isEmpty() != p.porcentaje().isEmpty()) {
                throw new IllegalArgumentException(
                        "rm_estimado incompleto para " + p.ejercicio().getNombre());
            }
            if (!p.rmEstimadoDe().isEmpty()) {
                Ejercicio origen = porNombre.get(p.rmEstimadoDe());
                if (origen == null || origen == p.ejercicio()) {
                    throw new IllegalArgumentException(
                            "rm_estimado_de inválido para " + p.ejercicio().getNombre() + ": " + p.rmEstimadoDe());
                }
                double pct = Double.parseDouble(p.porcentaje());
                if (Double.isNaN(pct) || Double.isInfinite(pct) || pct <= 0 || pct > 200) {
                    throw new IllegalArgumentException(
                            "rm_estimado_porcentaje fuera de rango para " + p.ejercicio().getNombre() + ": " + pct);
                }
                p.ejercicio().setRmEstimadoDe(origen);
                p.ejercicio().setRmEstimadoPorcentaje(pct);
            }
        }

        return ejercicios;
    }

    private static String columna(List<String> datos, int indice) {
        return indice < datos.size() ? datos.get(indice).trim() : "";
    }
}
