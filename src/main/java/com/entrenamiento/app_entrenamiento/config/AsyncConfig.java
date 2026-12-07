package com.entrenamiento.app_entrenamiento.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

// Envío de avisos push en otro hilo, después del commit (T144, decisión 159).
@Configuration
@EnableAsync
public class AsyncConfig {
}
