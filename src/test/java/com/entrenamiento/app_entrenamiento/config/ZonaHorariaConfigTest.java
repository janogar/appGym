package com.entrenamiento.app_entrenamiento.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import com.entrenamiento.app_entrenamiento.support.ApiTest;

// El bean Clock toma la zona de app.zona-horaria (decisión 5, T24).
class ZonaHorariaConfigTest extends ApiTest {

    private final ApplicationContextRunner contexto = new ApplicationContextRunner()
            .withUserConfiguration(ZonaHorariaConfig.class);

    @Autowired
    private Clock clock;

    @Test
    void laAplicacionUsaPorDefectoLaZonaDeArgentina() {
        assertThat(clock.getZone()).isEqualTo(ZoneId.of("America/Argentina/Buenos_Aires"));
    }

    @Test
    void elRelojTomaLaZonaDeLaPropiedad() {
        contexto.withPropertyValues("app.zona-horaria=Asia/Tokyo")
                .run(ctx -> assertThat(ctx.getBean(Clock.class).getZone()).isEqualTo(ZoneId.of("Asia/Tokyo")));
    }

    @Test
    void conUnaZonaInvalidaNoArranca() {
        contexto.withPropertyValues("app.zona-horaria=Marte/Olympus")
                .run(ctx -> assertThat(ctx).hasFailed()
                        .getFailure().rootCause().hasMessageContaining("Marte/Olympus"));
    }
}
