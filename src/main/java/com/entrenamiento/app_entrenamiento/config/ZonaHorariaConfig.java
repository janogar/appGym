package com.entrenamiento.app_entrenamiento.config;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// Reloj de la aplicación (decisión 5): las fechas de "hoy" (LocalDate.now(clock))
// salen de la zona de app.zona-horaria, no de la del servidor. Con una zona
// inválida la aplicación no arranca.
@Configuration
public class ZonaHorariaConfig {

    @Bean
    public Clock clock(@Value("${app.zona-horaria}") String zonaHoraria) {
        try {
            return Clock.system(ZoneId.of(zonaHoraria));
        } catch (DateTimeException e) {
            throw new IllegalStateException("ZONA_HORARIA inválida: '" + zonaHoraria
                    + "'. Usar un identificador IANA, por ejemplo America/Argentina/Buenos_Aires", e);
        }
    }
}
