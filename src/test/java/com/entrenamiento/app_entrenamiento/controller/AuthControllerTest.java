package com.entrenamiento.app_entrenamiento.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.ResultActions;

import com.entrenamiento.app_entrenamiento.model.RefreshToken;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.RefreshTokenRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.service.RefreshTokenService;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.entrenamiento.app_entrenamiento.support.DatosDePrueba;
import com.jayway.jsonpath.JsonPath;

// POST /api/auth/login, /refresh y /logout, y validación del access token en /api/**.
class AuthControllerTest extends ApiTest {

    private static final String DETALLE_LOGIN_FALLIDO = "Email o contraseña incorrectos";

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    JwtEncoder jwtEncoder;

    @Autowired
    JwtDecoder jwtDecoder;

    @Autowired
    RefreshTokenRepository refreshTokens;

    @Autowired
    RefreshTokenService refreshTokenService;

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

    private ResultActions logout(String refreshToken) throws Exception {
        return mvc.perform(post("/api/auth/logout")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\": \"" + refreshToken + "\"}"));
    }

    private static String campo(ResultActions resultado, String campo) throws Exception {
        return JsonPath.read(resultado.andReturn().getResponse().getContentAsString(), "$." + campo);
    }

    // Login correcto y su refresh token.
    private String refreshTokenDelLogin(Usuario usuario) throws Exception {
        return campo(login(usuario.getEmail(), DatosDePrueba.PASSWORD).andExpect(status().isOk()), "refreshToken");
    }

    private void esperar401EnJson(ResultActions resultado) throws Exception {
        resultado.andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
    }

    // Login

    @Test
    void loginCorrectoDevuelveTokenDe15MinutosConIdYRol() throws Exception {
        Usuario entrenador = datos.entrenador();

        String json = login(entrenador.getEmail(), DatosDePrueba.PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.expiraEn").value(900))
                .andReturn().getResponse().getContentAsString();

        Jwt token = jwtDecoder.decode(JsonPath.read(json, "$.accessToken"));
        assertThat(token.getSubject()).isEqualTo(String.valueOf(entrenador.getId()));
        assertThat(token.getClaimAsString("rol")).isEqualTo("ENTRENADOR");
        assertThat(Duration.between(token.getIssuedAt(), token.getExpiresAt())).isEqualTo(Duration.ofMinutes(15));
    }

    @Test
    void elTokenDelLoginAutenticaEnLaApi() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());
        String json = login(jugador.getEmail(), DatosDePrueba.PASSWORD)
                .andReturn().getResponse().getContentAsString();

        mvc.perform(get("/api/yo").with(conToken(JsonPath.read(json, "$.accessToken"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(jugador.getId()))
                .andExpect(jsonPath("$.rol").value("JUGADOR"));
    }

    @Test
    void elEmailDelLoginNoDistingueMayusculasNiEspacios() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());
        String json = login("  " + jugador.getEmail().toUpperCase() + " ", DatosDePrueba.PASSWORD)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        Jwt token = jwtDecoder.decode(JsonPath.read(json, "$.accessToken"));
        assertThat(token.getSubject()).isEqualTo(String.valueOf(jugador.getId()));
    }

    @Test
    void contrasenaIncorrectaDa401() throws Exception {
        esperar401EnJson(login(datos.entrenador().getEmail(), "incorrecta")
                .andExpect(jsonPath("$.detail").value(DETALLE_LOGIN_FALLIDO)));
    }

    @Test
    void emailInexistenteDa401() throws Exception {
        esperar401EnJson(login("nadie@test", DatosDePrueba.PASSWORD)
                .andExpect(jsonPath("$.detail").value(DETALLE_LOGIN_FALLIDO)));
    }

    @Test
    void usuarioInactivoDa401SinDecirElMotivo() throws Exception {
        Usuario inactivo = usuarios.save(new Usuario(
                "inactivo", "inactivo-login@test",
                passwordEncoder.encode(DatosDePrueba.PASSWORD), Rol.JUGADOR, false));

        esperar401EnJson(login(inactivo.getEmail(), DatosDePrueba.PASSWORD)
                .andExpect(jsonPath("$.detail").value(DETALLE_LOGIN_FALLIDO)));
    }

    // Refresh token y logout

    @Test
    void loginDevuelveRefreshTokenDe7DiasYEnLaBaseSoloQuedaSuHash() throws Exception {
        Usuario entrenador = datos.entrenador();

        String valor = refreshTokenDelLogin(entrenador);

        assertThat(valor).isNotBlank();
        List<RefreshToken> guardados = refreshTokens.findByUsuarioId(entrenador.getId());
        assertThat(guardados).singleElement().satisfies(token -> {
            assertThat(token.getTokenHash()).isEqualTo(RefreshTokenService.hash(valor)).isNotEqualTo(valor);
            assertThat(token.isRevocado()).isFalse();
            assertThat(Duration.between(token.getCreadoEn(), token.getVenceEn())).isEqualTo(Duration.ofDays(7));
        });
    }

    @Test
    void refreshDevuelveUnParNuevoCuyoAccessTokenSirve() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());
        String viejo = refreshTokenDelLogin(jugador);

        ResultActions resultado = refresh(viejo)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.expiraEn").value(900));

        assertThat(campo(resultado, "refreshToken")).isNotBlank().isNotEqualTo(viejo);
        mvc.perform(get("/api/yo").with(conToken(campo(resultado, "accessToken"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(jugador.getId()))
                .andExpect(jsonPath("$.rol").value("JUGADOR"));
    }

    @Test
    void refreshRotaElNuevoSirveYElViejoNo() throws Exception {
        String viejo = refreshTokenDelLogin(datos.entrenador());
        String nuevo = campo(refresh(viejo).andExpect(status().isOk()), "refreshToken");

        refresh(nuevo).andExpect(status().isOk());
        esperar401EnJson(refresh(viejo));
    }

    @Test
    void reutilizarUnoYaUsadoRevocaTodosLosDelUsuario() throws Exception {
        Usuario entrenador = datos.entrenador();
        String sesionA = refreshTokenDelLogin(entrenador);
        String sesionB = refreshTokenDelLogin(entrenador);
        String nuevoA = campo(refresh(sesionA).andExpect(status().isOk()), "refreshToken");

        esperar401EnJson(refresh(sesionA));

        assertThat(refreshTokens.findByUsuarioId(entrenador.getId()))
                .hasSize(3)
                .allMatch(RefreshToken::isRevocado);
        esperar401EnJson(refresh(nuevoA));
        esperar401EnJson(refresh(sesionB));
    }

    @Test
    void refreshTokenVencidoDa401() throws Exception {
        Usuario entrenador = datos.entrenador();
        String valor = "refresh-vencido-" + entrenador.getId();
        Instant ahora = Instant.now();
        refreshTokens.save(new RefreshToken(entrenador, RefreshTokenService.hash(valor),
                ahora.minus(Duration.ofDays(8)), ahora.minus(Duration.ofDays(1))));

        esperar401EnJson(refresh(valor));
    }

    @Test
    void refreshTokenInexistenteDa401() throws Exception {
        esperar401EnJson(refresh("no-existe"));
    }

    @Test
    void refreshSinTokenDa401() throws Exception {
        esperar401EnJson(mvc.perform(post("/api/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")));
    }

    @Test
    void refreshTokenDeUsuarioInactivoDa401() throws Exception {
        Usuario inactivo = usuarios.save(new Usuario(
                "inactivo", "inactivo-refresh@test",
                passwordEncoder.encode(DatosDePrueba.PASSWORD), Rol.JUGADOR, false));
        String valor = refreshTokenService.emitir(inactivo.getId());

        esperar401EnJson(refresh(valor));
    }

    // Un jugador que desactiva su entrenador (decisión 82) no hace login, sus
    // refresh tokens quedan revocados y no renueva. Reactivado, vuelve a entrar.
    @Test
    void unJugadorDesactivadoNoHaceLoginNiRenuevaHastaReactivarlo() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario jugador = datos.jugadorDe(entrenador);
        String valor = refreshTokenDelLogin(jugador);

        mvc.perform(post("/api/jugadores/" + jugador.getId() + "/desactivar").with(conCredenciales(entrenador)))
                .andExpect(status().isOk());

        assertThat(refreshTokens.findByUsuarioId(jugador.getId())).allMatch(RefreshToken::isRevocado);
        esperar401EnJson(login(jugador.getEmail(), DatosDePrueba.PASSWORD)
                .andExpect(jsonPath("$.detail").value(DETALLE_LOGIN_FALLIDO)));
        esperar401EnJson(refresh(valor));

        mvc.perform(post("/api/jugadores/" + jugador.getId() + "/reactivar").with(conCredenciales(entrenador)))
                .andExpect(status().isOk());
        String nuevo = refreshTokenDelLogin(jugador);
        refresh(nuevo).andExpect(status().isOk());
    }

    // Un entrenador que el ADMIN da de baja (decisión 83) no hace login, sus
    // refresh tokens quedan revocados y no renueva. Reactivado, vuelve a entrar.
    @Test
    void unEntrenadorDadoDeBajaNoHaceLoginNiRenuevaHastaReactivarlo() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario admin = usuarios.save(new Usuario("Admin", "admin-auth-baja@test", "x", Rol.ADMIN, true));
        String valor = refreshTokenDelLogin(entrenador);

        mvc.perform(post("/api/entrenadores/" + entrenador.getId() + "/desactivar").with(conCredenciales(admin)))
                .andExpect(status().isOk());

        assertThat(refreshTokens.findByUsuarioId(entrenador.getId())).allMatch(RefreshToken::isRevocado);
        esperar401EnJson(login(entrenador.getEmail(), DatosDePrueba.PASSWORD)
                .andExpect(jsonPath("$.detail").value(DETALLE_LOGIN_FALLIDO)));
        esperar401EnJson(refresh(valor));

        mvc.perform(post("/api/entrenadores/" + entrenador.getId() + "/reactivar").with(conCredenciales(admin)))
                .andExpect(status().isOk());
        String nuevo = refreshTokenDelLogin(entrenador);
        refresh(nuevo).andExpect(status().isOk());
    }

    @Test
    void logoutRevocaElRefreshToken() throws Exception {
        String valor = refreshTokenDelLogin(datos.entrenador());

        logout(valor)
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        assertThat(refreshTokens.findByTokenHash(RefreshTokenService.hash(valor)))
                .get().matches(RefreshToken::isRevocado);
        esperar401EnJson(refresh(valor));
    }

    @Test
    void logoutConTokenInexistenteDa204() throws Exception {
        logout("no-existe").andExpect(status().isNoContent());
    }

    // Validación del token

    @Test
    void tokenVencidoDa401() throws Exception {
        Usuario entrenador = datos.entrenador();
        Instant hace20Minutos = Instant.now().minus(Duration.ofMinutes(20));
        String vencido = firmar(jwtEncoder, entrenador, hace20Minutos, hace20Minutos.plus(Duration.ofMinutes(15)));

        esperar401EnJson(mvc.perform(get("/api/yo").with(conToken(vencido))));
    }

    @Test
    void tokenFirmadoConOtroSecretoDa401() throws Exception {
        Usuario entrenador = datos.entrenador();
        JwtEncoder otroEncoder = NimbusJwtEncoder.withSecretKey(new SecretKeySpec(
                "otro-secreto-de-32-bytes-o-mas-para-hs256".getBytes(StandardCharsets.UTF_8), "HmacSHA256"))
                .algorithm(MacAlgorithm.HS256).build();
        Instant ahora = Instant.now();
        String malFirmado = firmar(otroEncoder, entrenador, ahora, ahora.plus(Duration.ofMinutes(15)));

        esperar401EnJson(mvc.perform(get("/api/yo").with(conToken(malFirmado))));
    }

    @Test
    void tokenSinPrefijoBearerDa401() throws Exception {
        Usuario entrenador = datos.entrenador();
        String token = loginService.emitirToken(entrenador.getId(), entrenador.getRol());

        esperar401EnJson(mvc.perform(get("/api/yo").header("Authorization", token)));
    }

    @Test
    void httpBasicConCredencialesValidasDa401() throws Exception {
        esperar401EnJson(mvc.perform(get("/api/yo")
                .with(httpBasic(datos.entrenador().getEmail(), DatosDePrueba.PASSWORD))));
    }

    private static String firmar(JwtEncoder encoder, Usuario usuario, Instant emitido, Instant vence) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(String.valueOf(usuario.getId()))
                .claim("rol", usuario.getRol().name())
                .issuedAt(emitido)
                .expiresAt(vence)
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
