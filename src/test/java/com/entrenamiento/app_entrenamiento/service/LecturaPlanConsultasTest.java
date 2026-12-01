package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.entrenamiento.app_entrenamiento.dto.PlanAsignadoResponse;
import com.entrenamiento.app_entrenamiento.dto.PlantillaResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.Plantilla;
import com.entrenamiento.app_entrenamiento.model.PlantillaDia;
import com.entrenamiento.app_entrenamiento.model.PlantillaEjercicio;
import com.entrenamiento.app_entrenamiento.model.PlantillaSemana;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoCarga;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository;
import com.entrenamiento.app_entrenamiento.repository.PlantillaRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.support.ApiTest;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

// T92: leer una plantilla o un plan asignado grande (4 × 4 × 6 × 4) en lote
// para evitar el N+1 en cada cambio del editor.
class LecturaPlanConsultasTest extends ApiTest {

    @Autowired PlantillaRepository plantillas;
    @Autowired PlanAsignadoRepository planes;
    @Autowired PlantillaService plantillaService;
    @Autowired PlanAsignadoService planAsignadoService;
    @Autowired EntityManager em;
    @Autowired EntityManagerFactory emf;

    @Test
    void leerPlantillaGrandeHacePocasConsultas() {
        Usuario entrenador = datos.entrenador();
        Plantilla plantilla = crearPlantillaGrande(entrenador);
        em.flush();
        em.clear();

        PlantillaResponse[] respuesta = new PlantillaResponse[1];
        long consultas = medirConsultas(() -> respuesta[0] = plantillaService.obtener(
                new UsuarioAutenticado(entrenador.getId(), Rol.ENTRENADOR),
                plantilla.getId()));

        assertThat(respuesta[0].semanas()).hasSize(4);
        assertThat(respuesta[0].semanas().stream().mapToLong(s -> s.dias().size()).sum()).isEqualTo(16);
        assertThat(respuesta[0].semanas().stream()
                .flatMap(s -> s.dias().stream())
                .mapToLong(d -> d.ejercicios().size())
                .sum()).isEqualTo(96);
        assertThat(respuesta[0].semanas().stream()
                .flatMap(s -> s.dias().stream())
                .flatMap(d -> d.ejercicios().stream())
                .mapToLong(e -> e.series().size())
                .sum()).isEqualTo(384);

        assertThat(consultas).isPositive().isLessThanOrEqualTo(15);
    }

    @Test
    void leerPlanAsignadoGrandeHacePocasConsultas() {
        Usuario entrenador = datos.entrenador();
        Usuario jugador = datos.jugadorDe(entrenador);
        Plantilla plantilla = crearPlantillaGrande(entrenador);
        PlanAsignado plan = planes.save(
                PlanAsignado.desde(plantilla, jugador, LocalDate.of(2026, 12, 7), Instant.now()));
        em.flush();
        em.clear();

        PlanAsignadoResponse[] respuesta = new PlanAsignadoResponse[1];
        long consultas = medirConsultas(() -> respuesta[0] = planAsignadoService.obtener(
                new UsuarioAutenticado(entrenador.getId(), Rol.ENTRENADOR),
                jugador.getId(),
                plan.getId()));

        assertThat(respuesta[0].semanas()).hasSize(4);
        assertThat(respuesta[0].semanas().stream().mapToLong(s -> s.dias().size()).sum()).isEqualTo(16);
        assertThat(respuesta[0].semanas().stream()
                .flatMap(s -> s.dias().stream())
                .mapToLong(d -> d.ejercicios().size())
                .sum()).isEqualTo(96);
        assertThat(respuesta[0].semanas().stream()
                .flatMap(s -> s.dias().stream())
                .flatMap(d -> d.ejercicios().stream())
                .mapToLong(e -> e.series().size())
                .sum()).isEqualTo(384);

        assertThat(consultas).isPositive().isLessThanOrEqualTo(20);
    }

    private Plantilla crearPlantillaGrande(Usuario entrenador) {
        List<Ejercicio> ejercicios = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            ejercicios.add(datos.ejercicio("P"));
        }
        Plantilla plantilla = new Plantilla(entrenador, "Plantilla grande", Instant.now());
        for (int s = 1; s <= 4; s++) {
            PlantillaSemana semana = plantilla.agregarSemana(s);
            for (int d = 1; d <= 4; d++) {
                PlantillaDia dia = semana.agregarDia(d, "Día " + d);
                for (int e = 1; e <= 6; e++) {
                    Ejercicio ejercicio = ejercicios.get(e - 1);
                    PlantillaEjercicio delDia = dia.agregarEjercicio(ejercicio, e, null);
                    for (int sr = 1; sr <= 4; sr++) {
                        delDia.agregarSerie(
                                sr,
                                TipoCarga.PORCENTAJE_RM,
                                5,
                                null,
                                null,
                                75.0,
                                null,
                                ejercicio);
                    }
                }
            }
        }
        return plantillas.save(plantilla);
    }

    private long medirConsultas(Runnable accion) {
        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
        boolean previo = stats.isStatisticsEnabled();
        try {
            stats.setStatisticsEnabled(true);
            stats.clear();
            accion.run();
            return stats.getPrepareStatementCount();
        } finally {
            stats.setStatisticsEnabled(previo);
        }
    }
}
