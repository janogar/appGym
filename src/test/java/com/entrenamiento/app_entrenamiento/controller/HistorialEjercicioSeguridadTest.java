package com.entrenamiento.app_entrenamiento.controller;

import org.springframework.context.annotation.Import;
import com.entrenamiento.app_entrenamiento.support.PostgresTestcontainersConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.RegistroRM;
import com.entrenamiento.app_entrenamiento.model.ResultadoSerie;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSerieRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;

/**
 * H-01: el PF solo puede ver historial/RM del alumno seleccionado
 * (que debe ser suyo); el alumno sigue viendo lo suyo.
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
@AutoConfigureMockMvc
class HistorialEjercicioSeguridadTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired EjercicioRepository ejercicios;
    @Autowired RegistroRMRepository rms;
    @Autowired ResultadoSerieRepository resultados;

    Usuario pfA, pfB, a1, a2, b1;
    Ejercicio x;

    @BeforeEach
    void datos() {
        pfA = usuario("pfa@test", Rol.ENTRENADOR, null);
        pfB = usuario("pfb@test", Rol.ENTRENADOR, null);
        a1 = usuario("a1@test", Rol.JUGADOR, pfA);
        a2 = usuario("a2@test", Rol.JUGADOR, pfA);
        b1 = usuario("b1@test", Rol.JUGADOR, pfB);
        x = ejercicios.save(new Ejercicio("Sentadilla-test", "P"));

        rm(a1, 100, LocalDate.of(2026, 1, 10));
        rm(a2, 120, LocalDate.of(2026, 1, 11));
        rm(b1, 150, LocalDate.of(2026, 1, 12));
        serie(a1, 80, 5);
        serie(a2, 90, 4);
        serie(b1, 120, 3);
    }

    @AfterEach
    void limpiar() {
        resultados.deleteAll(resultados.findAll().stream().filter(r -> r.getEjercicio().getId() == x.getId()).toList());
        for (Usuario u : List.of(a1, a2, b1)) {
            rms.deleteAll(rms.findByJugadorId(u.getId()));
        }
        ejercicios.deleteById(x.getId());
        usuarios.deleteAll(List.of(a1, a2, b1));
        usuarios.deleteAll(List.of(pfA, pfB));
    }

    // ---------- PF ----------

    @Test
    void pfConAlumnoSeleccionadoSoloVeHistorialDeEseAlumno() throws Exception {
        mvc.perform(get("/ejercicios/{id}/historial", x.getId())
                .with(user("pfa@test").roles("ENTRENADOR"))
                .sessionAttr("jugadorSeleccionadoId", a1.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("historial-ejercicio"))
                .andExpect(model().attribute("cantidadSeries", 1))
                .andExpect(model().attribute("pesoMaximo", 80.0))
                .andExpect(model().attribute("volumenTotal", 400.0))
                .andExpect(model().attribute("resultados", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(model().attribute("registrosRM", org.hamcrest.Matchers.hasSize(1)));
    }

    @Test
    void pfSinAlumnoSeleccionadoNoRecibeHistorialGlobal() throws Exception {
        mvc.perform(get("/ejercicios/{id}/historial", x.getId())
                .with(user("pfa@test").roles("ENTRENADOR")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/jugadores"));
    }

    @Test
    void pfSinAlumnoSeleccionadoNoRecibeRmGlobal() throws Exception {
        mvc.perform(get("/ejercicios/{id}/rm", x.getId())
                .with(user("pfa@test").roles("ENTRENADOR")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/jugadores"));
    }

    @Test
    void pfConAlumnoSeleccionadoVeSoloSuRm() throws Exception {
        mvc.perform(get("/ejercicios/{id}/rm", x.getId())
                .with(user("pfa@test").roles("ENTRENADOR"))
                .sessionAttr("jugadorSeleccionadoId", a1.getId()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("rm", 100.0));
    }

    @Test
    void pfNoMezclaSusPropiosAlumnos() throws Exception {
        mvc.perform(get("/ejercicios/{id}/rm", x.getId())
                .with(user("pfa@test").roles("ENTRENADOR"))
                .sessionAttr("jugadorSeleccionadoId", a2.getId()))
                .andExpect(model().attribute("rm", 120.0));
        mvc.perform(get("/ejercicios/{id}/historial", x.getId())
                .with(user("pfa@test").roles("ENTRENADOR"))
                .sessionAttr("jugadorSeleccionadoId", a2.getId()))
                .andExpect(model().attribute("pesoMaximo", 90.0))
                .andExpect(model().attribute("volumenTotal", 360.0));
    }

    @Test
    void pfNoPuedeSeleccionarAlumnoDeOtroPf() throws Exception {
        mvc.perform(get("/ejercicios/{id}/historial", x.getId())
                .with(user("pfa@test").roles("ENTRENADOR"))
                .sessionAttr("jugadorSeleccionadoId", b1.getId()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/jugadores"));
        mvc.perform(get("/ejercicios/{id}/rm", x.getId())
                .with(user("pfa@test").roles("ENTRENADOR"))
                .sessionAttr("jugadorSeleccionadoId", b1.getId()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/jugadores"));
    }

    @Test
    void pfNoAccedeAEstadisticasNiRmDeAlumnoAjeno() throws Exception {
        mvc.perform(get("/jugadores/{id}/estadisticas", b1.getId())
                .with(user("pfa@test").roles("ENTRENADOR")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/jugadores/{id}/rm", b1.getId())
                .with(user("pfa@test").roles("ENTRENADOR")))
                .andExpect(status().isForbidden());
    }

    // ---------- Alumno ----------

    @Test
    void alumnoConservaAccesoASuHistorialYRm() throws Exception {
        mvc.perform(get("/ejercicios/{id}/historial", x.getId())
                .with(user("a1@test").roles("JUGADOR")))
                .andExpect(status().isOk())
                .andExpect(model().attribute("cantidadSeries", 1))
                .andExpect(model().attribute("pesoMaximo", 80.0))
                .andExpect(model().attribute("volumenTotal", 400.0));
        mvc.perform(get("/ejercicios/{id}/rm", x.getId())
                .with(user("a1@test").roles("JUGADOR")))
                .andExpect(status().isOk())
                .andExpect(model().attribute("rm", 100.0));
    }

    @Test
    void alumnoIgnoraAlumnoSeleccionadoEnSesion() throws Exception {
        mvc.perform(get("/ejercicios/{id}/rm", x.getId())
                .with(user("a1@test").roles("JUGADOR"))
                .sessionAttr("jugadorSeleccionadoId", b1.getId()))
                .andExpect(model().attribute("rm", 100.0));
    }

    @Test
    void sinAutenticarRedirigeALogin() throws Exception {
        MvcResult r = mvc.perform(get("/ejercicios/{id}/historial", x.getId()))
                .andExpect(status().is3xxRedirection()).andReturn();
        assertThat(r.getResponse().getRedirectedUrl()).endsWith("/login");
    }

    // ---------- helpers ----------

    private Usuario usuario(String email, Rol rol, Usuario entrenador) {
        Usuario u = new Usuario(email, email, "x", rol, true);
        u.setEntrenador(entrenador);
        return usuarios.save(u);
    }

    private void rm(Usuario j, double peso, LocalDate fecha) {
        RegistroRM r = new RegistroRM(x, peso, fecha);
        r.setJugador(j);
        rms.save(r);
    }

    private void serie(Usuario j, double peso, int reps) {
        ResultadoSerie s = new ResultadoSerie(x, 1, LocalDate.of(2026, 1, 13), 1, 1, peso, reps, 0, 0);
        s.setJugador(j);
        resultados.save(s);
    }
}
