package com.entrenamiento.app_entrenamiento.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.ResultActions;

import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.entrenamiento.app_entrenamiento.support.DatosDePrueba;
import com.jayway.jsonpath.JsonPath;

// POST /api/yo/password, el 403 con debeCambiarPassword=true (decisión 15) y
// POST /api/usuarios/{id}/reset-password (solo ADMIN, sección 5).
class PasswordControllerTest extends ApiTest {

    private static final String NUEVA = "nueva-clave-123";
    private static final String TEMPORAL = "temporal-123";

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    JwtDecoder jwtDecoder;

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"" + email + "\", \"password\": \"" + password + "\"}"));
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mvc.perform(post("/api/auth/refresh").cookie(conCookieRefresh(refreshToken)));
    }

    private ResultActions cambiar(String accessToken, String actual, String nueva) throws Exception {
        return mvc.perform(post("/api/yo/password").with(conToken(accessToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"passwordActual\": \"" + actual + "\", \"passwordNueva\": \"" + nueva + "\"}"));
    }

    private ResultActions resetear(Usuario como, int usuarioId, String password) throws Exception {
        return mvc.perform(post("/api/usuarios/" + usuarioId + "/reset-password").with(conCredenciales(como))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\": \"" + password + "\"}"));
    }

    private static String campo(ResultActions resultado, String campo) throws Exception {
        return JsonPath.read(resultado.andReturn().getResponse().getContentAsString(), "$." + campo);
    }

    private Usuario conCambioPendiente(Usuario usuario) {
        usuario.setDebeCambiarPassword(true);
        return usuarios.save(usuario);
    }

    private Usuario admin() {
        return usuarios.save(new Usuario("Admin", "admin-password@test", "x", Rol.ADMIN, true));
    }

    private Usuario recargar(Usuario usuario) {
        return usuarios.findById(usuario.getId()).orElseThrow();
    }

    private void esperar403EnJson(ResultActions resultado) throws Exception {
        resultado.andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403));
    }

    // ---------- POST /api/yo/password ----------

    @Test
    void cambioCorrectoDevuelveUnParNuevoYElLoginFuncionaConLaNueva() throws Exception {
        Usuario entrenador = datos.entrenador();
        ResultActions sesion = login(entrenador.getEmail(), DatosDePrueba.PASSWORD).andExpect(status().isOk());
        String accessToken = campo(sesion, "accessToken");
        String refreshViejo = refreshTokenDeLaCookie(sesion);

        ResultActions cambio = cambiar(accessToken, DatosDePrueba.PASSWORD, NUEVA)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.expiraEn").value(900))
                .andExpect(jsonPath("$.refreshToken").doesNotExist());

        // La cookie nueva usa Path=/api/auth aunque la cree /api/yo/password (decisión 88).
        Cookie cookie = cookieRefresh(cambio);
        assertThat(cookie.getPath()).isEqualTo("/api/auth");
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getSecure()).isTrue();
        assertThat(cookie.getMaxAge()).isEqualTo(604800);
        mvc.perform(get("/api/yo").with(conToken(campo(cambio, "accessToken")))).andExpect(status().isOk());
        refresh(cookie.getValue()).andExpect(status().isOk());
        refresh(refreshViejo).andExpect(status().isUnauthorized());
        login(entrenador.getEmail(), NUEVA).andExpect(status().isOk());
        login(entrenador.getEmail(), DatosDePrueba.PASSWORD).andExpect(status().isUnauthorized());
        assertThat(passwordEncoder.matches(NUEVA, recargar(entrenador).getPasswordHash())).isTrue();
    }

    @Test
    void cambioConLaActualIncorrectaOLaNuevaCortaDa400SinCambiar() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());
        String accessToken = loginService.emitirToken(jugador.getId(), jugador.getRol());
        String hashAntes = jugador.getPasswordHash();

        cambiar(accessToken, "no-es-la-actual", NUEVA)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("La contraseña actual no es correcta."));
        cambiar(accessToken, DatosDePrueba.PASSWORD, "123456789")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La contraseña debe tener al menos 10 caracteres."));

        assertThat(recargar(jugador).getPasswordHash()).isEqualTo(hashAntes);
        login(jugador.getEmail(), DatosDePrueba.PASSWORD).andExpect(status().isOk());
    }

    @Test
    void cambioSinTokenDa401() throws Exception {
        mvc.perform(post("/api/yo/password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"passwordActual\": \"a\", \"passwordNueva\": \"b\"}"))
                .andExpect(status().isUnauthorized());
    }

    // ---------- debeCambiarPassword=true ----------

    @Test
    void conCambioPendienteSoloResponden403SalvoCambioYLogout() throws Exception {
        Usuario entrenador = conCambioPendiente(datos.entrenador());
        ResultActions sesion = login(entrenador.getEmail(), DatosDePrueba.PASSWORD).andExpect(status().isOk());
        String accessToken = campo(sesion, "accessToken");
        assertThat(jwtDecoder.decode(accessToken).getClaimAsBoolean("debeCambiarPassword")).isTrue();

        esperar403EnJson(mvc.perform(get("/api/yo").with(conToken(accessToken))));
        esperar403EnJson(mvc.perform(get("/api/jugadores").with(conToken(accessToken))));
        esperar403EnJson(mvc.perform(post("/api/codigos-invitacion").with(conToken(accessToken))));

        // El refresh sigue funcionando y conserva la restricción.
        ResultActions renovado = refresh(refreshTokenDeLaCookie(sesion)).andExpect(status().isOk());
        String accessRenovado = campo(renovado, "accessToken");
        esperar403EnJson(mvc.perform(get("/api/yo").with(conToken(accessRenovado))));

        // El logout responde.
        mvc.perform(post("/api/auth/logout").cookie(conCookieRefresh(refreshTokenDeLaCookie(renovado))))
                .andExpect(status().isNoContent());

        // El cambio responde y, con el token nuevo, vuelve el acceso.
        ResultActions cambio = cambiar(accessRenovado, DatosDePrueba.PASSWORD, NUEVA).andExpect(status().isOk());
        String accessNuevo = campo(cambio, "accessToken");
        assertThat(jwtDecoder.decode(accessNuevo).getClaims()).doesNotContainKey("debeCambiarPassword");
        mvc.perform(get("/api/yo").with(conToken(accessNuevo))).andExpect(status().isOk());
        mvc.perform(post("/api/codigos-invitacion").with(conToken(accessNuevo))).andExpect(status().isCreated());
        assertThat(recargar(entrenador).isDebeCambiarPassword()).isFalse();

        // Un login nuevo ya no trae la restricción.
        String accessDelLogin = campo(login(entrenador.getEmail(), NUEVA).andExpect(status().isOk()), "accessToken");
        mvc.perform(get("/api/yo").with(conToken(accessDelLogin))).andExpect(status().isOk());
    }

    // ---------- POST /api/usuarios/{id}/reset-password ----------

    @Test
    void elAdminReseteaLaContrasenaYElUsuarioDebeCambiarla() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());
        String refreshViejo = refreshTokenDeLaCookie(
                login(jugador.getEmail(), DatosDePrueba.PASSWORD).andExpect(status().isOk()));

        resetear(admin(), jugador.getId(), TEMPORAL)
                .andExpect(status().isNoContent())
                .andExpect(content().string(""))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));

        Usuario reseteado = recargar(jugador);
        assertThat(reseteado.isDebeCambiarPassword()).isTrue();
        assertThat(passwordEncoder.matches(TEMPORAL, reseteado.getPasswordHash())).isTrue();
        refresh(refreshViejo).andExpect(status().isUnauthorized());
        login(jugador.getEmail(), DatosDePrueba.PASSWORD).andExpect(status().isUnauthorized());

        String accessToken = campo(login(jugador.getEmail(), TEMPORAL).andExpect(status().isOk()), "accessToken");
        esperar403EnJson(mvc.perform(get("/api/yo").with(conToken(accessToken))));
        cambiar(accessToken, TEMPORAL, NUEVA).andExpect(status().isOk());
        assertThat(recargar(jugador).isDebeCambiarPassword()).isFalse();
    }

    @Test
    void resetDeEntrenadorOJugadorDa403SinCambiar() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario jugador = datos.jugadorDe(entrenador);
        String hashAntes = jugador.getPasswordHash();

        esperar403EnJson(resetear(entrenador, jugador.getId(), TEMPORAL));
        esperar403EnJson(resetear(jugador, entrenador.getId(), TEMPORAL));

        assertThat(recargar(jugador).getPasswordHash()).isEqualTo(hashAntes);
        assertThat(recargar(jugador).isDebeCambiarPassword()).isFalse();
    }

    @Test
    void resetDeUnUsuarioInexistenteDa404() throws Exception {
        resetear(admin(), 999_999, TEMPORAL)
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void resetConTemporalCortaDa400() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());

        resetear(admin(), jugador.getId(), "123456789")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La contraseña debe tener al menos 10 caracteres."));

        assertThat(recargar(jugador).isDebeCambiarPassword()).isFalse();
    }

    @Test
    void resetSinTokenDa401() throws Exception {
        mvc.perform(post("/api/usuarios/1/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\": \"" + TEMPORAL + "\"}"))
                .andExpect(status().isUnauthorized());
    }
}
