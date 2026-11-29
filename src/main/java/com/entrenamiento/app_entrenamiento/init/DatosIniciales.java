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
import java.util.List;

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

            ejercicioRepository.saveAll(ejercicios);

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

            ejercicios.add(ejercicio);
        }

        return ejercicios;
    }
}
