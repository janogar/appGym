package com.entrenamiento.app_entrenamiento.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.service.BloqueoService;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.entrenamiento.app_entrenamiento.support.DatosDePrueba;
import com.jayway.jsonpath.JsonPath;

// Bloqueo automático por logins fallidos y bloqueo manual del ADMIN (decisión 9):
// un usuario bloqueado no hace login ni renueva tokens (sección 3).
class BloqueoControllerTest extends ApiTest {

    private static final String DETALLE_LOGIN_FALLIDO = "Email o contraseña incorrectos";

    @Autowired
    UsuarioRepository usuarios;

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"" + email + "\", \"password\": \"" + password + "\"}"));
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mvc.perform(post("/api/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\": \"" + refreshToken + "\"}"));
    }

    private String refreshTokenDelLogin(Usuario usuario) throws Exception {
        String json = login(usuario.getEmail(), DatosDePrueba.PASSWORD)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.refreshToken");
    }

    private void loginFallido(Usuario usuario) throws Exception {
        login(usuario.getEmail(), "no-es-la-clave")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value(DETALLE_LOGIN_FALLIDO));
    }

    private void bloquearConFallos(Usuario usuario) throws Exception {
        for (int i = 0; i < BloqueoService.INTENTOS_MAXIMOS; i++) {
            loginFallido(usuario);
        }
    }

    private Usuario recargar(Usuario usuario) {
        return usuarios.findById(usuario.getId()).orElseThrow();
    }

    private Usuario admin() {
        return usuarios.save(new Usuario("Admin", "admin-bloqueos@test", "x", Rol.ADMIN, true));
    }

    private ResultActions bloquear(Usuario como, int usuarioId) throws Exception {
        return mvc.perform(post("/api/usuarios/" + usuarioId + "/bloquear").with(conCredenciales(como)));
    }

    private ResultActions desbloquear(Usuario como, int usuarioId) throws Exception {
        return mvc.perform(post("/api/usuarios/" + usuarioId + "/desbloquear").with(conCredenciales(como)));
    }

    // ---------- Bloqueo automático ----------

    @Test
    void cincoFallosSeguidosBloqueanAunqueDespuesLaClaveSeaCorrecta() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());

        bloquearConFallos(jugador);

        Usuario bloqueado = recargar(jugador);
        assertThat(bloqueado.estaBloqueado(Instant.now())).isTrue();
        assertThat(bloqueado.getBloqueadoHasta()).isAfter(Instant.now().plus(Duration.ofMinutes(14)));

        login(jugador.getEmail(), DatosDePrueba.PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value(DETALLE_LOGIN_FALLIDO));
        // Los intentos mientras está bloqueado no suman.
        loginFallido(jugador);
        assertThat(recargar(jugador).getIntentosFallidos()).isZero();
    }

    @Test
    void unFalloConElEmailEnMayusculasTambienCuenta() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());

        login(jugador.getEmail().toUpperCase(), "no-es-la-clave")
                .andExpect(status().isUnauthorized());

        assertThat(recargar(jugador).getIntentosFallidos()).isEqualTo(1);
    }

    @Test
    void alVencerElBloqueoVuelveAEntrar() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());
        bloquearConFallos(jugador);

        Usuario bloqueado = recargar(jugador);
        bloqueado.setBloqueadoHasta(Instant.now().minusSeconds(1));
        usuarios.save(bloqueado);

        login(jugador.getEmail(), DatosDePrueba.PASSWORD).andExpect(status().isOk());
        assertThat(recargar(jugador).getBloqueadoHasta()).isNull();
    }

    @Test
    void unLoginCorrectoReiniciaElContador() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());
        for (int i = 0; i < BloqueoService.INTENTOS_MAXIMOS - 1; i++) {
            loginFallido(jugador);
        }
        assertThat(recargar(jugador).getIntentosFallidos()).isEqualTo(BloqueoService.INTENTOS_MAXIMOS - 1);

        login(jugador.getEmail(), DatosDePrueba.PASSWORD).andExpect(status().isOk());
        assertThat(recargar(jugador).getIntentosFallidos()).isZero();

        // Un fallo más no bloquea: el conteo empezó de nuevo.
        loginFallido(jugador);
        login(jugador.getEmail(), DatosDePrueba.PASSWORD).andExpect(status().isOk());
    }

    @Test
    void unEmailInexistenteDa401SinErrores() throws Exception {
        for (int i = 0; i < BloqueoService.INTENTOS_MAXIMOS + 1; i++) {
            login("nadie-bloqueos@test", "no-es-la-clave")
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.detail").value(DETALLE_LOGIN_FALLIDO));
        }
    }

    @Test
    void unUsuarioBloqueadoPorFallosNoRenuevaElToken() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());
        String refreshToken = refreshTokenDelLogin(jugador);

        bloquearConFallos(jugador);

        refresh(refreshToken).andExpect(status().isUnauthorized());
    }

    // ---------- Bloqueo manual ----------

    @Test
    void elAdminBloqueaYElUsuarioNoHaceLoginNiRenueva() throws Exception {
        Usuario entrenador = datos.entrenador();
        String refreshToken = refreshTokenDelLogin(entrenador);

        bloquear(admin(), entrenador.getId())
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        assertThat(recargar(entrenador).isBloqueoManual()).isTrue();
        login(entrenador.getEmail(), DatosDePrueba.PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value(DETALLE_LOGIN_FALLIDO));
        refresh(refreshToken).andExpect(status().isUnauthorized());
    }

    @Test
    void bloquearDosVecesYDesbloquearDevuelveElAcceso() throws Exception {
        Usuario admin = admin();
        Usuario entrenador = datos.entrenador();

        bloquear(admin, entrenador.getId()).andExpect(status().isNoContent());
        bloquear(admin, entrenador.getId()).andExpect(status().isNoContent());
        desbloquear(admin, entrenador.getId()).andExpect(status().isNoContent());

        assertThat(recargar(entrenador).isBloqueoManual()).isFalse();
        login(entrenador.getEmail(), DatosDePrueba.PASSWORD).andExpect(status().isOk());
        desbloquear(admin, entrenador.getId()).andExpect(status().isNoContent());
    }

    @Test
    void desbloquearLevantaUnBloqueoAutomaticoVigente() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());
        bloquearConFallos(jugador);

        desbloquear(admin(), jugador.getId()).andExpect(status().isNoContent());

        Usuario desbloqueado = recargar(jugador);
        assertThat(desbloqueado.getBloqueadoHasta()).isNull();
        assertThat(desbloqueado.getIntentosFallidos()).isZero();
        login(jugador.getEmail(), DatosDePrueba.PASSWORD).andExpect(status().isOk());
    }

    @Test
    void bloquearYDesbloquearDeEntrenadorOJugadorDan403() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario jugador = datos.jugadorDe(entrenador);

        bloquear(entrenador, jugador.getId()).andExpect(status().isForbidden());
        bloquear(jugador, entrenador.getId()).andExpect(status().isForbidden());
        desbloquear(entrenador, jugador.getId()).andExpect(status().isForbidden());
        desbloquear(jugador, entrenador.getId()).andExpect(status().isForbidden());

        assertThat(recargar(jugador).isBloqueoManual()).isFalse();
        assertThat(recargar(entrenador).isBloqueoManual()).isFalse();
    }

    @Test
    void bloquearODesbloquearUnInexistenteDa404() throws Exception {
        Usuario admin = admin();

        bloquear(admin, 999_999)
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        desbloquear(admin, 999_999).andExpect(status().isNotFound());
    }

    @Test
    void elAdminNoPuedeBloquearseASiMismo() throws Exception {
        Usuario admin = admin();

        bloquear(admin, admin.getId())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("No podés bloquearte a vos mismo."));

        assertThat(recargar(admin).isBloqueoManual()).isFalse();
    }

    @Test
    void bloquearYDesbloquearSinTokenDan401() throws Exception {
        mvc.perform(post("/api/usuarios/1/bloquear")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/usuarios/1/desbloquear")).andExpect(status().isUnauthorized());
    }
}
