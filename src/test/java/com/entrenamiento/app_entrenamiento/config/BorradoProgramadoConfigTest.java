package com.entrenamiento.app_entrenamiento.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.io.InputStream;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.scheduling.config.CronTask;
import org.springframework.scheduling.config.ScheduledTask;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.scheduling.support.SimpleTriggerContext;

import com.entrenamiento.app_entrenamiento.service.BorradoProgramadoService;
import com.entrenamiento.app_entrenamiento.support.ApiTest;

// Cron del borrado programado (decisión 84): por defecto a las 04:00 de
// app.zona-horaria, configurable con app.borrado.cron y apagado en los tests.
class BorradoProgramadoConfigTest extends ApiTest {

    private final ApplicationContextRunner contexto = new ApplicationContextRunner()
            .withUserConfiguration(BorradoProgramadoConfig.class)
            .withBean(BorradoProgramadoService.class, () -> mock(BorradoProgramadoService.class))
            .withPropertyValues("app.zona-horaria=America/Argentina/Buenos_Aires");

    @Autowired
    private List<ScheduledTaskHolder> tareas;

    private static List<CronTask> crons(ScheduledTaskHolder holder) {
        return holder.getScheduledTasks().stream()
                .map(ScheduledTask::getTask)
                .filter(CronTask.class::isInstance)
                .map(CronTask.class::cast)
                .toList();
    }

    // Próxima corrida después del instante, según el trigger de la tarea.
    private static Instant proxima(CronTask tarea, Instant desde) {
        return tarea.getTrigger().nextExecution(new SimpleTriggerContext(Clock.fixed(desde, ZoneOffset.UTC)));
    }

    @Test
    void elValorPorDefectoEsTodosLosDiasALas4() throws Exception {
        Properties propiedades = new Properties();
        try (InputStream entrada = getClass().getResourceAsStream("/application.properties")) {
            propiedades.load(entrada);
        }
        assertThat(propiedades.getProperty("app.borrado.cron")).isEqualTo("${BORRADO_CRON:0 0 4 * * *}");
    }

    @Test
    void enLosTestsElCronEstaApagado() {
        assertThat(tareas).allSatisfy(holder -> assertThat(crons(holder)).isEmpty());
    }

    @Test
    void corrALas4DeLaZonaConfiguradaYLlamaAlService() {
        contexto.withPropertyValues("app.borrado.cron=0 0 4 * * *").run(ctx -> {
            List<CronTask> tareasCron = crons(ctx.getBean(ScheduledTaskHolder.class));
            assertThat(tareasCron).singleElement()
                    .satisfies(tarea -> assertThat(tarea.getExpression()).isEqualTo("0 0 4 * * *"));
            // 04:00 en Buenos Aires son las 07:00 UTC.
            assertThat(proxima(tareasCron.get(0), Instant.parse("2026-11-28T10:00:00Z")))
                    .isEqualTo(Instant.parse("2026-11-29T07:00:00Z"));

            ctx.getBean(BorradoProgramadoConfig.class).borrar();
            verify(ctx.getBean(BorradoProgramadoService.class)).ejecutar();
        });
    }

    @Test
    void conGuionNoSeProgramaNada() {
        contexto.withPropertyValues("app.borrado.cron=-")
                .run(ctx -> assertThat(crons(ctx.getBean(ScheduledTaskHolder.class))).isEmpty());
    }
}
