package com.entrenamiento.app_entrenamiento.security;

import java.util.List;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

import com.entrenamiento.app_entrenamiento.model.Rol;

// Principal de Spring Security con el id del usuario. En el login
// (UsuarioDetailsService) el username es el email; armado desde el access
// token (JwtAUsuarioPrincipal) es el id, sin contraseña ni ir a la base.
public class UsuarioPrincipal extends User {

    private final int id;
    private final Rol rol;

    public UsuarioPrincipal(int id, String email, String passwordHash, Rol rol, boolean activo, boolean bloqueado) {
        super(email, passwordHash, activo, true, true, !bloqueado,
                List.of(new SimpleGrantedAuthority("ROLE_" + rol.name())));
        this.id = id;
        this.rol = rol;
    }

    public static UsuarioPrincipal desdeToken(int id, Rol rol) {
        return new UsuarioPrincipal(id, String.valueOf(id), "", rol, true, false);
    }

    public UsuarioAutenticado usuarioAutenticado() {
        return new UsuarioAutenticado(id, rol);
    }
}
