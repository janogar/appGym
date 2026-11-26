package com.entrenamiento.app_entrenamiento.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.CambiarPasswordRequest;
import com.entrenamiento.app_entrenamiento.dto.ResetPasswordRequest;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

// Cambio de la contraseña propia y reset del ADMIN (sección 5, decisiones 15 y 56).
// Los dos revocan todos los refresh tokens del usuario. El reset queda en la
// auditoría (decisión 58).
@Service
@Transactional
public class PasswordService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final AuditoriaService auditoriaService;

    public PasswordService(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            RefreshTokenService refreshTokenService,
            AuditoriaService auditoriaService) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenService = refreshTokenService;
        this.auditoriaService = auditoriaService;
    }

    // Con la actual correcta y una nueva de al menos 10, guarda la nueva y
    // debeCambiarPassword pasa a false. Si algo falla, no cambia nada.
    public void cambiar(UsuarioAutenticado autenticado, CambiarPasswordRequest request) {
        Usuario usuario = cargar(autenticado.id());
        String actual = request.passwordActual() == null ? "" : request.passwordActual();
        String nueva = request.passwordNueva() == null ? "" : request.passwordNueva();

        if (!passwordEncoder.matches(actual, usuario.getPasswordHash())) {
            throw new DatosInvalidosException("La contraseña actual no es correcta.");
        }
        UsuarioService.validarPassword(nueva);

        usuario.setPasswordHash(passwordEncoder.encode(nueva));
        usuario.setDebeCambiarPassword(false);
        usuarioRepository.save(usuario);
        refreshTokenService.revocarTodos(usuario.getId());
    }

    // Solo ADMIN: asigna una contraseña temporal y el usuario debe cambiarla en
    // el próximo login. El ADMIN nunca ve la contraseña guardada.
    public void resetear(UsuarioAutenticado autenticado, int usuarioId, ResetPasswordRequest request) {
        if (autenticado.rol() != Rol.ADMIN) {
            throw new AccesoDenegadoException("Solo un administrador puede hacer esto");
        }
        Usuario usuario = cargar(usuarioId);
        String temporal = request.password() == null ? "" : request.password();
        UsuarioService.validarPassword(temporal);

        usuario.setPasswordHash(passwordEncoder.encode(temporal));
        usuario.setDebeCambiarPassword(true);
        usuarioRepository.save(usuario);
        refreshTokenService.revocarTodos(usuario.getId());
        auditoriaService.registrar(TipoEventoAuditoria.RESET_PASSWORD, autenticado.id(), usuario.getId(), null);
    }

    private Usuario cargar(int usuarioId) {
        return usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
    }
}
