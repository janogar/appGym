package com.entrenamiento.app_entrenamiento.service;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.EntrenadorDestinoRequest;
import com.entrenamiento.app_entrenamiento.dto.UsuarioResponse;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;
import com.entrenamiento.app_entrenamiento.service.mapper.UsuarioMapper;

// Baja de entrenador y reasignación de jugadores (decisiones 11, 12 y 83). Solo
// el ADMIN. La baja y la reactivación son idempotentes: repetirlas no cambia
// nada ni deja evento. El historial de un jugador reasignado sigue con él: el
// acceso sale de jugador.entrenador, así que no se migran datos.
@Service
@Transactional
public class BajaEntrenadorService {

    private final UsuarioRepository usuarioRepository;
    private final RefreshTokenService refreshTokenService;
    private final CodigoInvitacionService codigoInvitacionService;
    private final AuditoriaService auditoriaService;
    private final Clock clock;

    public BajaEntrenadorService(
            UsuarioRepository usuarioRepository,
            RefreshTokenService refreshTokenService,
            CodigoInvitacionService codigoInvitacionService,
            AuditoriaService auditoriaService,
            Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.refreshTokenService = refreshTokenService;
        this.codigoInvitacionService = codigoInvitacionService;
        this.auditoriaService = auditoriaService;
        this.clock = clock;
    }

    // Con jugadores activos, 409; los desactivados no la impiden y quedan con
    // él. Revoca sus refresh tokens y sus códigos pendientes; sus plantillas
    // quedan inactivas y sus ejercicios, en el catálogo.
    public UsuarioResponse desactivar(UsuarioAutenticado autenticado, int entrenadorId) {
        verificarAdmin(autenticado);
        Usuario entrenador = cargarEntrenador(usuarioRepository, entrenadorId);
        if (entrenador.isActivo()) {
            if (usuarioRepository.existsByRolAndEntrenadorIdAndActivoTrue(Rol.JUGADOR, entrenadorId)) {
                throw new ConflictoException(
                        "El entrenador tiene jugadores activos: reasignalos antes de darlo de baja.");
            }
            Instant ahora = Instant.now(clock);
            entrenador.desactivar(ahora);
            usuarioRepository.save(entrenador);
            refreshTokenService.revocarTodos(entrenadorId);
            codigoInvitacionService.revocarPendientes(entrenadorId, ahora);
            auditoriaService.registrar(
                    TipoEventoAuditoria.DESACTIVACION_ENTRENADOR, autenticado.id(), entrenadorId, null);
        }
        return UsuarioMapper.aResponse(entrenador);
    }

    // Sus plantillas vuelven a estar activas; los códigos revocados no vuelven.
    public UsuarioResponse reactivar(UsuarioAutenticado autenticado, int entrenadorId) {
        verificarAdmin(autenticado);
        Usuario entrenador = cargarEntrenador(usuarioRepository, entrenadorId);
        if (!entrenador.isActivo()) {
            entrenador.reactivar();
            usuarioRepository.save(entrenador);
            auditoriaService.registrar(
                    TipoEventoAuditoria.REACTIVACION_ENTRENADOR, autenticado.id(), entrenadorId, null);
        }
        return UsuarioMapper.aResponse(entrenador);
    }

    // Cambia el entrenador del jugador, también si está desactivado (sigue
    // desactivado). Sin entrenadorId o con el actual, 400; destino inexistente o
    // de otro rol, 404; destino dado de baja, 409.
    public UsuarioResponse reasignar(UsuarioAutenticado autenticado, int jugadorId, EntrenadorDestinoRequest request) {
        verificarAdmin(autenticado);
        Usuario jugador = usuarioRepository.findById(jugadorId)
                .filter(u -> u.getRol() == Rol.JUGADOR)
                .orElseThrow(() -> new RecursoNoEncontradoException("Jugador no encontrado"));
        if (request == null || request.entrenadorId() == null) {
            throw new DatosInvalidosException("Falta entrenadorId.");
        }
        Usuario destino = destino(usuarioRepository, request.entrenadorId());
        Usuario anterior = jugador.getEntrenador();
        if (anterior != null && anterior.getId() == destino.getId()) {
            throw new DatosInvalidosException("El jugador ya es de ese entrenador.");
        }
        jugador.setEntrenador(destino);
        usuarioRepository.save(jugador);
        auditoriaService.registrar(
                TipoEventoAuditoria.REASIGNACION_JUGADOR, autenticado.id(), jugadorId, detalle(anterior, destino));
        return UsuarioMapper.aResponse(jugador);
    }

    // Entrenador que recibe un jugador o una plantilla: inexistente o de otro
    // rol, 404; dado de baja, 409. También lo usa PlantillaService.
    static Usuario destino(UsuarioRepository usuarioRepository, int entrenadorId) {
        Usuario destino = cargarEntrenador(usuarioRepository, entrenadorId);
        if (!destino.isActivo()) {
            throw new ConflictoException("El entrenador de destino está dado de baja.");
        }
        return destino;
    }

    // Ids y nombres de los dos entrenadores (decisión 83), en 255 caracteres.
    static String detalle(Usuario anterior, Usuario nuevo) {
        String detalle = "De " + (anterior == null ? "sin entrenador" : entrenador(anterior))
                + " a " + entrenador(nuevo);
        return detalle.length() <= 255 ? detalle : detalle.substring(0, 255);
    }

    private static String entrenador(Usuario entrenador) {
        String nombre = entrenador.getApellido() == null
                ? entrenador.getNombre()
                : entrenador.getNombre() + " " + entrenador.getApellido();
        return "entrenador " + entrenador.getId() + " (" + nombre + ")";
    }

    private static Usuario cargarEntrenador(UsuarioRepository usuarioRepository, int entrenadorId) {
        return usuarioRepository.findById(entrenadorId)
                .filter(u -> u.getRol() == Rol.ENTRENADOR)
                .orElseThrow(() -> new RecursoNoEncontradoException("Entrenador no encontrado"));
    }

    static void verificarAdmin(UsuarioAutenticado autenticado) {
        if (autenticado.rol() != Rol.ADMIN) {
            throw new AccesoDenegadoException("Solo el ADMIN puede hacer esto");
        }
    }
}
