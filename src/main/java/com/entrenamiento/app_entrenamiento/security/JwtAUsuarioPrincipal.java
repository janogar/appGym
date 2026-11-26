package com.entrenamiento.app_entrenamiento.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;

import com.entrenamiento.app_entrenamiento.model.Rol;

// Convierte el access token ya validado en el principal que reciben los
// controllers (UsuarioPrincipal), con el id del claim "sub" y el rol del
// claim "rol". No va a la base.
public class JwtAUsuarioPrincipal implements Converter<Jwt, AbstractAuthenticationToken> {

    public static final String CLAIM_ROL = "rol";

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        UsuarioPrincipal principal = UsuarioPrincipal.desdeToken(
                Integer.parseInt(jwt.getSubject()),
                Rol.valueOf(jwt.getClaimAsString(CLAIM_ROL)));
        return UsernamePasswordAuthenticationToken.authenticated(
                principal, jwt, principal.getAuthorities());
    }
}
