package com.entrenamiento.app_entrenamiento.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.CargarRMRequest;
import com.entrenamiento.app_entrenamiento.dto.EditarRMRequest;
import com.entrenamiento.app_entrenamiento.dto.RMEjercicioResponse;
import com.entrenamiento.app_entrenamiento.dto.RegistroRMResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.RegistroRM;
import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;
import com.entrenamiento.app_entrenamiento.service.mapper.RegistroRMMapper;

// RM del jugador: lectura (jugador o su entrenador) y carga, edición y borrado
// (el propio jugador), decisión 41. El RM vigente sigue la decisión 28. Cada
// alta, edición y borrado queda en la auditoría (decisiones 58 y 79).
@Service
@Transactional(readOnly = true)
public class RegistroRMService {

    private final AccesoJugadorService accesoJugadorService;
    private final RegistroRMRepository registroRMRepository;
    private final EjercicioRepository ejercicioRepository;
    private final UsuarioRepository usuarioRepository;
    private final AuditoriaService auditoriaService;
    private final AvisoService avisoService;
    private final Clock clock;

    public RegistroRMService(
            AccesoJugadorService accesoJugadorService,
            RegistroRMRepository registroRMRepository,
            EjercicioRepository ejercicioRepository,
            UsuarioRepository usuarioRepository,
            AuditoriaService auditoriaService,
            AvisoService avisoService,
            Clock clock) {

        this.accesoJugadorService = accesoJugadorService;
        this.registroRMRepository = registroRMRepository;
        this.ejercicioRepository = ejercicioRepository;
        this.usuarioRepository = usuarioRepository;
        this.auditoriaService = auditoriaService;
        this.avisoService = avisoService;
        this.clock = clock;
    }

    // Detalle del evento ALTA_RM: ejercicio y peso, y de dónde salió.
    static String detalleAltaRM(int ejercicioId, double peso, String origen) {
        return "Ejercicio " + ejercicioId + ", " + peso + " kg (" + origen + ")";
    }

    // Detalle del evento EDICION_RM: ejercicio, peso y fecha de antes y de después.
    static String detalleEdicionRM(int ejercicioId, double pesoAntes, LocalDate fechaAntes,
            double pesoDespues, LocalDate fechaDespues) {
        return "Ejercicio " + ejercicioId + ", " + pesoAntes + " kg del " + fechaAntes
                + " → " + pesoDespues + " kg del " + fechaDespues;
    }

    // Detalle del evento BORRADO_RM: ejercicio, peso y fecha.
    static String detalleBorradoRM(int ejercicioId, double peso, LocalDate fecha) {
        return "Ejercicio " + ejercicioId + ", " + peso + " kg del " + fecha;
    }

    public List<RMEjercicioResponse> listar(UsuarioAutenticado autenticado, int jugadorId) {
        accesoJugadorService.verificarLectura(autenticado, jugadorId);
        return RegistroRMMapper.aListaPorEjercicio(registroRMRepository.findByJugadorId(jugadorId));
    }

    // Peso > 0 para todo RM cargado; fecha pasada o de hoy (null = hoy), no futura.
    @Transactional
    public RegistroRMResponse cargar(UsuarioAutenticado autenticado, int jugadorId, CargarRMRequest request) {
        accesoJugadorService.verificarEscrituraPropia(autenticado, jugadorId);
        if (request.peso() == null || request.peso() <= 0) {
            throw new DatosInvalidosException("El peso del RM tiene que ser mayor a 0");
        }
        LocalDate hoy = LocalDate.now(clock);
        LocalDate fecha = request.fecha() == null ? hoy : request.fecha();
        if (fecha.isAfter(hoy)) {
            throw new DatosInvalidosException("La fecha del RM no puede ser futura");
        }
        Ejercicio ejercicio = ejercicioRepository.findById(request.ejercicioId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Ejercicio no encontrado"));
        Usuario jugador = usuarioRepository.findById(jugadorId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Jugador no encontrado"));

        RegistroRM registro = new RegistroRM(ejercicio, request.peso(), fecha);
        registro.setJugador(jugador);
        RegistroRM guardado = registroRMRepository.save(registro);
        auditoriaService.registrar(TipoEventoAuditoria.ALTA_RM, autenticado.id(), jugadorId,
                detalleAltaRM(ejercicio.getId(), request.peso(), "carga"));
        avisoService.rmNuevo(jugador, ejercicio);
        return RegistroRMMapper.aResponse(guardado);
    }

    // Edición sin plazo, también de un RM que subió por un resultado (decisión 79).
    // Mismas reglas que el alta: peso > 0 y fecha no futura.
    @Transactional
    public RegistroRMResponse editar(UsuarioAutenticado autenticado, int jugadorId, int rmId,
            EditarRMRequest request) {
        accesoJugadorService.verificarEscrituraPropia(autenticado, jugadorId);
        if (request.peso() == null || request.peso() <= 0) {
            throw new DatosInvalidosException("El peso del RM tiene que ser mayor a 0");
        }
        if (request.fecha() == null) {
            throw new DatosInvalidosException("La fecha del RM es obligatoria");
        }
        if (request.fecha().isAfter(LocalDate.now(clock))) {
            throw new DatosInvalidosException("La fecha del RM no puede ser futura");
        }
        RegistroRM registro = buscar(jugadorId, rmId);
        String detalle = detalleEdicionRM(registro.getEjercicio().getId(),
                registro.getPeso(), registro.getFecha(), request.peso(), request.fecha());
        registro.editar(request.peso(), request.fecha());
        auditoriaService.registrar(TipoEventoAuditoria.EDICION_RM, autenticado.id(), jugadorId, detalle);
        return RegistroRMMapper.aResponse(registro);
    }

    // Borrado sin plazo (decisión 79): el vigente pasa a ser el anterior.
    @Transactional
    public void borrar(UsuarioAutenticado autenticado, int jugadorId, int rmId) {
        accesoJugadorService.verificarEscrituraPropia(autenticado, jugadorId);
        RegistroRM registro = buscar(jugadorId, rmId);
        registroRMRepository.delete(registro);
        auditoriaService.registrar(TipoEventoAuditoria.BORRADO_RM, autenticado.id(), jugadorId,
                detalleBorradoRM(registro.getEjercicio().getId(), registro.getPeso(), registro.getFecha()));
    }

    // Un RM inexistente o de otro jugador da 404.
    private RegistroRM buscar(int jugadorId, int rmId) {
        return registroRMRepository.findByIdAndJugadorId(rmId, jugadorId)
                .orElseThrow(() -> new RecursoNoEncontradoException("RM no encontrado"));
    }
}
