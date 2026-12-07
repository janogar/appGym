package com.entrenamiento.app_entrenamiento.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.model.RefreshToken;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.RefreshTokenRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;

// Refresh tokens opacos de 7 días, con rotación y revocación (decisión 8).
// En la base queda solo el SHA-256 del valor.
@Service
@Transactional
public class RefreshTokenService {

    public static final Duration DURACION = Duration.ofDays(7);

    private static final int BYTES_TOKEN = 32;

    private final RefreshTokenRepository refreshTokens;
    private final UsuarioRepository usuarios;
    private final SecureRandom aleatorio = new SecureRandom();

    public RefreshTokenService(RefreshTokenRepository refreshTokens, UsuarioRepository usuarios) {
        this.refreshTokens = refreshTokens;
        this.usuarios = usuarios;
    }

    // Resultado de una rotación: el usuario, si debe cambiar la contraseña y
    // su refresh token nuevo.
    public record Rotacion(int usuarioId, Rol rol, boolean debeCambiarPassword, String refreshToken) {
    }

    // Crea un token para el usuario y devuelve su valor en claro (no se guarda).
    public String emitir(int usuarioId) {
        byte[] bytes = new byte[BYTES_TOKEN];
        aleatorio.nextBytes(bytes);
        String valor = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant ahora = Instant.now();
        refreshTokens.save(new RefreshToken(
                usuarios.getReferenceById(usuarioId), hash(valor), ahora, ahora.plus(DURACION)));
        return valor;
    }

    // Revoca el token y emite uno nuevo. Vacío si no existe, venció, el usuario
    // está inactivo o bloqueado, o ya estaba revocado; en este último caso se revocan antes
    // todos los del usuario (reutilización). Devuelve Optional en vez de lanzar
    // una excepción para que esa revocación no se deshaga con un rollback.
    public Optional<Rotacion> rotar(String valor) {
        if (valor == null || valor.isBlank()) {
            return Optional.empty();
        }
        Optional<RefreshToken> encontrado = refreshTokens.findByTokenHash(hash(valor));
        if (encontrado.isEmpty()) {
            return Optional.empty();
        }
        RefreshToken token = encontrado.get();
        Usuario usuario = token.getUsuario();
        int usuarioId = usuario.getId();
        Rol rol = usuario.getRol();
        boolean debeCambiarPassword = usuario.isDebeCambiarPassword();
        Instant ahora = Instant.now();

        if (token.isRevocado()) {
            refreshTokens.revocarTodosDelUsuario(usuarioId, ahora);
            return Optional.empty();
        }
        if (!token.getVenceEn().isAfter(ahora) || !usuario.isActivo() || usuario.estaBloqueado(ahora)) {
            return Optional.empty();
        }
        // Otro pedido lo rotó entre la lectura y este update: también es reutilización.
        if (refreshTokens.revocarSiActivo(token.getId(), ahora) == 0) {
            refreshTokens.revocarTodosDelUsuario(usuarioId, ahora);
            return Optional.empty();
        }
        return Optional.of(new Rotacion(usuarioId, rol, debeCambiarPassword, emitir(usuarioId)));
    }

    // Logout: revoca el token si está activo; si no existe o ya no sirve, no hace nada.
    public void revocar(String valor) {
        if (valor == null || valor.isBlank()) {
            return;
        }
        refreshTokens.findByTokenHash(hash(valor))
                .ifPresent(token -> refreshTokens.revocarSiActivo(token.getId(), Instant.now()));
    }

    // Dueño del token, esté o no vigente: solo sirve para identificar de quién es
    // (logout con el token de la cookie). Vacío si el token no existe.
    @Transactional(readOnly = true)
    public Optional<Integer> usuarioDe(String valor) {
        if (valor == null || valor.isBlank()) {
            return Optional.empty();
        }
        return refreshTokens.findByTokenHash(hash(valor)).map(token -> token.getUsuario().getId());
    }

    // Revoca todos los tokens activos del usuario (cambio y reset de contraseña).
    public void revocarTodos(int usuarioId) {
        refreshTokens.revocarTodosDelUsuario(usuarioId, Instant.now());
    }

    // SHA-256 en hex (64 caracteres). Determinístico, para buscar por hash.
    public static String hash(String valor) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(valor.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }
}
