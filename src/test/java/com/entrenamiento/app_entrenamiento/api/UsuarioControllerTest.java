package com.entrenamiento.app_entrenamiento.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.entrenamiento.app_entrenamiento.model.Entrenamiento;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.EntrenamientoRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.entrenamiento.app_entrenamiento.support.DatosDePrueba;

class UsuarioControllerTest extends ApiTest {

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    EntrenamientoRepository entrenamientos;

    @Autowired
    PasswordEncoder passwordEncoder;

    private static String registro(String nombre, String email, String password, String rol) {
        return """
                {"nombre":"%s","email":"%s","password":"%s","rol":"%s"}
                """.formatted(nombre, email, password, rol);
    }

    private static String nuevoJugador(String nombre, String email, String password) {
        return """
                {"nombre":"%s","email":"%s","password":"%s"}
                """.formatted(nombre, email, password);
    }

    private Usuario jugadorConNombre(String nombre, Usuario entrenador) {
        Usuario jugador = new Usuario(
                nombre, nombre.toLowerCase() + "@orden.test",
                passwordEncoder.encode(DatosDePrueba.PASSWORD), Rol.JUGADOR, true);
        jugador.setEntrenador(entrenador);
        return usuarios.save(jugador);
    }

    // ---------- POST /api/registro ----------

