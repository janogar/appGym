package com.entrenamiento.app_entrenamiento.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Entrenamiento;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.EntrenamientoRepository;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSerieRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.support.ApiTest;

// El ADMIN lee los datos de cualquier jugador sin verificar propiedad, pero no
// edita el plan ni carga resultados o RM (decisión 13).
class AdminAccesoControllerTest extends ApiTest {

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    EntrenamientoRepository entrenamientos;

    @Autowired
    ResultadoSerieRepository resultados;

    @Autowired
    RegistroRMRepository registrosRM;

    private Usuario admin;
    private Usuario jugador;
    private Ejercicio sentadilla;
    private Entrenamiento dia1;

    @BeforeEach
    void preparar() {
        admin = usuarios.save(new Usuario("Admin", "admin-acceso@test", "x", Rol.ADMIN, true));
        jugador = datos.jugadorDe(datos.entrenador());
        sentadilla = datos.ejercicio("P");
        dia1 = datos.diaConEjercicios(jugador, 1, sentadilla);
    }

    private String base() {
        return "/api/jugadores/" + jugador.getId();
    }

    @Test
    void elAdminLeeElPlanElRMLosResultadosYElProgresoDeCualquierJugador() throws Exception {
        List<String> rutas = List.of(
                base(),
                base() + "/dias",
                base() + "/dias/1",
                base() + "/rm",
                base() + "/resultados",
                base() + "/estadisticas",
                base() + "/dias/1/resumen",
                base() + "/ejercicios/" + sentadilla.getId() + "/historial");

        for (String ruta : rutas) {
            mvc.perform(get(ruta).with(conCredenciales(admin)))
                    .andExpect(status().isOk());
        }
        mvc.perform(get(base()).with(conCredenciales(admin)))
                .andExpect(jsonPath("$.id").value(jugador.getId()));
    }

    @Test
    void elAdminRecibe404ConUnJugadorInexistente() throws Exception {
        mvc.perform(get("/api/jugadores/999999/dias").with(conCredenciales(admin)))
                .andExpect(status().isNotFound());
    }

    @Test
    void elAdminNoEditaElPlan() throws Exception {
        mvc.perform(patch(base() + "/dias/1").with(conCredenciales(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\": \"Del admin\"}"))
                .andExpect(status().isForbidden());

        assertThat(entrenamientos.findById(dia1.getId()).orElseThrow().getNombre()).isEqualTo("Día 1");
    }

    @Test
    void elAdminNoCargaResultados() throws Exception {
        int idDelDia = dia1.getEjercicios().get(0).getId();
        long antes = resultados.count();

        mvc.perform(post(base() + "/dias/1/resultados").with(conCredenciales(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ejercicioDelDiaId\": " + idDelDia
                        + ", \"bloque\": 1, \"serie\": 1, \"peso\": 80, \"repeticiones\": 5}"))
                .andExpect(status().isForbidden());

        assertThat(resultados.count()).isEqualTo(antes);
    }

    @Test
    void elAdminNoCargaRM() throws Exception {
        long antes = registrosRM.count();

        mvc.perform(post(base() + "/rm").with(conCredenciales(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ejercicioId\": " + sentadilla.getId() + ", \"peso\": 100}"))
                .andExpect(status().isForbidden());

        assertThat(registrosRM.count()).isEqualTo(antes);
    }
}
