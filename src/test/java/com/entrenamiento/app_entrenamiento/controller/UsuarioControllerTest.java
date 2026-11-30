package com.entrenamiento.app_entrenamiento.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import com.entrenamiento.app_entrenamiento.dto.LoginRequest;
import com.entrenamiento.app_entrenamiento.model.CodigoInvitacion;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.RefreshToken;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.CodigoInvitacionRepository;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository;
import com.entrenamiento.app_entrenamiento.repository.RefreshTokenRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.entrenamiento.app_entrenamiento.support.DatosDePrueba;

class UsuarioControllerTest extends ApiTest {

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    PlanAsignadoRepository planes;

    @Autowired
    CodigoInvitacionRepository codigos;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    RefreshTokenRepository refreshTokens;

    @Autowired
    Clock clock;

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

    // Un usuario recién creado nace sin plan (decisión 78): no tiene ninguno
    // asignado y GET /plan da 404 para su entrenador.
    private void naceSinPlan(Usuario usuario, Usuario lector) throws Exception {
        assertThat(planes.findByJugadorIdOrderByAsignadoEnDescIdDesc(usuario.getId())).isEmpty();
        mvc.perform(get("/api/jugadores/" + usuario.getId() + "/plan").with(conCredenciales(lector)))
                .andExpect(status().isNotFound());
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
        naceSinPlan(creado, entrenador);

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
    void crearJugadorDa201LoAsignaAlEntrenadorSinPlan() throws Exception {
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
        // La contraseña del alta directa es temporal (decisión 103).
        assertThat(creado.isDebeCambiarPassword()).isTrue();
        naceSinPlan(creado, entrenador);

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
        assertThat(planes.findByJugadorIdOrderByAsignadoEnDescIdDesc(creado.getId())).isEmpty();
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

    // ---------- POST /api/jugadores/{id}/desactivar y …/reactivar (decisión 82) ----------

    private ResultActions cambiarActivo(Usuario como, int jugadorId, String accion) throws Exception {
        return mvc.perform(post("/api/jugadores/" + jugadorId + "/" + accion).with(conCredenciales(como)));
    }

    private Usuario recargar(Usuario usuario) {
        return usuarios.findById(usuario.getId()).orElseThrow();
    }

    @Test
    void suEntrenadorDesactivaYReactivaAUnJugadorYRepetirNoCambiaNada() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario jugador = datos.jugadorDe(entrenador);

        cambiarActivo(entrenador, jugador.getId(), "desactivar")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(jugador.getId()))
                .andExpect(jsonPath("$.rol").value("JUGADOR"))
                .andExpect(jsonPath("$.activo").value(false))
                .andExpect(jsonPath("$.fechaDesactivacion").doesNotExist());
        Instant fecha = recargar(jugador).getFechaDesactivacion();
        assertThat(recargar(jugador).isActivo()).isFalse();
        assertThat(fecha).isBetween(Instant.now().minusSeconds(60), Instant.now());

        cambiarActivo(entrenador, jugador.getId(), "desactivar")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));
        assertThat(recargar(jugador).getFechaDesactivacion()).isEqualTo(fecha);

        cambiarActivo(entrenador, jugador.getId(), "reactivar")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(true));
        assertThat(recargar(jugador).isActivo()).isTrue();
        assertThat(recargar(jugador).getFechaDesactivacion()).isNull();

        cambiarActivo(entrenador, jugador.getId(), "reactivar")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(true));
    }

    @Test
    void elAdminDesactivaYReactivaAUnJugadorDeCualquierEntrenador() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());
        Usuario admin = admin();

        cambiarActivo(admin, jugador.getId(), "desactivar")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));
        assertThat(recargar(jugador).isActivo()).isFalse();

        cambiarActivo(admin, jugador.getId(), "reactivar")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(true));
        assertThat(recargar(jugador).isActivo()).isTrue();
    }

    @Test
    void otroEntrenadorElPropioJugadorYOtroJugadorReciben403SinCambios() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario jugador = datos.jugadorDe(entrenador);
        Usuario desactivado = datos.jugadorDe(entrenador);
        cambiarActivo(entrenador, desactivado.getId(), "desactivar").andExpect(status().isOk());
        Instant fecha = recargar(desactivado).getFechaDesactivacion();

        for (Usuario otro : new Usuario[] { datos.entrenador(), jugador, datos.jugadorDe(entrenador) }) {
            cambiarActivo(otro, jugador.getId(), "desactivar")
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
            cambiarActivo(otro, desactivado.getId(), "reactivar").andExpect(status().isForbidden());
        }

        assertThat(recargar(jugador).isActivo()).isTrue();
        assertThat(recargar(jugador).getFechaDesactivacion()).isNull();
        assertThat(recargar(desactivado).isActivo()).isFalse();
        assertThat(recargar(desactivado).getFechaDesactivacion()).isEqualTo(fecha);
    }

    @Test
    void unIdInexistenteOQueNoEsDeUnJugadorDa404() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario admin = admin();

        for (String accion : new String[] { "desactivar", "reactivar" }) {
            cambiarActivo(admin, 999_999, accion)
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
            cambiarActivo(entrenador, 999_999, accion).andExpect(status().isNotFound());
            cambiarActivo(admin, entrenador.getId(), accion).andExpect(status().isNotFound());
            cambiarActivo(admin, admin.getId(), accion).andExpect(status().isNotFound());
        }
        assertThat(recargar(entrenador).isActivo()).isTrue();
        assertThat(recargar(admin).isActivo()).isTrue();
    }

    @Test
    void desactivarYReactivarSinCredencialesDan401() throws Exception {
        mvc.perform(post("/api/jugadores/1/desactivar")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/jugadores/1/reactivar")).andExpect(status().isUnauthorized());
    }

    @Test
    void elListadoIncluyeALosDesactivadosYSuEntrenadorLosSigueLeyendo() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario ana = jugadorConNombre("Ana", entrenador);
        jugadorConNombre("Beto", entrenador);
        cambiarActivo(entrenador, ana.getId(), "desactivar").andExpect(status().isOk());

        mvc.perform(get("/api/jugadores").with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].nombre").value("Ana"))
                .andExpect(jsonPath("$[0].activo").value(false))
                .andExpect(jsonPath("$[1].nombre").value("Beto"))
                .andExpect(jsonPath("$[1].activo").value(true));
        for (Usuario lector : new Usuario[] { entrenador, admin() }) {
            mvc.perform(get("/api/jugadores/" + ana.getId()).with(conCredenciales(lector)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value("ana@orden.test"))
                    .andExpect(jsonPath("$.activo").value(false));
        }
    }

    // ---------- POST /api/jugadores/{id}/reasignar (decisión 83) ----------

    private ResultActions reasignar(Usuario como, int jugadorId, String cuerpo) throws Exception {
        return mvc.perform(post("/api/jugadores/" + jugadorId + "/reasignar").with(conCredenciales(como))
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private static String destino(Usuario entrenador) {
        return "{\"entrenadorId\": " + entrenador.getId() + "}";
    }

    // Plan de una semana con el ejercicio, asignado por el entrenador desde hoy.
    // Devuelve el id del plan.
    private int asignarPlan(Usuario entrenador, Usuario jugador, Ejercicio ejercicio) throws Exception {
        String plantilla = mvc.perform(post("/api/plantillas").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Fuerza\", \"semanas\": [{\"dias\": [{\"numero\": 1, "
                                + "\"ejercicios\": [{\"ejercicioId\": " + ejercicio.getId() + ", \"series\": []}]}]}]}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String planes = mvc.perform(post("/api/plantillas/" + JsonPath.read(plantilla, "$.id") + "/asignaciones")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jugadorIds\": [" + jugador.getId() + "], \"fechaInicio\": \""
                                + LocalDate.now().minusDays(3) + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(planes, "$[0].id");
    }

    @Test
    void elAdminReasignaUnJugadorYElNuevoEntrenadorLoLeeYEscribeConSuHistorial() throws Exception {
        Usuario anterior = datos.entrenador();
        Usuario nuevo = datos.entrenador();
        Usuario jugador = datos.jugadorDe(anterior);
        Ejercicio ejercicio = datos.ejercicio("P");
        int plan = asignarPlan(anterior, jugador, ejercicio);
        mvc.perform(post("/api/jugadores/" + jugador.getId() + "/rm").with(conCredenciales(jugador))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ejercicioId\": " + ejercicio.getId() + ", \"peso\": 100}"))
                .andExpect(status().isCreated());

        reasignar(admin(), jugador.getId(), destino(nuevo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(jugador.getId()))
                .andExpect(jsonPath("$.rol").value("JUGADOR"))
                .andExpect(jsonPath("$.activo").value(true))
                .andExpect(jsonPath("$.entrenadorId").value(nuevo.getId()));
        assertThat(recargar(jugador).getEntrenador().getId()).isEqualTo(nuevo.getId());

        String rutaJugador = "/api/jugadores/" + jugador.getId();
        // El nuevo lee el plan, el RM y al jugador, y escribe el plan.
        mvc.perform(get(rutaJugador + "/plan").with(conCredenciales(nuevo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(plan));
        mvc.perform(get(rutaJugador + "/rm").with(conCredenciales(nuevo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].vigente.peso").value(100.0));
        mvc.perform(get(rutaJugador).with(conCredenciales(nuevo))).andExpect(status().isOk());
        mvc.perform(patch(rutaJugador + "/planes/" + plan).with(conCredenciales(nuevo))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\": \"Del nuevo\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Del nuevo"));
        mvc.perform(get("/api/jugadores").with(conCredenciales(nuevo)))
                .andExpect(jsonPath("$[?(@.id == " + jugador.getId() + ")]").isNotEmpty());

        // El anterior deja de verlo.
        mvc.perform(get(rutaJugador + "/plan").with(conCredenciales(anterior))).andExpect(status().isForbidden());
        mvc.perform(get(rutaJugador + "/rm").with(conCredenciales(anterior))).andExpect(status().isForbidden());
        mvc.perform(get(rutaJugador).with(conCredenciales(anterior))).andExpect(status().isForbidden());
        mvc.perform(patch(rutaJugador + "/planes/" + plan).with(conCredenciales(anterior))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\": \"Del anterior\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/jugadores").with(conCredenciales(anterior)))
                .andExpect(jsonPath("$[?(@.id == " + jugador.getId() + ")]").isEmpty());
    }

    @Test
    void unJugadorDesactivadoTambienSeReasignaYSigueDesactivado() throws Exception {
        Usuario anterior = datos.entrenador();
        Usuario nuevo = datos.entrenador();
        Usuario jugador = datos.jugadorDe(anterior);
        cambiarActivo(anterior, jugador.getId(), "desactivar").andExpect(status().isOk());

        reasignar(admin(), jugador.getId(), destino(nuevo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false))
                .andExpect(jsonPath("$.entrenadorId").value(nuevo.getId()));
        assertThat(recargar(jugador).isActivo()).isFalse();
        cambiarActivo(nuevo, jugador.getId(), "reactivar").andExpect(status().isOk());
    }

    @Test
    void reasignarConDatosInvalidosIdsInexistentesODestinoDadoDeBajaNoCambiaNada() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario dadoDeBaja = datos.entrenador();
        Usuario jugador = datos.jugadorDe(entrenador);
        Usuario admin = admin();
        cambiarEntrenador(admin, dadoDeBaja.getId(), "desactivar").andExpect(status().isOk());

        reasignar(admin, jugador.getId(), "{}")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        reasignar(admin, jugador.getId(), destino(entrenador)).andExpect(status().isBadRequest());
        for (int id : new int[] { 999_999, entrenador.getId(), admin.getId() }) {
            reasignar(admin, id, destino(datos.entrenador())).andExpect(status().isNotFound());
        }
        reasignar(admin, jugador.getId(), "{\"entrenadorId\": 999999}").andExpect(status().isNotFound());
        reasignar(admin, jugador.getId(), destino(datos.jugadorDe(entrenador))).andExpect(status().isNotFound());
        reasignar(admin, jugador.getId(), destino(admin)).andExpect(status().isNotFound());
        reasignar(admin, jugador.getId(), destino(dadoDeBaja))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        assertThat(recargar(jugador).getEntrenador().getId()).isEqualTo(entrenador.getId());
    }

    @Test
    void reasignarDeOtroRolDa403SinCambios() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario otro = datos.entrenador();
        Usuario jugador = datos.jugadorDe(entrenador);

        for (Usuario como : new Usuario[] { entrenador, otro, jugador }) {
            reasignar(como, jugador.getId(), destino(otro))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        }
        assertThat(recargar(jugador).getEntrenador().getId()).isEqualTo(entrenador.getId());
        mvc.perform(post("/api/jugadores/1/reasignar").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    // ---------- POST /api/entrenadores/{id}/desactivar y …/reactivar (decisión 83) ----------

    private ResultActions cambiarEntrenador(Usuario como, int entrenadorId, String accion) throws Exception {
        return mvc.perform(post("/api/entrenadores/" + entrenadorId + "/" + accion).with(conCredenciales(como)));
    }

    @Test
    void unEntrenadorConJugadoresActivosNoSeDaDeBajaHastaReasignarlos() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario nuevo = datos.entrenador();
        Usuario jugador = datos.jugadorDe(entrenador);
        Usuario desactivado = datos.jugadorDe(entrenador);
        Usuario admin = admin();
        cambiarActivo(entrenador, desactivado.getId(), "desactivar").andExpect(status().isOk());

        cambiarEntrenador(admin, entrenador.getId(), "desactivar")
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        assertThat(recargar(entrenador).isActivo()).isTrue();

        reasignar(admin, jugador.getId(), destino(nuevo)).andExpect(status().isOk());
        // El desactivado no la impide y queda con él; el ADMIN lo sigue leyendo.
        cambiarEntrenador(admin, entrenador.getId(), "desactivar")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(entrenador.getId()))
                .andExpect(jsonPath("$.rol").value("ENTRENADOR"))
                .andExpect(jsonPath("$.activo").value(false))
                .andExpect(jsonPath("$.entrenadorId").doesNotExist());
        assertThat(recargar(desactivado).getEntrenador().getId()).isEqualTo(entrenador.getId());
        mvc.perform(get("/api/jugadores/" + desactivado.getId()).with(conCredenciales(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entrenadorId").value(entrenador.getId()));
    }

    @Test
    void laBajaGuardaLaFechaRevocaTokensYCodigosPendientesYEsIdempotente() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario admin = admin();
        CodigoInvitacion pendiente = codigoDe(entrenador, "BAJAPEND01");
        CodigoInvitacion revocado = codigoDe(entrenador, "BAJAREVO01");
        Instant antes = Instant.now().minusSeconds(3600);
        revocado.revocar(antes);
        codigos.save(revocado);
        loginService.login(new LoginRequest(
                entrenador.getEmail(), DatosDePrueba.PASSWORD));

        cambiarEntrenador(admin, entrenador.getId(), "desactivar").andExpect(status().isOk());

        Instant fecha = recargar(entrenador).getFechaDesactivacion();
        assertThat(fecha).isBetween(Instant.now().minusSeconds(60), Instant.now());
        assertThat(refreshTokens.findByUsuarioId(entrenador.getId())).isNotEmpty().allMatch(RefreshToken::isRevocado);
        assertThat(codigos.findById(pendiente.getId()).orElseThrow().isRevocado()).isTrue();
        assertThat(codigos.findById(revocado.getId()).orElseThrow().getRevocadoEn())
                .isCloseTo(antes, within(1, ChronoUnit.MILLIS));

        cambiarEntrenador(admin, entrenador.getId(), "desactivar")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));
        assertThat(recargar(entrenador).getFechaDesactivacion()).isEqualTo(fecha);

        cambiarEntrenador(admin, entrenador.getId(), "reactivar")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(true));
        assertThat(recargar(entrenador).getFechaDesactivacion()).isNull();
        // Los códigos revocados no vuelven.
        assertThat(codigos.findById(pendiente.getId()).orElseThrow().isRevocado()).isTrue();

        cambiarEntrenador(admin, entrenador.getId(), "reactivar")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(true));
    }

    @Test
    void bajaDeEntrenadorConIdInexistenteODeOtroRol404YDeOtroRol403() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario jugador = datos.jugadorDe(datos.entrenador());
        Usuario admin = admin();

        for (String accion : new String[] { "desactivar", "reactivar" }) {
            for (int id : new int[] { 999_999, jugador.getId(), admin.getId() }) {
                cambiarEntrenador(admin, id, accion)
                        .andExpect(status().isNotFound())
                        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
            }
            for (Usuario como : new Usuario[] { entrenador, datos.entrenador(), jugador }) {
                cambiarEntrenador(como, entrenador.getId(), accion).andExpect(status().isForbidden());
            }
            mvc.perform(post("/api/entrenadores/1/" + accion)).andExpect(status().isUnauthorized());
        }
        assertThat(recargar(entrenador).isActivo()).isTrue();
        assertThat(recargar(jugador).isActivo()).isTrue();
        assertThat(recargar(admin).isActivo()).isTrue();
    }

    @Test
    void usuarioResponseTraeElEntrenadorSoloEnLosJugadores() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario jugador = datos.jugadorDe(entrenador);

        mvc.perform(get("/api/jugadores/" + jugador.getId()).with(conCredenciales(jugador)))
                .andExpect(jsonPath("$.entrenadorId").value(entrenador.getId()));
        mvc.perform(get("/api/yo").with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entrenadorId").doesNotExist());
    }

    // ---------- GET /api/usuarios (solo ADMIN, decisión 109) ----------

    private ResultActions listarUsuarios(Usuario como, String filtros) throws Exception {
        return mvc.perform(get("/api/usuarios" + filtros).with(conCredenciales(como)));
    }

    private Usuario jugadorLlamado(String nombre, String apellido, String email, Usuario entrenador) {
        Usuario jugador = new Usuario(
                nombre, email, passwordEncoder.encode(DatosDePrueba.PASSWORD), Rol.JUGADOR, true);
        jugador.setApellido(apellido);
        jugador.setEntrenador(entrenador);
        return usuarios.save(jugador);
    }

    private static String delUsuario(Usuario usuario, String campo) {
        return "$[?(@.id == " + usuario.getId() + ")]." + campo;
    }

    @Test
    void elAdminListaATodosLosUsuariosTambienLosDesactivadosConSusDatos() throws Exception {
        Usuario admin = admin();
        Usuario entrenador = datos.entrenador();
        Usuario jugador = datos.jugadorDe(entrenador);
        cambiarActivo(admin, jugador.getId(), "desactivar").andExpect(status().isOk());
        Usuario dadoDeBaja = datos.entrenador();
        cambiarEntrenador(admin, dadoDeBaja.getId(), "desactivar").andExpect(status().isOk());

        listarUsuarios(admin, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath(delUsuario(admin, "rol"), contains("ADMIN")))
                .andExpect(jsonPath(delUsuario(entrenador, "rol"), contains("ENTRENADOR")))
                .andExpect(jsonPath(delUsuario(entrenador, "activo"), contains(true)))
                .andExpect(jsonPath(delUsuario(entrenador, "entrenadorId"), contains((Object) null)))
                .andExpect(jsonPath(delUsuario(entrenador, "fechaDesactivacion"), contains((Object) null)))
                .andExpect(jsonPath(delUsuario(dadoDeBaja, "activo"), contains(false)))
                .andExpect(jsonPath(delUsuario(jugador, "nombre"), contains(jugador.getNombre())))
                .andExpect(jsonPath(delUsuario(jugador, "email"), contains(jugador.getEmail())))
                .andExpect(jsonPath(delUsuario(jugador, "rol"), contains("JUGADOR")))
                .andExpect(jsonPath(delUsuario(jugador, "activo"), contains(false)))
                .andExpect(jsonPath(delUsuario(jugador, "entrenadorId"), contains(entrenador.getId())))
                .andExpect(jsonPath(delUsuario(jugador, "fechaDesactivacion"), contains(
                        recargar(jugador).getFechaDesactivacion().toString())))
                .andExpect(jsonPath(delUsuario(jugador, "debeCambiarPassword"), contains(false)))
                .andExpect(jsonPath(delUsuario(jugador, "bloqueado"), contains(false)))
                .andExpect(jsonPath(delUsuario(jugador, "bloqueoManual"), contains(false)))
                .andExpect(jsonPath(delUsuario(jugador, "bloqueadoHasta"), contains((Object) null)))
                .andExpect(jsonPath("$[*].password").doesNotExist())
                .andExpect(jsonPath("$[*].passwordHash").doesNotExist());
    }

    @Test
    void elFiltroPorRolDejaSoloLosDeEseRol() throws Exception {
        Usuario admin = admin();
        Usuario entrenador = datos.entrenador();
        Usuario jugador = datos.jugadorDe(entrenador);

        listarUsuarios(admin, "?rol=ENTRENADOR")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].rol", everyItem(org.hamcrest.Matchers.is("ENTRENADOR"))))
                .andExpect(jsonPath("$[*].id", hasItem(entrenador.getId())))
                .andExpect(jsonPath("$[*].id", not(hasItem(jugador.getId()))));
        listarUsuarios(admin, "?rol=JUGADOR")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].rol", everyItem(org.hamcrest.Matchers.is("JUGADOR"))))
                .andExpect(jsonPath("$[*].id", hasItem(jugador.getId())))
                .andExpect(jsonPath("$[*].id", not(hasItem(entrenador.getId()))));
        listarUsuarios(admin, "?rol=ADMIN")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].rol", everyItem(org.hamcrest.Matchers.is("ADMIN"))))
                .andExpect(jsonPath("$[*].id", hasItem(admin.getId())));
    }

    // Por nombre, apellido e id; los desactivados también. Se combina con rol.
    @Test
    void elFiltroPorEntrenadorDejaSusJugadoresOrdenadosYSeCombinaConElRol() throws Exception {
        Usuario admin = admin();
        Usuario entrenador = datos.entrenador();
        Usuario beto = jugadorLlamado("Beto", "Alfa", "beto@listado.test", entrenador);
        Usuario anaZeta = jugadorLlamado("Ana", "Zeta", "ana.zeta@listado.test", entrenador);
        Usuario anaAlfa = jugadorLlamado("Ana", "Alfa", "ana.alfa@listado.test", entrenador);
        Usuario anaAlfaOtra = jugadorLlamado("Ana", "Alfa", "ana.alfa2@listado.test", entrenador);
        cambiarActivo(admin, beto.getId(), "desactivar").andExpect(status().isOk());
        datos.jugadorDe(datos.entrenador());

        String filtro = "?entrenadorId=" + entrenador.getId();
        for (String filtros : new String[] { filtro, filtro + "&rol=JUGADOR" }) {
            listarUsuarios(admin, filtros)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id", contains(
                            anaAlfa.getId(), anaAlfaOtra.getId(), anaZeta.getId(), beto.getId())))
                    .andExpect(jsonPath("$[3].activo").value(false));
        }
        listarUsuarios(admin, filtro + "&rol=ENTRENADOR")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", empty()));
        // Un entrenador sin jugadores da una lista vacía.
        listarUsuarios(admin, "?entrenadorId=" + datos.entrenador().getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", empty()));
    }

    // bloqueado: manual, o automático vigente según el Clock. bloqueadoHasta
    // solo con el automático vigente.
    @Test
    void bloqueadoDistingueElManualElAutomaticoVigenteYElVencido() throws Exception {
        Usuario admin = admin();
        Usuario entrenador = datos.entrenador();
        Usuario manual = datos.jugadorDe(entrenador);
        mvc.perform(post("/api/usuarios/" + manual.getId() + "/bloquear").with(conCredenciales(admin)))
                .andExpect(status().isNoContent());
        Instant ahora = clock.instant();
        Usuario vigente = datos.jugadorDe(entrenador);
        Instant hasta = ahora.plus(Duration.ofMinutes(10)).truncatedTo(ChronoUnit.MILLIS);
        vigente.setBloqueadoHasta(hasta);
        vigente.setDebeCambiarPassword(true);
        usuarios.save(vigente);
        Usuario vencido = datos.jugadorDe(entrenador);
        vencido.setBloqueadoHasta(ahora.minus(Duration.ofMinutes(1)));
        usuarios.save(vencido);
        Usuario libre = datos.jugadorDe(entrenador);

        listarUsuarios(admin, "?entrenadorId=" + entrenador.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath(delUsuario(manual, "bloqueado"), contains(true)))
                .andExpect(jsonPath(delUsuario(manual, "bloqueoManual"), contains(true)))
                .andExpect(jsonPath(delUsuario(manual, "bloqueadoHasta"), contains((Object) null)))
                .andExpect(jsonPath(delUsuario(vigente, "bloqueado"), contains(true)))
                .andExpect(jsonPath(delUsuario(vigente, "bloqueoManual"), contains(false)))
                .andExpect(jsonPath(delUsuario(vigente, "bloqueadoHasta"), contains(hasta.toString())))
                .andExpect(jsonPath(delUsuario(vigente, "debeCambiarPassword"), contains(true)))
                .andExpect(jsonPath(delUsuario(vencido, "bloqueado"), contains(false)))
                .andExpect(jsonPath(delUsuario(vencido, "bloqueadoHasta"), contains((Object) null)))
                .andExpect(jsonPath(delUsuario(libre, "bloqueado"), contains(false)))
                .andExpect(jsonPath(delUsuario(libre, "debeCambiarPassword"), contains(false)));
    }

    @Test
    void elListadoDeUsuariosDaUn403AlEntrenadorYAlJugadorYUn401SinCredenciales() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario jugador = datos.jugadorDe(entrenador);

        for (Usuario como : new Usuario[] { entrenador, jugador }) {
            listarUsuarios(como, "").andExpect(status().isForbidden());
            listarUsuarios(como, "?entrenadorId=" + entrenador.getId()).andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/usuarios")).andExpect(status().isUnauthorized());
    }

    @Test
    void unRolInexistenteDa400() throws Exception {
        listarUsuarios(admin(), "?rol=SUPERADMIN")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void unEntrenadorIdInexistenteOQueNoEsDeUnEntrenadorDa404() throws Exception {
        Usuario admin = admin();
        Usuario jugador = datos.jugadorDe(datos.entrenador());

        for (int id : new int[] { jugador.getId(), admin.getId(), 999_999 }) {
            listarUsuarios(admin, "?entrenadorId=" + id)
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        }
    }

    // ---------- funciones por jugador (T85, decisión 127) ----------

    @Test
    void lasFuncionesArrancanApagadasYElEntrenadorLasActualiza() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario jugador = datos.jugadorDe(entrenador);

        mvc.perform(get("/api/jugadores/" + jugador.getId()).with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.funciones.pesoCorporal").value(false))
                .andExpect(jsonPath("$.funciones.rpe").value(false))
                .andExpect(jsonPath("$.funciones.clips").value(false));

        mvc.perform(patch("/api/jugadores/" + jugador.getId() + "/funciones")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pesoCorporal\": true, \"rpe\": false, \"clips\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.funciones.pesoCorporal").value(true))
                .andExpect(jsonPath("$.funciones.rpe").value(false))
                .andExpect(jsonPath("$.funciones.clips").value(true));

        // PATCH parcial conserva las banderas no enviadas y se refleja en /jugadores y /yo.
        mvc.perform(patch("/api/jugadores/" + jugador.getId() + "/funciones")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rpe\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.funciones.pesoCorporal").value(true))
                .andExpect(jsonPath("$.funciones.rpe").value(true))
                .andExpect(jsonPath("$.funciones.clips").value(true));

        mvc.perform(get("/api/yo").with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.funciones.pesoCorporal").value(true))
                .andExpect(jsonPath("$.funciones.rpe").value(true))
                .andExpect(jsonPath("$.funciones.clips").value(true));
        mvc.perform(get("/api/jugadores").with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].funciones.pesoCorporal").value(true));
    }

    @Test
    void actualizarFuncionesValidaAccesoEstadoYDatos() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario otroEntrenador = datos.entrenador();
        Usuario admin = admin();
        Usuario jugador = datos.jugadorDe(entrenador);

        mvc.perform(patch("/api/jugadores/" + jugador.getId() + "/funciones")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pesoCorporal\": true}"))
                .andExpect(status().isUnauthorized());

        for (Usuario ajeno : new Usuario[] { otroEntrenador, jugador, admin }) {
            mvc.perform(patch("/api/jugadores/" + jugador.getId() + "/funciones")
                            .with(conCredenciales(ajeno))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"pesoCorporal\": true}"))
                    .andExpect(status().isForbidden());
        }

        mvc.perform(patch("/api/jugadores/" + jugador.getId() + "/funciones")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        for (int idInvalido : new int[] { entrenador.getId(), 999_999 }) {
            mvc.perform(patch("/api/jugadores/" + idInvalido + "/funciones")
                            .with(conCredenciales(entrenador))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"pesoCorporal\": true}"))
                    .andExpect(status().isNotFound());
        }

        cambiarActivo(entrenador, jugador.getId(), "desactivar").andExpect(status().isOk());
        mvc.perform(patch("/api/jugadores/" + jugador.getId() + "/funciones")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pesoCorporal\": true}"))
                .andExpect(status().isConflict());

        cambiarActivo(entrenador, jugador.getId(), "reactivar").andExpect(status().isOk());
        mvc.perform(patch("/api/jugadores/" + jugador.getId() + "/funciones")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pesoCorporal\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.funciones.pesoCorporal").value(true));
    }
}
