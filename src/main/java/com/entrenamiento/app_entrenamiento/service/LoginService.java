package com.entrenamiento.app_entrenamiento.service;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import com.entrenamiento.app_entrenamiento.dto.LoginRequest;
import com.entrenamiento.app_entrenamiento.dto.LoginResponse;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.JwtAUsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;

// Login con email y contraseña: devuelve un access token JWT de 15 minutos
// (sección 3, decisión 57) con el id del usuario (sub) y su rol, y un refresh
// token de 7 días (decisión 8). Renovación con rotación y logout. Si el
// usuario debe cambiar la contraseña, el access token lo dice en un claim
// (decisión 15).
@Service
public class LoginService {

    public static final Duration DURACION_ACCESO = Duration.ofMinutes(15);
    public static final String TIPO = "Bearer";

    // El cuerpo de la respuesta y, aparte, el refresh token, que el controller
    // pone en la cookie (decisión 92).
    public record Sesion(LoginResponse respuesta, String refreshToken) {
    }

    private final AuthenticationManager authenticationManager;
    private final JwtEncoder jwtEncoder;
    private final RefreshTokenService refreshTokenService;
    private final UsuarioRepository usuarioRepository;
    private final BloqueoService bloqueoService;
    private final SuscripcionPushService suscripcionesPush;

    public LoginService(
            AuthenticationManager authenticationManager,
            JwtEncoder jwtEncoder,
            RefreshTokenService refreshTokenService,
            UsuarioRepository usuarioRepository,
            BloqueoService bloqueoService,
            SuscripcionPushService suscripcionesPush) {
        this.authenticationManager = authenticationManager;
        this.jwtEncoder = jwtEncoder;
        this.refreshTokenService = refreshTokenService;
        this.usuarioRepository = usuarioRepository;
        this.bloqueoService = bloqueoService;
        this.suscripcionesPush = suscripcionesPush;
    }

    // Credenciales incorrectas, usuario inexistente, inactivo o bloqueado lanzan
    // AuthenticationException, sin distinguir el motivo. Una contraseña
    // incorrecta suma un intento fallido; un login correcto los reinicia (decisión 9).
    // El email se normaliza como en el alta (trim y minúsculas): el teclado del
    // celular suele poner la primera letra en mayúscula.
    public Sesion login(LoginRequest request) throws AuthenticationException {
        String email = normalizarEmail(request.email());
        UsuarioPrincipal principal;
        try {
            principal = (UsuarioPrincipal) authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(email, request.password()))
                    .getPrincipal();
        } catch (BadCredentialsException e) {
            bloqueoService.registrarFallo(email);
            throw e;
        }
        UsuarioAutenticado usuario = principal.usuarioAutenticado();
        bloqueoService.registrarExito(usuario.id());
        boolean debeCambiarPassword = usuarioRepository.findById(usuario.id())
                .map(Usuario::isDebeCambiarPassword)
                .orElse(false);
        return respuesta(usuario.id(), usuario.rol(), debeCambiarPassword, refreshTokenService.emitir(usuario.id()));
    }

    // Rota el refresh token y devuelve un par nuevo. Vacío si el token no sirve
    // (inexistente, vencido, revocado o de un usuario inactivo).
    public Optional<Sesion> renovar(String refreshToken) {
        return refreshTokenService.rotar(refreshToken)
                .map(rotacion -> respuesta(rotacion.usuarioId(), rotacion.rol(),
                        rotacion.debeCambiarPassword(), rotacion.refreshToken()));
    }

    // Par nuevo después de cambiar la contraseña: ya sin el claim.
    public Sesion nuevaSesion(int usuarioId, Rol rol) {
        return respuesta(usuarioId, rol, false, refreshTokenService.emitir(usuarioId));
    }

    private static String normalizarEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    // Con el endpoint push de este celular, borra su suscripción si es del dueño
    // del refresh token (T144, decisión 159). Sin token válido no borra nada.
    public void logout(String refreshToken, String endpointPush) {
        if (endpointPush != null) {
            refreshTokenService.usuarioDe(refreshToken)
                    .ifPresent(usuarioId -> suscripcionesPush.borrarDelUsuarioPorEndpoint(usuarioId, endpointPush));
        }
        refreshTokenService.revocar(refreshToken);
    }

    private Sesion respuesta(int usuarioId, Rol rol, boolean debeCambiarPassword, String refreshToken) {
        return new Sesion(new LoginResponse(emitirToken(usuarioId, rol, debeCambiarPassword), TIPO,
                DURACION_ACCESO.toSeconds()), refreshToken);
    }

    public String emitirToken(int usuarioId, Rol rol) {
        return emitirToken(usuarioId, rol, false);
    }

    // El claim debeCambiarPassword va solo cuando es true.
    public String emitirToken(int usuarioId, Rol rol, boolean debeCambiarPassword) {
        Instant ahora = Instant.now();
        JwtClaimsSet.Builder builder = JwtClaimsSet.builder()
                .subject(String.valueOf(usuarioId))
                .claim(JwtAUsuarioPrincipal.CLAIM_ROL, rol.name())
                .issuedAt(ahora)
                .expiresAt(ahora.plus(DURACION_ACCESO));
        if (debeCambiarPassword) {
            builder.claim(JwtAUsuarioPrincipal.CLAIM_DEBE_CAMBIAR_PASSWORD, true);
        }
        JwtClaimsSet claims = builder.build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
