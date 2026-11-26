package com.entrenamiento.app_entrenamiento.service;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.DiaDetalleResponse;
import com.entrenamiento.app_entrenamiento.dto.DiaResumenResponse;
import com.entrenamiento.app_entrenamiento.model.Entrenamiento;
import com.entrenamiento.app_entrenamiento.model.SemanaEntrenamiento;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.EntrenamientoRepository;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSerieRepository;
import com.entrenamiento.app_entrenamiento.repository.SemanaEntrenamientoRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;
import com.entrenamiento.app_entrenamiento.service.mapper.DiaMapper;

// Lectura del plan de un jugador (acceso de "Lectura", decisión 41).
// No escribe, salvo la creación idempotente de los 5 días para usuarios
// previos que todavía no los tienen.
@Service
@Transactional(readOnly = true)
public class PlanService {

    private final AccesoJugadorService accesoJugadorService;
    private final EntrenamientoService entrenamientoService;
    private final EntrenamientoRepository entrenamientoRepository;
    private final UsuarioRepository usuarioRepository;
    private final RegistroRMRepository registroRMRepository;
    private final SemanaEntrenamientoRepository semanaRepository;
    private final ResultadoSerieRepository resultadoSerieRepository;

    public PlanService(
            AccesoJugadorService accesoJugadorService,
            EntrenamientoService entrenamientoService,
            EntrenamientoRepository entrenamientoRepository,
            UsuarioRepository usuarioRepository,
            RegistroRMRepository registroRMRepository,
            SemanaEntrenamientoRepository semanaRepository,
            ResultadoSerieRepository resultadoSerieRepository) {

        this.accesoJugadorService = accesoJugadorService;
        this.entrenamientoService = entrenamientoService;
        this.entrenamientoRepository = entrenamientoRepository;
        this.usuarioRepository = usuarioRepository;
        this.registroRMRepository = registroRMRepository;
        this.semanaRepository = semanaRepository;
        this.resultadoSerieRepository = resultadoSerieRepository;
    }

    // Sin readOnly: la creación idempotente de días necesita escribir.
    @Transactional
    public List<DiaResumenResponse> listarDias(UsuarioAutenticado autenticado, int jugadorId) {
        accesoJugadorService.verificarLectura(autenticado, jugadorId);
        return diasDe(jugadorId).stream()
                .map(DiaMapper::aResumen)
                .toList();
    }

    // Sin readOnly: la creación idempotente de días necesita escribir.
    @Transactional
    public DiaDetalleResponse obtenerDia(UsuarioAutenticado autenticado, int jugadorId, int dia) {
        accesoJugadorService.verificarLectura(autenticado, jugadorId);
        Entrenamiento entrenamiento = diasDe(jugadorId).stream()
                .filter(e -> e.getDia() == dia)
                .findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("Día no encontrado"));

        Map<Integer, Double> rms = DiaMapper.rmVigentePorEjercicio(
                registroRMRepository.findByJugadorId(jugadorId));

        return DiaMapper.aDetalle(entrenamiento, rms, completadaPara(jugadorId));
    }

    // Días del jugador. Si un usuario previo no tiene ninguno, se crean (idempotente).
    private List<Entrenamiento> diasDe(int jugadorId) {
        List<Entrenamiento> dias = entrenamientoRepository.findByJugadorIdOrderByDiaAsc(jugadorId);
        if (!dias.isEmpty()) {
            return dias;
        }
        Usuario jugador = usuarioRepository.findById(jugadorId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Jugador no encontrado"));
        entrenamientoService.crearEntrenamientosParaJugador(jugador);
        return entrenamientoRepository.findByJugadorIdOrderByDiaAsc(jugadorId);
    }

    // Serie hecha = tiene resultado en la semana activa del jugador de la URL.
    // Sin semana activa no hay series hechas (no se crea la semana al leer).
    private DiaMapper.SerieCompletada completadaPara(int jugadorId) {
        Optional<SemanaEntrenamiento> semana = semanaRepository.findByJugadorIdAndActivaTrue(jugadorId);
        if (semana.isEmpty()) {
            return (ejercicioDelDia, bloque, serie) -> false;
        }
        int semanaId = semana.get().getId();
        return (ejercicioDelDia, bloque, serie) -> resultadoSerieRepository
                .existsBySemanaIdAndJugadorIdAndEjercicioEntrenamientoIdAndNumeroBloqueAndNumeroSerie(
                        semanaId, jugadorId, ejercicioDelDia, bloque, serie);
    }
}
