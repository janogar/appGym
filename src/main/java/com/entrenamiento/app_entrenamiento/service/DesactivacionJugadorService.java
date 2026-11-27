package com.entrenamiento.app_entrenamiento.service;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.UsuarioResponse;
import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.mapper.UsuarioMapper;

// Desactivar y reactivar jugadores (decisiones 10, 14 y 82). Los hacen su
// entrenador o el ADMIN; son idempotentes: repetir la acción no cambia nada ni
// deja evento. Al desactivar se revocan sus refresh tokens; el access token
// sigue valiendo hasta vencer (15 minutos como máximo).
@Service
@Transactional
public class DesactivacionJugadorService {

    private final AccesoJugadorService acceso;
    private final UsuarioRepository usuarioRepository;
    private final RefreshTokenService refreshTokenService;
    private final AuditoriaService auditoriaService;
    private final Clock clock;

    public DesactivacionJugadorService(
            AccesoJugadorService acceso,
            UsuarioRepository usuarioRepository,
            RefreshTokenService refreshTokenService,
            AuditoriaService auditoriaService,
            Clock clock) {
        this.acceso = acceso;
        this.usuarioRepository = usuarioRepository;
        this.refreshTokenService = refreshTokenService;
        this.auditoriaService = auditoriaService;
        this.clock = clock;
    }

    public UsuarioResponse desactivar(UsuarioAutenticado autenticado, int jugadorId) {
        Usuario jugador = acceso.cargarParaGestion(autenticado, jugadorId);
        if (jugador.isActivo()) {
            jugador.desactivar(Instant.now(clock));
            usuarioRepository.save(jugador);
            refreshTokenService.revocarTodos(jugador.getId());
            auditoriaService.registrar(
                    TipoEventoAuditoria.DESACTIVACION_JUGADOR, autenticado.id(), jugador.getId(), null);
        }
        return UsuarioMapper.aResponse(jugador);
    }

    public UsuarioResponse reactivar(UsuarioAutenticado autenticado, int jugadorId) {
        Usuario jugador = acceso.cargarParaGestion(autenticado, jugadorId);
        if (!jugador.isActivo()) {
            jugador.reactivar();
            usuarioRepository.save(jugador);
            auditoriaService.registrar(
                    TipoEventoAuditoria.REACTIVACION_JUGADOR, autenticado.id(), jugador.getId(), null);
        }
        return UsuarioMapper.aResponse(jugador);
    }
}
