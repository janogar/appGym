package com.entrenamiento.app_entrenamiento.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.jayway.jsonpath.JsonPath;

import com.entrenamiento.app_entrenamiento.model.CodigoInvitacion;
import com.entrenamiento.app_entrenamiento.model.Entrenamiento;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.CodigoInvitacionRepository;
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
    CodigoInvitacionRepository codigos;

    @Autowired
    PasswordEncoder passwordEncoder;

    private static String registro(String nombre, String apellido, String email, String password, String codigo) {
        return """
                {"nombre":"%s","apellido":"%s","email":"%s","password":"%s","codigo":"%s"}
                """.formatted(nombre, apellido, email, password, codigo);
    }

    // Código pendiente del entrenador que vence en 7 días.
    private CodigoInvitacion codigoDe(Usuario entrenador, String texto) {
        Instant ahora = Instant.now();
        return codigos.save(new CodigoInvitacion(texto, entrenador, ahora, ahora.plus(Duration.ofDays(7))));
    }

    private void registroDa400SinCrearUsuario(String cuerpo, String email, String detail) throws Exception {
        mvc.perform(post("/api/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value(detail));
        assertThat(usuarios.findByEmail(email)).isEmpty();
    }

    private List<Integer> diasDe(Usuario jugador) {
        return entrenamientos.findAll().stream()
                .filter(e -> e.getJugador() != null && e.getJugador().getId() == jugador.getId())
                .map(Entrenamiento::getDia)
                .toList();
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
    void registroConCodigoCreaUnJugadorDelEntrenadorDelCodigoYUsaElCodigo() throws Exception {
        Usuario entrenador = datos.entrenador();
        CodigoInvitacion codigo = codigoDe(entrenador, "REGISTRO22");

        mvc.perform(post("/api/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registro("  Ana  ", " Pérez ", "  ANA@Registro.test ", "1234567890", " registro22 ")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.nombre").value("Ana"))
                .andExpect(jsonPath("$.apellido").value("Pérez"))
                .andExpect(jsonPath("$.email").value("ana@registro.test"))
                .andExpect(jsonPath("$.rol").value("JUGADOR"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        Usuario creado = usuarios.findByEmail("ana@registro.test").orElseThrow();
        assertThat(creado.getRol()).isEqualTo(Rol.JUGADOR);
        assertThat(creado.getApellido()).isEqualTo("Pérez");
        assertThat(creado.getEntrenador().getId()).isEqualTo(entrenador.getId());
        assertThat(passwordEncoder.matches("1234567890", creado.getPasswordHash())).isTrue();
        assertThat(diasDe(creado)).containsExactlyInAnyOrder(1, 2, 3, 4, 5);

        CodigoInvitacion usado = codigos.findById(codigo.getId()).orElseThrow();
        assertThat(usado.isUsado()).isTrue();
        assertThat(usado.getUsadoPor().getId()).isEqualTo(creado.getId());
    }

    // Decisión 59 superada: el registro ya no recibe rol. Si llega uno, se
    // ignora y se crea un JUGADOR igual.
    @Test
    void unRolEnElRequestNoCambiaNada() throws Exception {
        Usuario entrenador = datos.entrenador();
        codigoDe(entrenador, "CONROL0002");
        codigoDe(entrenador, "CONROL0003");

        for (String[] caso : new String[][] { { "ENTRENADOR", "CONROL0002" }, { "ADMIN", "CONROL0003" } }) {
            String email = caso[0].toLowerCase() + "@registro.test";
            mvc.perform(post("/api/registro")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {"nombre":"Ana","apellido":"Pérez","email":"%s","password":"1234567890",
                             "codigo":"%s","rol":"%s"}
                            """.formatted(email, caso[1], caso[0])))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.rol").value("JUGADOR"));
            assertThat(usuarios.findByEmail(email).orElseThrow().getRol()).isEqualTo(Rol.JUGADOR);
        }
    }

    @Test
    void reusarUnCodigoNoRegistraANadie() throws Exception {
        codigoDe(datos.entrenador(), "UNSOLOUSO2");

        mvc.perform(post("/api/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registro("Ana", "Pérez", "primera@registro.test", "1234567890", "UNSOLOUSO2")))
                .andExpect(status().isCreated());

        registroDa400SinCrearUsuario(
                registro("Beto", "Gómez", "segunda@registro.test", "1234567890", "UNSOLOUSO2"),
                "segunda@registro.test", "El código de invitación no es válido.");
    }

    @Test
    void codigoVencidoRevocadoOInexistenteNoRegistraANadie() throws Exception {
        Usuario entrenador = datos.entrenador();
        CodigoInvitacion vencido = codigos.save(new CodigoInvitacion(
                "VENCIDO002", entrenador, Instant.now().minus(Duration.ofDays(8)), Instant.now().minusSeconds(1)));
        CodigoInvitacion revocado = codigoDe(entrenador, "REVOCADO02");
        ReflectionTestUtils.setField(revocado, "revocadoEn", Instant.now());
        codigos.save(revocado);

        for (String codigo : new String[] { vencido.getCodigo(), revocado.getCodigo(), "NOEXISTE22" }) {
            String email = codigo.toLowerCase() + "@registro.test";
            registroDa400SinCrearUsuario(
                    registro("Ana", "Pérez", email, "1234567890", codigo),
                    email, "El código de invitación no es válido.");
        }
    }

    @Test
    void contrasenaDeNueveCaracteresDa400() throws Exception {
        codigoDe(datos.entrenador(), "CORTA00002");

        registroDa400SinCrearUsuario(
                registro("Ana", "Pérez", "corta@registro.test", "123456789", "CORTA00002"),
                "corta@registro.test", "La contraseña debe tener al menos 10 caracteres.");
    }

    @Test
    void sinApellidoDa400() throws Exception {
        codigoDe(datos.entrenador(), "SINAPELL02");

        registroDa400SinCrearUsuario("""
                {"nombre":"Ana","email":"sinapellido@registro.test","password":"1234567890","codigo":"SINAPELL02"}
                """, "sinapellido@registro.test", "Completa todos los campos.");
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
    void registroConEmailRepetidoDa409SinDistinguirMayusculasYNoUsaElCodigo() throws Exception {
        jugadorConNombre("Existente", datos.entrenador());
        CodigoInvitacion codigo = codigoDe(datos.entrenador(), "REPETIDO02");

        mvc.perform(post("/api/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registro("Otro", "Pérez", "EXISTENTE@orden.test", "1234567890", "REPETIDO02")))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409));

        assertThat(codigos.findById(codigo.getId()).orElseThrow().isUsado()).isFalse();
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
                .content(nuevoJugador("Nuevo", "Nuevo@Jugador.test", "1234567890")))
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
                .content(nuevoJugador("Nuevo", "nuevo@jugador.test", "1234567890")))
                .andExpect(status().isConflict());
    }

    @Test
    void crearJugadorConDatosInvalidosDa400() throws Exception {
        Usuario entrenador = datos.entrenador();

        mvc.perform(post("/api/jugadores").with(conCredenciales(entrenador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(nuevoJugador("Nuevo", "no-es-email", "1234567890")))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        mvc.perform(post("/api/jugadores").with(conCredenciales(entrenador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(nuevoJugador("Nuevo", "ok@jugador.test", "123456789")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La contraseña debe tener al menos 10 caracteres."));
    }

    @Test
    void crearJugadorConEmailRepetidoDa409() throws Exception {
        Usuario entrenador = datos.entrenador();
        jugadorConNombre("Existente", entrenador);

        mvc.perform(post("/api/jugadores").with(conCredenciales(entrenador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(nuevoJugador("Otro", "EXISTENTE@orden.test", "1234567890")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void crearJugadorComoJugadorDa403() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());

        mvc.perform(post("/api/jugadores").with(conCredenciales(jugador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(nuevoJugador("Nuevo", "prohibido@jugador.test", "1234567890")))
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

    // ---------- POST /api/entrenadores (solo ADMIN) ----------

    private Usuario admin() {
        return usuarios.save(new Usuario("Admin", "admin-usuarios@test", "x", Rol.ADMIN, true));
    }

    private static String entrenadorNuevo(String nombre, String apellido, String email, String password) {
        return """
                {"nombre":"%s","apellido":"%s","email":"%s","password":"%s"}
                """.formatted(nombre, apellido, email, password);
    }

    @Test
    void elAdminCreaUnEntrenadorConContrasenaTemporal() throws Exception {
        mvc.perform(post("/api/entrenadores").with(conCredenciales(admin()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(entrenadorNuevo(" Carla ", " Gómez ", " CARLA@Entrenador.test ", "temporal-123")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.nombre").value("Carla"))
                .andExpect(jsonPath("$.apellido").value("Gómez"))
                .andExpect(jsonPath("$.email").value("carla@entrenador.test"))
                .andExpect(jsonPath("$.rol").value("ENTRENADOR"))
                .andExpect(jsonPath("$.password").doesNotExist());

        Usuario creado = usuarios.findByEmail("carla@entrenador.test").orElseThrow();
        assertThat(creado.getRol()).isEqualTo(Rol.ENTRENADOR);
        assertThat(creado.isActivo()).isTrue();
        assertThat(creado.isDebeCambiarPassword()).isTrue();
        assertThat(passwordEncoder.matches("temporal-123", creado.getPasswordHash())).isTrue();
        assertThat(diasDe(creado)).isEmpty();
    }

    @Test
    void elEntrenadorCreadoHaceLoginYGeneraCodigos() throws Exception {
        mvc.perform(post("/api/entrenadores").with(conCredenciales(admin()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(entrenadorNuevo("Carla", "Gómez", "carla.login@entrenador.test", "temporal-123")))
                .andExpect(status().isCreated());

        String login = mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"carla.login@entrenador.test\",\"password\":\"temporal-123\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(login, "$.accessToken");

        // Con debeCambiarPassword=true, antes tiene que cambiar la contraseña (decisión 15).
        mvc.perform(post("/api/codigos-invitacion").with(conToken(token)))
                .andExpect(status().isForbidden());

        String cambio = mvc.perform(post("/api/yo/password").with(conToken(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"passwordActual\":\"temporal-123\",\"passwordNueva\":\"definitiva-123\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String tokenNuevo = JsonPath.read(cambio, "$.accessToken");

        mvc.perform(post("/api/codigos-invitacion").with(conToken(tokenNuevo)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("PENDIENTE"));
    }

    @Test
    void altaDeEntrenadorConDatosInvalidosDa400SinCrearlo() throws Exception {
        Usuario admin = admin();
        String[][] casos = {
                { entrenadorNuevo("Carla", "", "invalido1@entrenador.test", "temporal-123"), "Completa todos los campos." },
                { entrenadorNuevo("Carla", "Gómez", "sin-arroba", "temporal-123"), "Introduce un email válido." },
                { entrenadorNuevo("Carla", "Gómez", "invalido3@entrenador.test", "123456789"),
                        "La contraseña debe tener al menos 10 caracteres." },
        };
        for (String[] caso : casos) {
            mvc.perform(post("/api/entrenadores").with(conCredenciales(admin))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(caso[0]))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.detail").value(caso[1]));
        }
        assertThat(usuarios.findByEmail("invalido1@entrenador.test")).isEmpty();
        assertThat(usuarios.findByEmail("invalido3@entrenador.test")).isEmpty();
    }

    @Test
    void altaDeEntrenadorConEmailRepetidoDa409() throws Exception {
        usuarios.save(new Usuario("Existente", "repetido@entrenador.test", "x", Rol.JUGADOR, true));

        mvc.perform(post("/api/entrenadores").with(conCredenciales(admin()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(entrenadorNuevo("Carla", "Gómez", "REPETIDO@Entrenador.test", "temporal-123")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void altaDeEntrenadorDeEntrenadorOJugadorDa403() throws Exception {
        Usuario entrenador = datos.entrenador();
        for (Usuario otro : new Usuario[] { entrenador, datos.jugadorDe(entrenador) }) {
            mvc.perform(post("/api/entrenadores").with(conCredenciales(otro))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(entrenadorNuevo("Carla", "Gómez", "prohibido@entrenador.test", "temporal-123")))
                    .andExpect(status().isForbidden());
        }
        assertThat(usuarios.findByEmail("prohibido@entrenador.test")).isEmpty();
    }

    @Test
    void altaDeEntrenadorSinCredencialesDa401() throws Exception {
        mvc.perform(post("/api/entrenadores")
                .contentType(MediaType.APPLICATION_JSON)
                .content(entrenadorNuevo("Carla", "Gómez", "anonimo@entrenador.test", "temporal-123")))
                .andExpect(status().isUnauthorized());
    }
}
