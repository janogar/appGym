package com.entrenamiento.app_entrenamiento.service;

import java.time.Duration;
import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

// Bloqueos (decisión 9). Automático: 15 minutos tras 5 logins fallidos
// seguidos, se levanta solo. Manual: lo pone y lo levanta solo el ADMIN.
// Bloqueado es distinto de desactivado. Cada fallo, bloqueo y desbloqueo queda
// en la auditoría (decisión 58).
@Service
@Transactional
public class BloqueoService {

    public static final int INTENTOS_MAXIMOS = 5;
    public static final Duration DURACION_BLOQUEO = Duration.ofMinutes(15);

    private final UsuarioRepository usuarioRepository;
    private final RefreshTokenService refreshTokenService;
    private final AuditoriaService auditoriaService;

    public BloqueoService(
            UsuarioRepository usuarioRepository,
            RefreshTokenService refreshTokenService,
            AuditoriaService auditoriaService) {
        this.usuarioRepository = usuarioRepository;
        this.refreshTokenService = refreshTokenService;
        this.auditoriaService = auditoriaService;
    }

    // Contraseña incorrecta de un usuario existente. Un email inexistente no
    // cuenta. Al quinto fallo seguido queda bloqueado 15 minutos y el contador
    // vuelve a 0: al vencer tiene otros 5 intentos. Este método hace commit
    // antes de que el login responda 401, así el evento de auditoría no se pierde.
    public void registrarFallo(String email) {
        usuarioRepository.findByEmail(email).ifPresent(usuario -> {
            auditoriaService.registrar(TipoEventoAuditoria.LOGIN_FALLIDO, null, usuario.getId(), null);
            int intentos = usuario.getIntentosFallidos() + 1;
            if (intentos >= INTENTOS_MAXIMOS) {
                usuario.setBloqueadoHasta(Instant.now().plus(DURACION_BLOQUEO));
                intentos = 0;
                auditoriaService.registrar(TipoEventoAuditoria.BLOQUEO_AUTOMATICO, null, usuario.getId(), null);
            }
            usuario.setIntentosFallidos(intentos);
            usuarioRepository.save(usuario);
        });
    }

    // Login correcto: reinicia el contador y limpia un bloqueo automático vencido.
    public void registrarExito(int usuarioId) {
        usuarioRepository.findById(usuarioId).ifPresent(usuario -> {
            if (usuario.getIntentosFallidos() != 0 || usuario.getBloqueadoHasta() != null) {
                usuario.setIntentosFallidos(0);
                usuario.setBloqueadoHasta(null);
                usuarioRepository.save(usuario);
            }
        });
    }

    // Solo ADMIN. Revoca los refresh tokens del usuario; su access token sigue
    // valiendo hasta que vence (15 minutos como máximo). No puede bloquearse a sí mismo.
    public void bloquear(UsuarioAutenticado autenticado, int usuarioId) {
        Usuario usuario = cargarComoAdmin(autenticado, usuarioId);
        if (usuario.getId() == autenticado.id()) {
            throw new DatosInvalidosException("No podés bloquearte a vos mismo.");
        }
        usuario.setBloqueoManual(true);
        usuarioRepository.save(usuario);
        refreshTokenService.revocarTodos(usuario.getId());
        auditoriaService.registrar(TipoEventoAuditoria.BLOQUEO_MANUAL, autenticado.id(), usuario.getId(), null);
    }

    // Solo ADMIN. Levanta el bloqueo manual y el automático vigente.
    public void desbloquear(UsuarioAutenticado autenticado, int usuarioId) {
        Usuario usuario = cargarComoAdmin(autenticado, usuarioId);
        usuario.setBloqueoManual(false);
        usuario.setBloqueadoHasta(null);
        usuario.setIntentosFallidos(0);
        usuarioRepository.save(usuario);
        auditoriaService.registrar(TipoEventoAuditoria.DESBLOQUEO, autenticado.id(), usuario.getId(), null);
    }

    private Usuario cargarComoAdmin(UsuarioAutenticado autenticado, int usuarioId) {
        if (autenticado.rol() != Rol.ADMIN) {
            throw new AccesoDenegadoException("Solo un administrador puede hacer esto");
        }
        return usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
    }
}
