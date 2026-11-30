package com.entrenamiento.app_entrenamiento.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.CargarPesoCorporalRequest;
import com.entrenamiento.app_entrenamiento.dto.EditarPesoCorporalRequest;
import com.entrenamiento.app_entrenamiento.dto.RegistroPesoCorporalResponse;
import com.entrenamiento.app_entrenamiento.model.RegistroPesoCorporal;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.RegistroPesoCorporalRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;
import com.entrenamiento.app_entrenamiento.service.mapper.RegistroPesoCorporalMapper;

// Peso corporal del jugador (T85, decisión 127): lectura (jugador, su entrenador
// o ADMIN, también con la función apagada), y alta, edición y borrado sin plazo
// solo del propio jugador cuando la función está activada.
@Service
@Transactional(readOnly = true)
public class PesoCorporalService {

    private final AccesoJugadorService accesoJugadorService;
    private final RegistroPesoCorporalRepository pesoCorporalRepository;
    private final UsuarioRepository usuarioRepository;
    private final Clock clock;

    public PesoCorporalService(
            AccesoJugadorService accesoJugadorService,
            RegistroPesoCorporalRepository pesoCorporalRepository,
            UsuarioRepository usuarioRepository,
            Clock clock) {
        this.accesoJugadorService = accesoJugadorService;
        this.pesoCorporalRepository = pesoCorporalRepository;
        this.usuarioRepository = usuarioRepository;
        this.clock = clock;
    }

    public List<RegistroPesoCorporalResponse> listar(UsuarioAutenticado autenticado, int jugadorId) {
        accesoJugadorService.verificarLectura(autenticado, jugadorId);
        return pesoCorporalRepository.findByJugadorIdOrderByFechaDescIdDesc(jugadorId).stream()
                .map(RegistroPesoCorporalMapper::aResponse)
                .toList();
    }

    @Transactional
    public RegistroPesoCorporalResponse cargar(
            UsuarioAutenticado autenticado, int jugadorId, CargarPesoCorporalRequest request) {
        Usuario jugador = verificarEscrituraConFuncion(autenticado, jugadorId);
        validarPeso(request.peso());
        LocalDate hoy = LocalDate.now(clock);
        LocalDate fecha = request.fecha() == null ? hoy : request.fecha();
        if (fecha.isAfter(hoy)) {
            throw new DatosInvalidosException("La fecha del peso corporal no puede ser futura");
        }
        RegistroPesoCorporal guardado = pesoCorporalRepository.save(
                new RegistroPesoCorporal(jugador, request.peso(), fecha, clock.instant()));
        return RegistroPesoCorporalMapper.aResponse(guardado);
    }

    @Transactional
    public RegistroPesoCorporalResponse editar(
            UsuarioAutenticado autenticado, int jugadorId, int pesoId, EditarPesoCorporalRequest request) {
        verificarEscrituraConFuncion(autenticado, jugadorId);
        validarPeso(request.peso());
        if (request.fecha() == null) {
            throw new DatosInvalidosException("La fecha del peso corporal es obligatoria");
        }
        if (request.fecha().isAfter(LocalDate.now(clock))) {
            throw new DatosInvalidosException("La fecha del peso corporal no puede ser futura");
        }
        RegistroPesoCorporal registro = buscar(jugadorId, pesoId);
        registro.editar(request.peso(), request.fecha());
        return RegistroPesoCorporalMapper.aResponse(registro);
    }

    @Transactional
    public void borrar(UsuarioAutenticado autenticado, int jugadorId, int pesoId) {
        verificarEscrituraConFuncion(autenticado, jugadorId);
        RegistroPesoCorporal registro = buscar(jugadorId, pesoId);
        pesoCorporalRepository.delete(registro);
    }

    private Usuario verificarEscrituraConFuncion(UsuarioAutenticado autenticado, int jugadorId) {
        accesoJugadorService.verificarEscrituraPropia(autenticado, jugadorId);
        Usuario jugador = usuarioRepository.findById(jugadorId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Jugador no encontrado"));
        if (!jugador.isUsaPesoCorporal()) {
            throw new ConflictoException("El registro de peso corporal no está activado para este jugador.");
        }
        return jugador;
    }

    private static void validarPeso(Double peso) {
        if (peso == null || !Double.isFinite(peso) || peso <= 0) {
            throw new DatosInvalidosException("El peso corporal tiene que ser mayor a 0");
        }
    }

    private RegistroPesoCorporal buscar(int jugadorId, int pesoId) {
        return pesoCorporalRepository.findByIdAndJugadorId(pesoId, jugadorId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Registro de peso corporal no encontrado"));
    }
}
