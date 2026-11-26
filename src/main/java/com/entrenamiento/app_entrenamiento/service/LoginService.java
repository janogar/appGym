package com.entrenamiento.app_entrenamiento.service;

import java.time.Duration;
import java.time.Instant;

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
// (sección 3, decisión 57) con el id del usuario (sub) y su rol.
@Service
public class LoginService {

    public static final Duration DURACION_ACCESO = Duration.ofMinutes(15);
    public static final String TIPO = "Bearer";

    private final AuthenticationManager authenticationManager;
    private final JwtEncoder jwtEncoder;

    public LoginService(AuthenticationManager authenticationManager, JwtEncoder jwtEncoder) {
        this.authenticationManager = authenticationManager;
        this.jwtEncoder = jwtEncoder;
    }

    // Credenciales incorrectas, usuario inexistente o inactivo lanzan
    // AuthenticationException, sin distinguir el motivo.
    public LoginResponse login(LoginRequest request) throws AuthenticationException {
        UsuarioPrincipal principal = (UsuarioPrincipal) authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.email(), request.password()))
                .getPrincipal();
        UsuarioAutenticado usuario = principal.usuarioAutenticado();
        return new LoginResponse(emitirToken(usuario.id(), usuario.rol()), TIPO, DURACION_ACCESO.toSeconds());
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
