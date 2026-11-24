package com.entrenamiento.app_entrenamiento.init;

import com.entrenamiento.app_entrenamiento.model.*;
import com.entrenamiento.app_entrenamiento.repository.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.controller.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.util.*;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.core.annotation.Order;

// Carga inicial de ejercicios
@Component
@Order(1)
public class DatosIniciales implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DatosIniciales.class);

    private final EjercicioRepository ejercicioRepository;

    public DatosIniciales(
            EjercicioRepository ejercicioRepository) {

        this.ejercicioRepository = ejercicioRepository;
    }

    @Override
    public void run(String... args) {

        if (ejercicioRepository.count() > 3) {
            return;
        }

        try {

            InputStream archivo = getClass()
                    .getClassLoader()
                    .getResourceAsStream(
                            "ejercicios.csv");

            if (archivo == null) {
                log.warn("No se encontró ejercicios.csv");
                return;
            }

            BufferedReader lector = new BufferedReader(
                    new InputStreamReader(
                            archivo,
                            StandardCharsets.UTF_8));

            String linea;

            lector.readLine();

            while ((linea = lector.readLine()) != null) {

                String[] datos = linea.split(",", -1);

                if (datos.length < 2) {
                    continue;
                }

                String nombre = datos[0].trim();

                String tipo = datos[1].trim();

                if (nombre.isEmpty()) {
                    continue;
                }

                Ejercicio ejercicio = new Ejercicio(
                        nombre,
                        tipo);

                if (datos.length >= 3) {

                    String video = datos[2].trim();

                    if (!video.isEmpty()) {
                        ejercicio.setVideo(video);
                    }
                }

                ejercicioRepository.save(
                        ejercicio);
            }

            lector.close();

            log.info("Ejercicios importados: {}", ejercicioRepository.count());

        } catch (Exception e) {

            log.error("Error al importar ejercicios", e);
        }
    }
}