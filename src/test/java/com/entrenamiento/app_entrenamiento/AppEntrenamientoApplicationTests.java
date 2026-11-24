package com.entrenamiento.app_entrenamiento;

import org.springframework.context.annotation.Import;
import com.entrenamiento.app_entrenamiento.support.PostgresTestcontainersConfig;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class AppEntrenamientoApplicationTests {

    @Test
    void contextLoads() {
    }
}