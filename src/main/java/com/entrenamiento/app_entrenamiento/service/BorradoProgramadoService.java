package com.entrenamiento.app_entrenamiento.service;

import java.time.Clock;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.entrenamiento.app_entrenamiento.model.EventoAuditoria;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.AvisoRepository;
import com.entrenamiento.app_entrenamiento.repository.CodigoInvitacionRepository;
import com.entrenamiento.app_entrenamiento.repository.EventoAuditoriaRepository;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository;
import com.entrenamiento.app_entrenamiento.repository.PlantillaRepository;
import com.entrenamiento.app_entrenamiento.repository.RefreshTokenRepository;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoCircuitoRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSeriePlanRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;

// Borrado programado y retención de la auditoría (decisiones 17 y 84). Lo corre
// BorradoProgramadoConfig una vez por día; no hay endpoint. Borra las cuentas
// de JUGADOR y ENTRENADOR desactivadas hace más de 1 año (según el Clock; sin
// fechaDesactivacion no se borran), cada una en su transacción: una que falla
// no frena a las demás. Después borra los eventos de más de 2 años y los avisos
// de más de 90 días (T143).
// Los entrenadores van antes que los jugadores: uno cuyos jugadores se borran
// en esta corrida se borra en la siguiente, cuando ya no le queda ninguno.
@Service
public class BorradoProgramadoService {

    private static final Logger log = LoggerFactory.getLogger(BorradoProgramadoService.class);

    // "entrenador 2 (Ana Pérez)" del detalle de REASIGNACION_JUGADOR (decisión
    // 83); el paréntesis final puede faltar si el detalle se cortó en 255.
    private static final Pattern ENTRENADOR_CON_NOMBRE = Pattern.compile("entrenador (\\d+) \\([^)]*\\)?");

    private final UsuarioRepository usuarioRepository;
    private final PlanAsignadoRepository planAsignadoRepository;
    private final ResultadoSeriePlanRepository resultadoSeriePlanRepository;
    private final ResultadoCircuitoRepository resultadoCircuitoRepository;
    private final RegistroRMRepository registroRMRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final CodigoInvitacionRepository codigoInvitacionRepository;
    private final PlantillaRepository plantillaRepository;
    private final EventoAuditoriaRepository eventoAuditoriaRepository;
    private final AvisoRepository avisoRepository;
    private final AuditoriaService auditoriaService;
    private final ClipTecnicaService clipTecnicaService;
    private final TransactionTemplate transaccion;
    private final Clock clock;

    public BorradoProgramadoService(
            UsuarioRepository usuarioRepository,
            PlanAsignadoRepository planAsignadoRepository,
            ResultadoSeriePlanRepository resultadoSeriePlanRepository,
            ResultadoCircuitoRepository resultadoCircuitoRepository,
            RegistroRMRepository registroRMRepository,
            RefreshTokenRepository refreshTokenRepository,
            CodigoInvitacionRepository codigoInvitacionRepository,
            PlantillaRepository plantillaRepository,
            EventoAuditoriaRepository eventoAuditoriaRepository,
            AvisoRepository avisoRepository,
            AuditoriaService auditoriaService,
            ClipTecnicaService clipTecnicaService,
            PlatformTransactionManager transactionManager,
            Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.planAsignadoRepository = planAsignadoRepository;
        this.resultadoSeriePlanRepository = resultadoSeriePlanRepository;
        this.resultadoCircuitoRepository = resultadoCircuitoRepository;
        this.registroRMRepository = registroRMRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.codigoInvitacionRepository = codigoInvitacionRepository;
        this.plantillaRepository = plantillaRepository;
        this.eventoAuditoriaRepository = eventoAuditoriaRepository;
        this.avisoRepository = avisoRepository;
        this.auditoriaService = auditoriaService;
        this.clipTecnicaService = clipTecnicaService;
        this.transaccion = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    public void ejecutar() {
        ZonedDateTime ahora = ZonedDateTime.now(clock);
        Instant limiteCuentas = ahora.minusYears(1).toInstant();
        for (Rol rol : List.of(Rol.ENTRENADOR, Rol.JUGADOR)) {
            List<Usuario> cuentas = usuarioRepository
                    .findByRolAndActivoFalseAndFechaDesactivacionBeforeOrderByIdAsc(rol, limiteCuentas);
            for (Usuario cuenta : cuentas) {
                int id = cuenta.getId();
                try {
                    transaccion.executeWithoutResult(estado -> borrar(id, rol));
                } catch (RuntimeException e) {
                    log.error("No se pudo borrar la cuenta {} ({})", id, rol, e);
                }
            }
        }
        Instant limiteEventos = ahora.minusYears(2).toInstant();
        transaccion.executeWithoutResult(estado -> eventoAuditoriaRepository.borrarAnterioresA(limiteEventos));
        Instant limiteAvisos = ahora.minusDays(AvisoService.DIAS_DE_VIDA).toInstant();
        transaccion.executeWithoutResult(estado -> avisoRepository.borrarAnterioresA(limiteAvisos));
        clipTecnicaService.borrarVencidosYHuerfanos();
    }

    private void borrar(int id, Rol rol) {
        if (rol == Rol.JUGADOR) {
            borrarDatosDelJugador(id);
        } else {
            if (usuarioRepository.existsByRolAndEntrenadorId(Rol.JUGADOR, id)) {
                return;
            }
            borrarDatosDelEntrenador(id);
        }
        refreshTokenRepository.borrarDelUsuario(id);
        avisoRepository.borrarDelUsuario(id);
        eventoAuditoriaRepository.anonimizarActor(id);
        eventoAuditoriaRepository.anonimizarAfectado(id);
        usuarioRepository.deleteById(id);
        auditoriaService.registrar(TipoEventoAuditoria.BORRADO_CUENTA, null, null, "Rol: " + rol.name());
    }

    // Los resultados y clips antes que los planes; los comentarios caen con sus días
    // (ON DELETE CASCADE de V14).
    private void borrarDatosDelJugador(int jugadorId) {
        clipTecnicaService.borrarDelJugador(jugadorId);
        resultadoSeriePlanRepository.borrarDelJugador(jugadorId);
        resultadoCircuitoRepository.borrarDelJugador(jugadorId);
        planAsignadoRepository.deleteAll(planAsignadoRepository.findByJugadorIdOrderByAsignadoEnDescIdDesc(jugadorId));
        registroRMRepository.borrarDelJugador(jugadorId);
        codigoInvitacionRepository.borrarUsadoPor(jugadorId);
    }

    // Los planes que salieron de sus plantillas quedan con plantilla_id null
    // (V11) y sus ejercicios, en el catálogo con creado_por_id null (V17).
    private void borrarDatosDelEntrenador(int entrenadorId) {
        plantillaRepository.deleteAll(plantillaRepository.findByEntrenadorIdOrderByCreadaEnDescIdDesc(entrenadorId));
        codigoInvitacionRepository.borrarDelEntrenador(entrenadorId);
        String nombrado = "entrenador " + entrenadorId + " (";
        for (EventoAuditoria evento : eventoAuditoriaRepository
                .findByTipoAndDetalleContaining(TipoEventoAuditoria.REASIGNACION_JUGADOR, nombrado)) {
            evento.setDetalle(sinNombres(evento.getDetalle()));
        }
    }

    // "De entrenador 2 (Ana Pérez) a entrenador 3 (Luis)" -> "De entrenador 2 a entrenador 3".
    static String sinNombres(String detalle) {
        return ENTRENADOR_CON_NOMBRE.matcher(detalle).replaceAll("entrenador $1");
    }
}
