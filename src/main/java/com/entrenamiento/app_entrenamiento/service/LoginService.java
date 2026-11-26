package com.entrenamiento.app_entrenamiento.service;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import org.springframework.security.authentication.AuthenticationManager;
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
import com.entrenamiento.app_entrenamiento.security.JwtAUsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;

// Login con email y contraseña: devuelve un access token JWT de 15 minutos
// (sección 3, decisión 57) con el id del usuario (sub) y su rol, y un refresh
// token de 7 días (decisión 8). Renovación con rotación y logout.
@Service
public class LoginService {

    public static final Duration DURACION_ACCESO = Duration.ofMinutes(15);
    public static final String TIPO = "Bearer";

    private final AuthenticationManager authenticationManager;
    private final JwtEncoder jwtEncoder;
    private final RefreshTokenService refreshTokenService;

    public LoginService(
            AuthenticationManager authenticationManager,
            JwtEncoder jwtEncoder,
            RefreshTokenService refreshTokenService) {
        this.authenticationManager = authenticationManager;
        this.jwtEncoder = jwtEncoder;
        this.refreshTokenService = refreshTokenService;
    }

    // Credenciales incorrectas, usuario inexistente o inactivo lanzan
    // AuthenticationException, sin distinguir el motivo.
    public LoginResponse login(LoginRequest request) throws AuthenticationException {
        UsuarioPrincipal principal = (UsuarioPrincipal) authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.email(), request.password()))
                .getPrincipal();
        UsuarioAutenticado usuario = principal.usuarioAutenticado();
        return respuesta(usuario.id(), usuario.rol(), refreshTokenService.emitir(usuario.id()));
    }

    // Rota el refresh token y devuelve un par nuevo. Vacío si el token no sirve
    // (inexistente, vencido, revocado o de un usuario inactivo).
    public Optional<LoginResponse> renovar(String refreshToken) {
        return refreshTokenService.rotar(refreshToken)
                .map(rotacion -> respuesta(rotacion.usuarioId(), rotacion.rol(), rotacion.refreshToken()));
    }

    public void logout(String refreshToken) {
        refreshTokenService.revocar(refreshToken);
    }

    private LoginResponse respuesta(int usuarioId, Rol rol, String refreshToken) {
        return new LoginResponse(emitirToken(usuarioId, rol), TIPO, DURACION_ACCESO.toSeconds(), refreshToken);
    }

    public String emitirToken(int usuarioId, Rol rol) {
        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(String.valueOf(usuarioId))
                .claim(JwtAUsuarioPrincipal.CLAIM_ROL, rol.name())
                .issuedAt(ahora)
                .expiresAt(ahora.plus(DURACION_ACCESO))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
