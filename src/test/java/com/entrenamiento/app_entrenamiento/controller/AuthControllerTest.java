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
import org.springframework.mock.web.MockCookie;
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
import com.entrenamiento.app_entrenamiento.model.SuscripcionPush;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.RefreshTokenRepository;
import com.entrenamiento.app_entrenamiento.repository.SuscripcionPushRepository;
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

    @Autowired
    SuscripcionPushRepository suscripcionesPush;

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"" + email + "\", \"password\": \"" + password + "\"}"));
    }

    // Refresh con el token en la cookie (decisión 88).
    private ResultActions refresh(String refreshToken) throws Exception {
        return mvc.perform(post("/api/auth/refresh").cookie(conCookieRefresh(refreshToken)));
    }

    private ResultActions logout(String refreshToken) throws Exception {
        return mvc.perform(post("/api/auth/logout").cookie(conCookieRefresh(refreshToken)));
    }

    private static String campo(ResultActions resultado, String campo) throws Exception {
        return JsonPath.read(resultado.andReturn().getResponse().getContentAsString(), "$." + campo);
    }

    // Login correcto y el refresh token de su cookie.
    private String refreshTokenDelLogin(Usuario usuario) throws Exception {
        return refreshTokenDeLaCookie(login(usuario.getEmail(), DatosDePrueba.PASSWORD).andExpect(status().isOk()));
    }

    // Atributos de la cookie de la decisión 88.
    private static void esperarCookieNueva(ResultActions resultado) {
        MockCookie cookie = (MockCookie) cookieRefresh(resultado);
        assertThat(cookie.getValue()).isNotBlank();
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getSecure()).isTrue();
        assertThat(cookie.getSameSite()).isEqualTo("Strict");
        assertThat(cookie.getPath()).isEqualTo("/api/auth");
        assertThat(cookie.getMaxAge()).isEqualTo(604800);
    }

    // Cookie borrada: vacía, Max-Age=0 y la misma ruta (decisión 92).
    private static void esperarCookieBorrada(ResultActions resultado) {
        MockCookie cookie = (MockCookie) cookieRefresh(resultado);
        assertThat(cookie.getValue()).isEmpty();
        assertThat(cookie.getMaxAge()).isZero();
        assertThat(cookie.getPath()).isEqualTo("/api/auth");
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getSecure()).isTrue();
        assertThat(cookie.getSameSite()).isEqualTo("Strict");
    }

    private void esperar401EnJson(ResultActions resultado) throws Exception {
        resultado.andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
    }

    private void esperar401DeRefresh(ResultActions resultado) throws Exception {
        esperar401EnJson(resultado.andExpect(jsonPath("$.detail").value("Refresh token inválido")));
        esperarCookieBorrada(resultado);
    }

    // Login

    @Test
    void loginDejaLaCookieConSusAtributosYElCuerpoSinRefreshToken() throws Exception {
        ResultActions resultado = login(datos.entrenador().getEmail(), DatosDePrueba.PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").doesNotExist());

        esperarCookieNueva(resultado);
    }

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
    void laCookieDelLoginTraeUnRefreshTokenDe7DiasYEnLaBaseSoloQuedaSuHash() throws Exception {
        Usuario entrenador = datos.entrenador();

        String valor = refreshTokenDelLogin(entrenador);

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
                .andExpect(jsonPath("$.expiraEn").value(900))
                .andExpect(jsonPath("$.refreshToken").doesNotExist());

        esperarCookieNueva(resultado);
        assertThat(refreshTokenDeLaCookie(resultado)).isNotEqualTo(viejo);
        mvc.perform(get("/api/yo").with(conToken(campo(resultado, "accessToken"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(jugador.getId()))
                .andExpect(jsonPath("$.rol").value("JUGADOR"));
    }

    @Test
    void refreshRotaElNuevoSirveYElViejoNo() throws Exception {
        String viejo = refreshTokenDelLogin(datos.entrenador());
        String nuevo = refreshTokenDeLaCookie(refresh(viejo).andExpect(status().isOk()));

        refresh(nuevo).andExpect(status().isOk());
        esperar401DeRefresh(refresh(viejo));
    }

    @Test
    void reutilizarUnoYaUsadoRevocaTodosLosDelUsuario() throws Exception {
        Usuario entrenador = datos.entrenador();
        String sesionA = refreshTokenDelLogin(entrenador);
        String sesionB = refreshTokenDelLogin(entrenador);
        String nuevoA = refreshTokenDeLaCookie(refresh(sesionA).andExpect(status().isOk()));

        esperar401DeRefresh(refresh(sesionA));

        assertThat(refreshTokens.findByUsuarioId(entrenador.getId()))
                .hasSize(3)
                .allMatch(RefreshToken::isRevocado);
        esperar401DeRefresh(refresh(nuevoA));
        esperar401DeRefresh(refresh(sesionB));
    }

    @Test
    void refreshTokenVencidoDa401() throws Exception {
        Usuario entrenador = datos.entrenador();
        String valor = "refresh-vencido-" + entrenador.getId();
        Instant ahora = Instant.now();
        refreshTokens.save(new RefreshToken(entrenador, RefreshTokenService.hash(valor),
                ahora.minus(Duration.ofDays(8)), ahora.minus(Duration.ofDays(1))));

        esperar401DeRefresh(refresh(valor));
    }

    @Test
    void refreshTokenInexistenteDa401() throws Exception {
        esperar401DeRefresh(refresh("no-existe"));
    }

    @Test
    void refreshSinCookieDa401YBorraLaCookie() throws Exception {
        esperar401DeRefresh(mvc.perform(post("/api/auth/refresh")));
    }

    // El formato anterior a la decisión 88 (token en el cuerpo) ya no sirve:
    // el cuerpo se ignora.
    @Test
    void refreshConElTokenSoloEnElCuerpoDa401() throws Exception {
        String valor = refreshTokenDelLogin(datos.entrenador());

        esperar401DeRefresh(mvc.perform(post("/api/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\": \"" + valor + "\"}")));
        refresh(valor).andExpect(status().isOk());
    }

    // Con la cookie, un cuerpo con refreshToken se ignora y no da 400.
    @Test
    void refreshIgnoraUnCuerpoConOtroToken() throws Exception {
        String valor = refreshTokenDelLogin(datos.entrenador());

        mvc.perform(post("/api/auth/refresh").cookie(conCookieRefresh(valor))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\": \"otro\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void refreshTokenDeUsuarioInactivoDa401() throws Exception {
        Usuario inactivo = usuarios.save(new Usuario(
                "inactivo", "inactivo-refresh@test",
                passwordEncoder.encode(DatosDePrueba.PASSWORD), Rol.JUGADOR, false));
        String valor = refreshTokenService.emitir(inactivo.getId());

        esperar401DeRefresh(refresh(valor));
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
        esperar401DeRefresh(refresh(valor));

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
        esperar401DeRefresh(refresh(valor));

        mvc.perform(post("/api/entrenadores/" + entrenador.getId() + "/reactivar").with(conCredenciales(admin)))
                .andExpect(status().isOk());
        String nuevo = refreshTokenDelLogin(entrenador);
        refresh(nuevo).andExpect(status().isOk());
    }

    @Test
    void logoutPorCookieRevocaElRefreshTokenYBorraLaCookie() throws Exception {
        String valor = refreshTokenDelLogin(datos.entrenador());

        ResultActions resultado = logout(valor)
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        esperarCookieBorrada(resultado);
        assertThat(refreshTokens.findByTokenHash(RefreshTokenService.hash(valor)))
                .get().matches(RefreshToken::isRevocado);
        esperar401DeRefresh(refresh(valor));
    }

    @Test
    void logoutConTokenInexistenteDa204() throws Exception {
        esperarCookieBorrada(logout("no-existe").andExpect(status().isNoContent()));
    }

    @Test
    void logoutSinCookieDa204YBorraLaCookie() throws Exception {
        esperarCookieBorrada(mvc.perform(post("/api/auth/logout")).andExpect(status().isNoContent()));
    }

    // El cuerpo se ignora: un token en el cuerpo no se revoca.
    @Test
    void logoutConElTokenSoloEnElCuerpoNoLoRevoca() throws Exception {
        String valor = refreshTokenDelLogin(datos.entrenador());

        mvc.perform(post("/api/auth/logout")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\": \"" + valor + "\"}"))
                .andExpect(status().isNoContent());

        refresh(valor).andExpect(status().isOk());
    }

    // Logout con la suscripción push de este celular (T144, decisión 159)

    private static final String ENDPOINT_PUSH = "https://push.ejemplo.test/send/logout";

    private void suscribirPush(Usuario usuario) {
        suscripcionesPush.save(new SuscripcionPush(usuario.getId(), ENDPOINT_PUSH, "p256dh", "auth", Instant.now()));
    }

    private ResultActions logoutConEndpoint(String refreshToken) throws Exception {
        return mvc.perform(post("/api/auth/logout").cookie(conCookieRefresh(refreshToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"endpointPush\": \"" + ENDPOINT_PUSH + "\"}"));
    }

    @Test
    void logoutConElEndpointPushBorraLaSuscripcionDeEseUsuario() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());
        suscribirPush(jugador);
        String valor = refreshTokenDelLogin(jugador);

        esperarCookieBorrada(logoutConEndpoint(valor).andExpect(status().isNoContent()));

        assertThat(suscripcionesPush.findByEndpoint(ENDPOINT_PUSH)).isEmpty();
        assertThat(refreshTokens.findByTokenHash(RefreshTokenService.hash(valor)))
                .get().matches(RefreshToken::isRevocado);
    }

    @Test
    void logoutConElEndpointPushDeOtroUsuarioNoLaBorra() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario jugador = datos.jugadorDe(entrenador);
        suscribirPush(jugador);
        String valor = refreshTokenDelLogin(entrenador);

        logoutConEndpoint(valor).andExpect(status().isNoContent());

        assertThat(suscripcionesPush.findByEndpoint(ENDPOINT_PUSH)).isPresent();
    }

    @Test
    void logoutSinCookieNoBorraLaSuscripcionPush() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());
        suscribirPush(jugador);

        mvc.perform(post("/api/auth/logout").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"endpointPush\": \"" + ENDPOINT_PUSH + "\"}"))
                .andExpect(status().isNoContent());
        logoutConEndpoint("no-existe").andExpect(status().isNoContent());

        assertThat(suscripcionesPush.findByEndpoint(ENDPOINT_PUSH)).isPresent();
    }

    @Test
    void logoutSinCuerpoSigueRevocandoYNoTocaLaSuscripcionPush() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());
        suscribirPush(jugador);
        String valor = refreshTokenDelLogin(jugador);

        logout(valor).andExpect(status().isNoContent());

        assertThat(suscripcionesPush.findByEndpoint(ENDPOINT_PUSH)).isPresent();
        assertThat(refreshTokens.findByTokenHash(RefreshTokenService.hash(valor)))
                .get().matches(RefreshToken::isRevocado);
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
