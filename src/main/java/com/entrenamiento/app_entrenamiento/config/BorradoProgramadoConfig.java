package com.entrenamiento.app_entrenamiento.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import com.entrenamiento.app_entrenamiento.service.BorradoProgramadoService;

// Borrado programado (decisión 84): corre según app.borrado.cron (por defecto
// todos los días a las 04:00) en la zona de app.zona-horaria. Con "-" queda
// apagado, como en los tests.
@Configuration
@EnableScheduling
public class BorradoProgramadoConfig {

    private final BorradoProgramadoService borradoProgramadoService;

    public BorradoProgramadoConfig(BorradoProgramadoService borradoProgramadoService) {
        this.borradoProgramadoService = borradoProgramadoService;
    }

    @Scheduled(cron = "${app.borrado.cron}", zone = "${app.zona-horaria}")
    public void borrar() {
        borradoProgramadoService.ejecutar();
    }
}
