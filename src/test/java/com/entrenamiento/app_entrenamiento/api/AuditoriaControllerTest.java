package com.entrenamiento.app_entrenamiento.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Entrenamiento;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.service.BloqueoService;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.jayway.jsonpath.JsonPath;

// Auditoría (decisiones 17 y 58): logins fallidos, bloqueos, desbloqueos,
// resets de contraseña y altas de RM quedan registrados con quién, qué, sobre
// quién y cuándo. GET /api/auditoria lo lee solo el ADMIN.
class AuditoriaControllerTest extends ApiTest {

    @Autowired
    UsuarioRepository usuarios;

    private Usuario admin;
    private Usuario entrenador;
    private Usuario jugador;
    private Instant inicio;

    @BeforeEach
    void preparar() {
        admin = usuarios.save(new Usuario("Admin", "admin-auditoria@test", "x", Rol.ADMIN, true));
        entrenador = datos.entrenador();
        jugador = datos.jugadorDe(entrenador);
        inicio = Instant.now();
    }

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"" + email + "\", \"password\": \"" + password + "\"}"));
    }

    private void loginFallido(Usuario usuario) throws Exception {
        login(usuario.getEmail(), "no-es-la-clave").andExpect(status().isUnauthorized());
    }

    private ResultActions auditoria(Usuario como) throws Exception {
        return mvc.perform(get("/api/auditoria").with(conCredenciales(como)));
    }

    // Eventos que el ADMIN lee sobre los usuarios de este test, en el orden de la respuesta.
    private List<Map<String, Object>> eventos(Usuario... afectados) throws Exception {
        String json = auditoria(admin)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Set<Integer> ids = new java.util.HashSet<>();
        for (Usuario afectado : afectados) {
            ids.add(afectado.getId());
        }
        List<Map<String, Object>> todos = JsonPath.read(json, "$");
        return todos.stream().filter(e -> ids.contains((Integer) e.get("afectadoId"))).toList();
    }

    private void assertEvento(Map<String, Object> evento, String tipo, Usuario actor, Usuario afectado) {
        assertThat(evento.get("tipo")).isEqualTo(tipo);
        assertThat(evento.get("actorId")).isEqualTo(actor == null ? null : actor.getId());
        assertThat(evento.get("afectadoId")).isEqualTo(afectado.getId());
        assertThat(Instant.parse((String) evento.get("fecha"))).isBetween(inicio, Instant.now());
    }

    // ---------- Eventos ----------

    @Test
    void unLoginFallidoQuedaSinActorYConElUsuarioAfectado() throws Exception {
        loginFallido(jugador);

        List<Map<String, Object>> eventos = eventos(jugador);
        assertThat(eventos).hasSize(1);
        assertEvento(eventos.get(0), "LOGIN_FALLIDO", null, jugador);
        assertThat(eventos.get(0).get("detalle")).isNull();
    }

    @Test
    void unLoginFallidoConUnEmailInexistenteNoSeAudita() throws Exception {
        String antes = auditoria(admin).andReturn().getResponse().getContentAsString();

        login("nadie-auditoria@test", "no-es-la-clave").andExpect(status().isUnauthorized());

        assertThat(auditoria(admin).andReturn().getResponse().getContentAsString()).isEqualTo(antes);
    }

    @Test
    void cincoFallosDejanCincoLoginsFallidosYUnBloqueoAutomatico() throws Exception {
        for (int i = 0; i < BloqueoService.INTENTOS_MAXIMOS; i++) {
            loginFallido(jugador);
        }

        List<Map<String, Object>> eventos = eventos(jugador);
        assertThat(eventos).hasSize(BloqueoService.INTENTOS_MAXIMOS + 1);
        assertEvento(eventos.get(0), "BLOQUEO_AUTOMATICO", null, jugador);
        for (Map<String, Object> evento : eventos.subList(1, eventos.size())) {
            assertEvento(evento, "LOGIN_FALLIDO", null, jugador);
        }
    }

    @Test
    void bloqueoManualDesbloqueoYResetQuedanConElAdminComoActor() throws Exception {
        mvc.perform(post("/api/usuarios/" + entrenador.getId() + "/bloquear").with(conCredenciales(admin)))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/usuarios/" + entrenador.getId() + "/desbloquear").with(conCredenciales(admin)))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/usuarios/" + jugador.getId() + "/reset-password").with(conCredenciales(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\": \"temporal-123\"}"))
                .andExpect(status().isNoContent());

        List<Map<String, Object>> eventos = eventos(entrenador, jugador);
        assertThat(eventos).hasSize(3);
        assertEvento(eventos.get(0), "RESET_PASSWORD", admin, jugador);
        assertEvento(eventos.get(1), "DESBLOQUEO", admin, entrenador);
        assertEvento(eventos.get(2), "BLOQUEO_MANUAL", admin, entrenador);
    }

    @Test
    void unaAccionRechazadaNoQuedaEnLaAuditoria() throws Exception {
        mvc.perform(post("/api/usuarios/" + jugador.getId() + "/bloquear").with(conCredenciales(entrenador)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/usuarios/" + jugador.getId() + "/reset-password").with(conCredenciales(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\": \"corta\"}"))
                .andExpect(status().isBadRequest());

        assertThat(eventos(jugador)).isEmpty();
    }

    @Test
    void lasAltasDeRMQuedanConElJugadorElEjercicioYElPeso() throws Exception {
        Ejercicio sentadilla = datos.ejercicio("P");
        Entrenamiento dia1 = datos.diaConEjercicios(jugador, 1, sentadilla);
        int idDelDia = dia1.getEjercicios().get(0).getId();
        mvc.perform(put("/api/jugadores/" + jugador.getId() + "/dias/1/ejercicios/" + idDelDia + "/configuracion")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"bloques\": [{\"modo\": \"REPETICIONES\", \"porcentaje\": 80, "
                        + "\"series\": [{\"repeticiones\": 5}, {\"repeticiones\": 5}]}]}")
                .with(conCredenciales(entrenador)))
                .andExpect(status().isOk());

        mvc.perform(post("/api/jugadores/" + jugador.getId() + "/rm")
                .with(conCredenciales(jugador))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ejercicioId\": " + sentadilla.getId() + ", \"peso\": 100}"))
                .andExpect(status().isCreated());
        // No supera el RM: no hay alta.
        mvc.perform(post("/api/jugadores/" + jugador.getId() + "/dias/1/resultados")
                .with(conCredenciales(jugador))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ejercicioDelDiaId\": " + idDelDia
                        + ", \"bloque\": 1, \"serie\": 1, \"peso\": 90, \"repeticiones\": 5}"))
                .andExpect(status().isCreated());
        // Lo supera: el RM sube y queda el alta.
        mvc.perform(post("/api/jugadores/" + jugador.getId() + "/dias/1/resultados")
                .with(conCredenciales(jugador))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ejercicioDelDiaId\": " + idDelDia
                        + ", \"bloque\": 1, \"serie\": 2, \"peso\": 110, \"repeticiones\": 3}"))
                .andExpect(status().isCreated());

        List<Map<String, Object>> eventos = eventos(jugador);
        assertThat(eventos).hasSize(2);
        assertEvento(eventos.get(0), "ALTA_RM", jugador, jugador);
        assertThat(eventos.get(0).get("detalle"))
                .isEqualTo("Ejercicio " + sentadilla.getId() + ", 110.0 kg (resultado)");
        assertEvento(eventos.get(1), "ALTA_RM", jugador, jugador);
        assertThat(eventos.get(1).get("detalle"))
                .isEqualTo("Ejercicio " + sentadilla.getId() + ", 100.0 kg (carga)");
    }

    // ---------- Lectura ----------

    @Test
    void elAdminLeeLosEventosDelMasNuevoAlMasViejo() throws Exception {
        loginFallido(jugador);
        mvc.perform(post("/api/usuarios/" + jugador.getId() + "/bloquear").with(conCredenciales(admin)))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/usuarios/" + jugador.getId() + "/desbloquear").with(conCredenciales(admin)))
                .andExpect(status().isNoContent());

        List<Map<String, Object>> eventos = eventos(jugador);
        assertThat(eventos).extracting(e -> e.get("tipo"))
                .containsExactly("DESBLOQUEO", "BLOQUEO_MANUAL", "LOGIN_FALLIDO");
        assertThat(eventos).extracting(e -> Instant.parse((String) e.get("fecha")))
                .isSortedAccordingTo(java.util.Comparator.reverseOrder());
        assertThat(eventos).extracting(e -> (Integer) e.get("id"))
                .isSortedAccordingTo(java.util.Comparator.reverseOrder());
    }

    @Test
    void entrenadorYJugadorReciben403() throws Exception {
        auditoria(entrenador)
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        auditoria(jugador).andExpect(status().isForbidden());
    }

    @Test
    void sinTokenDa401() throws Exception {
        mvc.perform(get("/api/auditoria")).andExpect(status().isUnauthorized());
    }
}
