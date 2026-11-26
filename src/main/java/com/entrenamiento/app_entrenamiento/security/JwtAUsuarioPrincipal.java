package com.entrenamiento.app_entrenamiento.security;

import java.util.ArrayList;
import java.util.List;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import com.entrenamiento.app_entrenamiento.model.Rol;

// Convierte el access token ya validado en el principal que reciben los
// controllers (UsuarioPrincipal), con el id del claim "sub" y el rol del
// claim "rol". No va a la base. Si el token trae debeCambiarPassword=true,
// suma la authority PASSWORD_PENDIENTE, que SecurityConfig limita al cambio
// de contraseña (decisión 15).
public class JwtAUsuarioPrincipal implements Converter<Jwt, AbstractAuthenticationToken> {

    public static final String CLAIM_ROL = "rol";
    public static final String CLAIM_DEBE_CAMBIAR_PASSWORD = "debeCambiarPassword";
    public static final String PASSWORD_PENDIENTE = "PASSWORD_PENDIENTE";

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        UsuarioPrincipal principal = UsuarioPrincipal.desdeToken(
                Integer.parseInt(jwt.getSubject()),
                Rol.valueOf(jwt.getClaimAsString(CLAIM_ROL)));
        List<GrantedAuthority> authorities = new ArrayList<>(principal.getAuthorities());
        if (Boolean.TRUE.equals(jwt.getClaimAsBoolean(CLAIM_DEBE_CAMBIAR_PASSWORD))) {
            authorities.add(new SimpleGrantedAuthority(PASSWORD_PENDIENTE));
        }
        return UsernamePasswordAuthenticationToken.authenticated(principal, jwt, authorities);
    }
}