    @Test
    void registroPublicoCreaElUsuarioConDa201() throws Exception {
        mvc.perform(post("/api/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registro("  Ana  ", "  ANA@Registro.test ", "12345678", "JUGADOR")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.nombre").value("Ana"))
                .andExpect(jsonPath("$.email").value("ana@registro.test"))
                .andExpect(jsonPath("$.rol").value("JUGADOR"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        Usuario creado = usuarios.findByEmail("ana@registro.test").orElseThrow();
        assertThat(creado.getPasswordHash()).isNotEqualTo("12345678");
        assertThat(passwordEncoder.matches("12345678", creado.getPasswordHash())).isTrue();
    }

    // Bloqueante conocido del paso 4 (decisión 42): el registro libre sigue
    // aceptando ENTRENADOR. Cuando el paso 4 lo cierre, este test cambia.
    @Test
    void registroAceptaElRolEntrenadorHastaElPaso4() throws Exception {
        mvc.perform(post("/api/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registro("Coach", "coach@registro.test", "12345678", "ENTRENADOR")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value("ENTRENADOR"));
    }

    @Test
    void registroConContrasenaCortaDa400EnJson() throws Exception {
        mvc.perform(post("/api/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registro("Ana", "corta@registro.test", "1234567", "JUGADOR")))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("La contraseña debe tener al menos 8 caracteres."));
    }

    @Test
    void registroConRolInvalidoDa400() throws Exception {
        mvc.perform(post("/api/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registro("Ana", "rol@registro.test", "12345678", "ADMIN")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void registroConCamposFaltantesDa400() throws Exception {
        mvc.perform(post("/api/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Completa todos los campos."));
    }

    @Test
    void registroConEmailRepetidoDa409SinDistinguirMayusculas() throws Exception {
        jugadorConNombre("Existente", datos.entrenador());

        mvc.perform(post("/api/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registro("Otro", "EXISTENTE@orden.test", "12345678", "JUGADOR")))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409));
    }

    // ---------- GET /api/jugadores ----------

    @Test
    void listarJugadoresSinCredencialesDa401() throws Exception {
        mvc.perform(get("/api/jugadores"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listarJugadoresDeUnJugadorDa403() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());

        mvc.perform(get("/api/jugadores").with(conCredenciales(jugador)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void listarJugadoresDevuelveSoloLosPropiosOrdenadosPorNombre() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario otroEntrenador = datos.entrenador();
        jugadorConNombre("Zulema", entrenador);
        jugadorConNombre("Ana", entrenador);
        jugadorConNombre("Marta", entrenador);
        jugadorConNombre("Beto", otroEntrenador);

        mvc.perform(get("/api/jugadores").with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].nombre").value("Ana"))
                .andExpect(jsonPath("$[1].nombre").value("Marta"))
                .andExpect(jsonPath("$[2].nombre").value("Zulema"));
    }

    // ---------- POST /api/jugadores ----------

    @Test
    void crearJugadorDa201LoAsignaAlEntrenadorYCreaLosCincoDias() throws Exception {
        Usuario entrenador = datos.entrenador();

        mvc.perform(post("/api/jugadores").with(conCredenciales(entrenador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(nuevoJugador("Nuevo", "Nuevo@Jugador.test", "12345678")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Nuevo"))
                .andExpect(jsonPath("$.email").value("nuevo@jugador.test"))
                .andExpect(jsonPath("$.rol").value("JUGADOR"));

        Usuario creado = usuarios.findByEmail("nuevo@jugador.test").orElseThrow();
        assertThat(creado.getEntrenador().getId()).isEqualTo(entrenador.getId());
        assertThat(entrenamientos.findAll().stream()
                .filter(e -> e.getJugador() != null && e.getJugador().getId() == creado.getId())
                .map(Entrenamiento::getDia))
                .containsExactlyInAnyOrder(1, 2, 3, 4, 5);

        mvc.perform(post("/api/jugadores").with(conCredenciales(entrenador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(nuevoJugador("Nuevo", "nuevo@jugador.test", "12345678")))
                .andExpect(status().isConflict());
    }

    @Test
    void crearJugadorConDatosInvalidosDa400() throws Exception {
        Usuario entrenador = datos.entrenador();

        mvc.perform(post("/api/jugadores").with(conCredenciales(entrenador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(nuevoJugador("Nuevo", "no-es-email", "12345678")))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        mvc.perform(post("/api/jugadores").with(conCredenciales(entrenador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(nuevoJugador("Nuevo", "ok@jugador.test", "corta")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void crearJugadorConEmailRepetidoDa409() throws Exception {
        Usuario entrenador = datos.entrenador();
        jugadorConNombre("Existente", entrenador);

        mvc.perform(post("/api/jugadores").with(conCredenciales(entrenador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(nuevoJugador("Otro", "EXISTENTE@orden.test", "12345678")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void crearJugadorComoJugadorDa403() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());

        mvc.perform(post("/api/jugadores").with(conCredenciales(jugador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(nuevoJugador("Nuevo", "prohibido@jugador.test", "12345678")))
                .andExpect(status().isForbidden());
    }

    // ---------- GET /api/jugadores/{id} ----------

    @Test
    void jugadorLoVeSuEntrenador() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario jugador = datos.jugadorDe(entrenador);

        mvc.perform(get("/api/jugadores/" + jugador.getId()).with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(jugador.getId()))
                .andExpect(jsonPath("$.nombre").value(jugador.getNombre()));
    }

    @Test
    void jugadorSeVeASiMismo() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());

        mvc.perform(get("/api/jugadores/" + jugador.getId()).with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(jugador.getId()));
    }

    @Test
    void jugadorAjenoDa403ParaOtroEntrenador() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());
        Usuario otroEntrenador = datos.entrenador();

        mvc.perform(get("/api/jugadores/" + jugador.getId()).with(conCredenciales(otroEntrenador)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void jugadorAjenoDa403ParaOtroJugador() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario jugador = datos.jugadorDe(entrenador);
        Usuario otroJugador = datos.jugadorDe(entrenador);

        mvc.perform(get("/api/jugadores/" + jugador.getId()).with(conCredenciales(otroJugador)))
                .andExpect(status().isForbidden());
    }

    @Test
    void jugadorInexistenteDa404() throws Exception {
        Usuario entrenador = datos.entrenador();

        mvc.perform(get("/api/jugadores/999999").with(conCredenciales(entrenador)))
                .andExpect(status().isNotFound());
    }
}
