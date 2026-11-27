package com.entrenamiento.app_entrenamiento.service;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.EventoAuditoriaResponse;
import com.entrenamiento.app_entrenamiento.model.EventoAuditoria;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;
import com.entrenamiento.app_entrenamiento.repository.EventoAuditoriaRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.mapper.AuditoriaMapper;

// Auditoría (decisiones 17 y 58). El evento se guarda en la misma transacción
// que la acción: si la acción falla, no queda registro. El login fallido no se
// pierde porque BloqueoService.registrarFallo hace commit antes del 401.
// Solo la lee el ADMIN.
@Service
@Transactional
public class AuditoriaService {

    private final EventoAuditoriaRepository eventoAuditoriaRepository;
    private final UsuarioRepository usuarioRepository;

    public AuditoriaService(
            EventoAuditoriaRepository eventoAuditoriaRepository,
            UsuarioRepository usuarioRepository) {
        this.eventoAuditoriaRepository = eventoAuditoriaRepository;
        this.usuarioRepository = usuarioRepository;
    }

    // actorId null = lo produjo el sistema; afectadoId null = una cuenta ya
    // borrada (BORRADO_CUENTA, decisión 84). detalle es opcional.
    public void registrar(TipoEventoAuditoria tipo, Integer actorId, Integer afectadoId, String detalle) {
        eventoAuditoriaRepository.save(new EventoAuditoria(
                tipo,
                actorId == null ? null : usuarioRepository.getReferenceById(actorId),
                afectadoId == null ? null : usuarioRepository.getReferenceById(afectadoId),
                Instant.now(),
                detalle));
    }

    // Solo ADMIN. Del más nuevo al más viejo.
    @Transactional(readOnly = true)
    public List<EventoAuditoriaResponse> listar(UsuarioAutenticado autenticado) {
        if (autenticado.rol() != Rol.ADMIN) {
            throw new AccesoDenegadoException("Solo un administrador puede hacer esto");
        }
        return eventoAuditoriaRepository.findAllByOrderByFechaDescIdDesc().stream()
                .map(AuditoriaMapper::aResponse)
                .toList();
    }
}
