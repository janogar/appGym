package com.entrenamiento.app_entrenamiento.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.service.BloqueoService;
import com.entrenamiento.app_entrenamiento.service.BorradoProgramadoService;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManager;

// Auditoría (decisiones 17, 58, 79, 80 y 81): logins fallidos, bloqueos,
// desbloqueos, resets de contraseña, altas, ediciones y borrados de RM y
// borrados, desactivaciones, reactivaciones y unificaciones de ejercicios
// quedan registrados con quién, qué, sobre quién y cuándo (los de una cuenta
// borrada, anonimizados: decisión 84). GET /api/auditoria lo lee solo el ADMIN.
class AuditoriaControllerTest extends ApiTest {

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    EntityManager em;

    @Autowired
    Clock clock;

    @Autowired
    BorradoProgramadoService borradoProgramado;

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

    // Plan de una semana que empieza hoy, con un día y un ejercicio con una
    // serie de kilos fijos por cada cantidad de repeticiones. Devuelve su id.
    private int asignarPlanDeHoy(Ejercicio ejercicio, int... repeticiones) throws Exception {
        List<String> series = new java.util.ArrayList<>();
        for (int r : repeticiones) {
            series.add("{\"tipoCarga\": \"KILOS_FIJOS\", \"kilos\": 100, \"repeticiones\": " + r + "}");
        }
        String plantilla = mvc.perform(post("/api/plantillas").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Fuerza\", \"semanas\": [{\"dias\": [{\"numero\": 1, "
                                + "\"ejercicios\": [{\"ejercicioId\": " + ejercicio.getId()
                                + ", \"series\": [" + String.join(", ", series) + "]}]}]}]}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int plantillaId = JsonPath.read(plantilla, "$.id");
        String asignados = mvc.perform(post("/api/plantillas/" + plantillaId + "/asignaciones")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jugadorIds\": [" + jugador.getId() + "], \"fechaInicio\": \""
                                + LocalDate.now(clock) + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        bajarALaBase();
        return JsonPath.read(asignados, "$[0].id");
    }

    private void registrarResultado(int plan, int serie, double peso, int repeticiones) throws Exception {
        mvc.perform(post("/api/jugadores/" + jugador.getId() + "/planes/" + plan + "/series/" + serie + "/resultado")
                .with(conCredenciales(jugador))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"peso\": " + peso + ", \"repeticiones\": " + repeticiones + "}"))
                .andExpect(status().isCreated());
    }

    // Escribe en la base y comprueba los UNIQUE diferidos (el test nunca
    // confirma su transacción); lo que se lee después sale de la base.
    private void bajarALaBase() {
        em.flush();
        em.createNativeQuery("SET CONSTRAINTS ALL IMMEDIATE").executeUpdate();
        em.createNativeQuery("SET CONSTRAINTS ALL DEFERRED").executeUpdate();
        em.clear();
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

    // Alta por carga y alta por un resultado de 1 repetición sobre el plan
    // asignado (decisiones 68 y 75). Un resultado que no supera el RM y uno de
    // más repeticiones no dejan alta.
    @Test
    void lasAltasDeRMQuedanConElJugadorElEjercicioYElPeso() throws Exception {
        Ejercicio sentadilla = datos.ejercicio("P");
        int plan = asignarPlanDeHoy(sentadilla, 1, 8, 1);
        String json = mvc.perform(get("/api/jugadores/" + jugador.getId() + "/planes/" + plan)
                        .with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Integer> series = JsonPath.read(json, "$.semanas[0].dias[0].ejercicios[0].series[*].id");

        mvc.perform(post("/api/jugadores/" + jugador.getId() + "/rm")
                .with(conCredenciales(jugador))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ejercicioId\": " + sentadilla.getId() + ", \"peso\": 100}"))
                .andExpect(status().isCreated());
        // No supera el RM: no hay alta.
        registrarResultado(plan, series.get(0), 90, 1);
        // Lo supera, pero con más de 1 repetición: no hay alta.
        registrarResultado(plan, series.get(1), 120, 8);
        // Lo supera con 1 repetición: el RM sube y queda el alta.
        registrarResultado(plan, series.get(2), 110, 1);

        List<Map<String, Object>> eventos = eventos(jugador);
        assertThat(eventos).hasSize(2);
        assertEvento(eventos.get(0), "ALTA_RM", jugador, jugador);
        assertThat(eventos.get(0).get("detalle"))
                .isEqualTo("Ejercicio " + sentadilla.getId() + ", 110.0 kg (resultado)");
        assertEvento(eventos.get(1), "ALTA_RM", jugador, jugador);
        assertThat(eventos.get(1).get("detalle"))
                .isEqualTo("Ejercicio " + sentadilla.getId() + ", 100.0 kg (carga)");
    }

    // Edición y borrado de RM (decisión 79): ejercicio, peso y fecha, sin
    // emails ni nombres. Una edición o un borrado rechazado no deja evento.
    @Test
    void lasEdicionesYBorradosDeRMQuedanConElEjercicioElPesoYLaFecha() throws Exception {
        Ejercicio sentadilla = datos.ejercicio("P");
        LocalDate hoy = LocalDate.now(clock);
        LocalDate antes = hoy.minusDays(4);
        String json = mvc.perform(post("/api/jugadores/" + jugador.getId() + "/rm")
                        .with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ejercicioId\": " + sentadilla.getId() + ", \"peso\": 100, \"fecha\": \""
                                + antes + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String ruta = "/api/jugadores/" + jugador.getId() + "/rm/" + JsonPath.read(json, "$.id");

        // Rechazadas: no dejan evento.
        mvc.perform(put(ruta).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": 105, \"fecha\": \"" + hoy + "\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(put(ruta).with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": 0, \"fecha\": \"" + hoy + "\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(delete(ruta).with(conCredenciales(admin)))
                .andExpect(status().isForbidden());

        mvc.perform(put(ruta).with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": 105, \"fecha\": \"" + hoy + "\"}"))
                .andExpect(status().isOk());
        mvc.perform(delete(ruta).with(conCredenciales(jugador)))
                .andExpect(status().isNoContent());

        List<Map<String, Object>> eventos = eventos(jugador);
        assertThat(eventos).hasSize(3);
        assertEvento(eventos.get(0), "BORRADO_RM", jugador, jugador);
        assertThat(eventos.get(0).get("detalle"))
                .isEqualTo("Ejercicio " + sentadilla.getId() + ", 105.0 kg del " + hoy);
        assertEvento(eventos.get(1), "EDICION_RM", jugador, jugador);
        assertThat(eventos.get(1).get("detalle"))
                .isEqualTo("Ejercicio " + sentadilla.getId() + ", 100.0 kg del " + antes + " → 105.0 kg del " + hoy);
        assertEvento(eventos.get(2), "ALTA_RM", jugador, jugador);
    }

    // Borrado, desactivación y reactivación de ejercicios (decisión 80): el
    // afectado es el propio actor y el detalle lleva el id y el nombre del
    // ejercicio. Una acción rechazada o repetida sin cambios no deja evento.
    @Test
    void losBorradosDesactivacionesYReactivacionesDeEjerciciosQuedanConElEjercicio() throws Exception {
        Usuario otro = datos.entrenador();
        String json = mvc.perform(post("/api/ejercicios").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Remo auditado T35\", \"tipo\": \"P\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(json, "$.id");
        String ruta = "/api/ejercicios/" + id;
        String detalle = "Ejercicio " + id + " (Remo auditado T35)";

        // Rechazadas: no dejan evento.
        mvc.perform(delete(ruta).with(conCredenciales(otro))).andExpect(status().isForbidden());
        mvc.perform(post(ruta + "/desactivar").with(conCredenciales(entrenador))).andExpect(status().isForbidden());
        mvc.perform(post("/api/ejercicios/" + Integer.MAX_VALUE + "/desactivar").with(conCredenciales(admin)))
                .andExpect(status().isNotFound());

        mvc.perform(post(ruta + "/desactivar").with(conCredenciales(admin))).andExpect(status().isOk());
        // Ya desactivado: sin evento.
        mvc.perform(post(ruta + "/desactivar").with(conCredenciales(admin))).andExpect(status().isOk());
        mvc.perform(post(ruta + "/reactivar").with(conCredenciales(admin))).andExpect(status().isOk());
        mvc.perform(delete(ruta).with(conCredenciales(entrenador))).andExpect(status().isNoContent());

        List<Map<String, Object>> eventos = eventos(admin, entrenador, otro);
        assertThat(eventos).hasSize(3);
        assertEvento(eventos.get(0), "BORRADO_EJERCICIO", entrenador, entrenador);
        assertEvento(eventos.get(1), "REACTIVACION_EJERCICIO", admin, admin);
        assertEvento(eventos.get(2), "DESACTIVACION_EJERCICIO", admin, admin);
        assertThat(eventos).allSatisfy(evento -> assertThat(evento.get("detalle")).isEqualTo(detalle));
    }

    // Desactivación y reactivación de jugadores (decisión 82): actor, el
    // jugador como afectado y sin detalle. Una acción rechazada o repetida sin
    // cambios no deja evento.
    @Test
    void lasDesactivacionesYReactivacionesDeJugadoresQuedanConElActorYElJugador() throws Exception {
        String ruta = "/api/jugadores/" + jugador.getId();

        // Rechazadas: no dejan evento.
        mvc.perform(post(ruta + "/desactivar").with(conCredenciales(datos.entrenador())))
                .andExpect(status().isForbidden());
        mvc.perform(post(ruta + "/desactivar").with(conCredenciales(jugador))).andExpect(status().isForbidden());
        mvc.perform(post(ruta + "/reactivar").with(conCredenciales(jugador))).andExpect(status().isForbidden());

        mvc.perform(post(ruta + "/desactivar").with(conCredenciales(entrenador))).andExpect(status().isOk());
        // Ya desactivado: sin evento.
        mvc.perform(post(ruta + "/desactivar").with(conCredenciales(admin))).andExpect(status().isOk());
        mvc.perform(post(ruta + "/reactivar").with(conCredenciales(admin))).andExpect(status().isOk());
        // Ya activo: sin evento.
        mvc.perform(post(ruta + "/reactivar").with(conCredenciales(entrenador))).andExpect(status().isOk());

        List<Map<String, Object>> eventos = eventos(admin, entrenador, jugador);
        assertThat(eventos).hasSize(2);
        assertEvento(eventos.get(0), "REACTIVACION_JUGADOR", admin, jugador);
        assertEvento(eventos.get(1), "DESACTIVACION_JUGADOR", entrenador, jugador);
        assertThat(eventos).allSatisfy(evento -> assertThat(evento.get("detalle")).isNull());
    }

    // Baja de entrenador y reasignación (decisión 83): la baja y la reactivación
    // quedan con el ADMIN y el entrenador, sin detalle; la reasignación, con el
    // jugador y los dos entrenadores en el detalle. El pase de plantillas no se
    // audita. Una acción rechazada o repetida no deja evento.
    @Test
    void laBajaDeEntrenadorYLaReasignacionQuedanYLasRechazadasORepetidasNo() throws Exception {
        Usuario nuevo = datos.entrenador();
        nuevo.setApellido("Gómez");
        usuarios.save(nuevo);
        String rutaEntrenador = "/api/entrenadores/" + entrenador.getId();
        String reasignar = "/api/jugadores/" + jugador.getId() + "/reasignar";
        String plantilla = mvc.perform(post("/api/plantillas").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"P\", \"semanas\": []}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        // Rechazadas: no dejan evento.
        mvc.perform(post(rutaEntrenador + "/desactivar").with(conCredenciales(admin)))
                .andExpect(status().isConflict());
        mvc.perform(post(rutaEntrenador + "/desactivar").with(conCredenciales(entrenador)))
                .andExpect(status().isForbidden());
        mvc.perform(post(reasignar).with(conCredenciales(entrenador))
                .contentType(MediaType.APPLICATION_JSON).content("{\"entrenadorId\": " + nuevo.getId() + "}"))
                .andExpect(status().isForbidden());
        mvc.perform(post(reasignar).with(conCredenciales(admin))
                .contentType(MediaType.APPLICATION_JSON).content("{\"entrenadorId\": " + entrenador.getId() + "}"))
                .andExpect(status().isBadRequest());

        mvc.perform(post(reasignar).with(conCredenciales(admin))
                .contentType(MediaType.APPLICATION_JSON).content("{\"entrenadorId\": " + nuevo.getId() + "}"))
                .andExpect(status().isOk());
        mvc.perform(post(rutaEntrenador + "/desactivar").with(conCredenciales(admin))).andExpect(status().isOk());
        // Ya dado de baja: sin evento.
        mvc.perform(post(rutaEntrenador + "/desactivar").with(conCredenciales(admin))).andExpect(status().isOk());
        // El pase de plantillas no se audita.
        mvc.perform(post("/api/plantillas/" + JsonPath.read(plantilla, "$.id") + "/transferir")
                .with(conCredenciales(admin))
                .contentType(MediaType.APPLICATION_JSON).content("{\"entrenadorId\": " + nuevo.getId() + "}"))
                .andExpect(status().isOk());
        mvc.perform(post(rutaEntrenador + "/reactivar").with(conCredenciales(admin))).andExpect(status().isOk());
        // Ya activo: sin evento.
        mvc.perform(post(rutaEntrenador + "/reactivar").with(conCredenciales(admin))).andExpect(status().isOk());

        List<Map<String, Object>> eventos = eventos(admin, entrenador, nuevo, jugador);
        assertThat(eventos).hasSize(3);
        assertEvento(eventos.get(0), "REACTIVACION_ENTRENADOR", admin, entrenador);
        assertEvento(eventos.get(1), "DESACTIVACION_ENTRENADOR", admin, entrenador);
        assertEvento(eventos.get(2), "REASIGNACION_JUGADOR", admin, jugador);
        assertThat(eventos.get(0).get("detalle")).isNull();
        assertThat(eventos.get(1).get("detalle")).isNull();
        assertThat(eventos.get(2).get("detalle")).isEqualTo("De entrenador " + entrenador.getId() + " ("
                + entrenador.getNombre() + ") a entrenador " + nuevo.getId() + " (" + nuevo.getNombre() + " Gómez)");
    }

    // Borrado programado (decisión 84): los eventos de la cuenta borrada salen
    // con afectadoId null y el borrado deja BORRADO_CUENTA sin actor ni afectado.
    @Test
    void losEventosDeUnaCuentaBorradaSalenAnonimizadosYConSuBorrado() throws Exception {
        mvc.perform(post("/api/jugadores/" + jugador.getId() + "/desactivar").with(conCredenciales(entrenador)))
                .andExpect(status().isOk());
        Usuario desactivado = usuarios.findById(jugador.getId()).orElseThrow();
        desactivado.desactivar(Instant.now().minus(java.time.Duration.ofDays(400)));
        usuarios.save(desactivado);
        em.flush();

        borradoProgramado.ejecutar();

        String json = auditoria(admin).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<Map<String, Object>> todos = JsonPath.read(json, "$");
        Map<String, Object> desactivacion = todos.stream()
                .filter(e -> "DESACTIVACION_JUGADOR".equals(e.get("tipo")))
                .filter(e -> Integer.valueOf(entrenador.getId()).equals(e.get("actorId")))
                .findFirst().orElseThrow();
        assertThat(desactivacion.get("afectadoId")).isNull();
        assertThat(desactivacion).containsKey("afectadoId");
        Map<String, Object> borrado = todos.stream()
                .filter(e -> "BORRADO_CUENTA".equals(e.get("tipo")))
                .filter(e -> !Instant.parse((String) e.get("fecha")).isBefore(inicio))
                .findFirst().orElseThrow();
        assertThat(borrado.get("actorId")).isNull();
        assertThat(borrado.get("afectadoId")).isNull();
        assertThat(borrado.get("detalle")).isEqualTo("Rol: JUGADOR");
        assertThat(usuarios.existsById(jugador.getId())).isFalse();
    }

    // Unificación de ejercicios (decisión 81): un solo evento, sin una
    // desactivación aparte; el afectado es el propio ADMIN y el detalle lleva
    // ids y nombres de los dos ejercicios. Una unificación rechazada no deja evento.
    @Test
    void unaUnificacionQuedaConLosDosEjerciciosYUnaRechazadaNo() throws Exception {
        Ejercicio duplicado = datos.ejercicio("P");
        Ejercicio queda = datos.ejercicio("P");
        Ejercicio desactivado = datos.ejercicio("P");
        mvc.perform(post("/api/ejercicios/" + desactivado.getId() + "/desactivar").with(conCredenciales(admin)))
                .andExpect(status().isOk());
        String ruta = "/api/ejercicios/" + duplicado.getId() + "/unificar";

        // Rechazadas: no dejan evento.
        for (String cuerpo : List.of("{}", "{\"ejercicioId\": " + duplicado.getId() + "}")) {
            mvc.perform(post(ruta).with(conCredenciales(admin))
                    .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(post(ruta).with(conCredenciales(entrenador))
                .contentType(MediaType.APPLICATION_JSON).content("{\"ejercicioId\": " + queda.getId() + "}"))
                .andExpect(status().isForbidden());
        mvc.perform(post(ruta).with(conCredenciales(admin))
                .contentType(MediaType.APPLICATION_JSON).content("{\"ejercicioId\": " + Integer.MAX_VALUE + "}"))
                .andExpect(status().isNotFound());
        mvc.perform(post(ruta).with(conCredenciales(admin))
                .contentType(MediaType.APPLICATION_JSON).content("{\"ejercicioId\": " + desactivado.getId() + "}"))
                .andExpect(status().isConflict());

        mvc.perform(post(ruta).with(conCredenciales(admin))
                .contentType(MediaType.APPLICATION_JSON).content("{\"ejercicioId\": " + queda.getId() + "}"))
                .andExpect(status().isOk());

        List<Map<String, Object>> eventos = eventos(admin, entrenador).stream()
                .filter(e -> !"DESACTIVACION_EJERCICIO".equals(e.get("tipo")) || e.get("detalle").equals(
                        "Ejercicio " + duplicado.getId() + " (" + duplicado.getNombre() + ")"))
                .toList();
        assertThat(eventos).hasSize(1);
        assertEvento(eventos.get(0), "UNIFICACION_EJERCICIO", admin, admin);
        assertThat(eventos.get(0).get("detalle")).isEqualTo("Ejercicio " + duplicado.getId() + " ("
                + duplicado.getNombre() + ") unificado en " + queda.getId() + " (" + queda.getNombre() + ")");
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
