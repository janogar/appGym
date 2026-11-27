package com.entrenamiento.app_entrenamiento.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.EstadisticasJugadorResponse;
import com.entrenamiento.app_entrenamiento.dto.HistorialEjercicioResponse;
import com.entrenamiento.app_entrenamiento.dto.ResultadoHistorialResponse;
import com.entrenamiento.app_entrenamiento.dto.ResumenDiaResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Entrenamiento;
import com.entrenamiento.app_entrenamiento.model.ResultadoSerie;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.EntrenamientoRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;
import com.entrenamiento.app_entrenamiento.service.mapper.ProgresoMapper;

// Progreso del jugador (acceso de "Lectura", decisión 41): resumen del día,
// estadísticas, historial general e historial por ejercicio. Solo lee.
@Service
@Transactional(readOnly = true)
public class ProgresoService {

    private final AccesoJugadorService accesoJugadorService;
    private final EntrenamientoService entrenamientoService;
    private final ResultadoSerieService resultadoSerieService;
    private final EntrenamientoRepository entrenamientoRepository;
    private final EjercicioRepository ejercicioRepository;
    private final UsuarioRepository usuarioRepository;
    private final Clock clock;

    public ProgresoService(
            AccesoJugadorService accesoJugadorService,
            EntrenamientoService entrenamientoService,
            ResultadoSerieService resultadoSerieService,
            EntrenamientoRepository entrenamientoRepository,
            EjercicioRepository ejercicioRepository,
            UsuarioRepository usuarioRepository,
            Clock clock) {

        this.accesoJugadorService = accesoJugadorService;
        this.entrenamientoService = entrenamientoService;
        this.resultadoSerieService = resultadoSerieService;
        this.entrenamientoRepository = entrenamientoRepository;
        this.ejercicioRepository = ejercicioRepository;
        this.usuarioRepository = usuarioRepository;
        this.clock = clock;
    }

    // Criterio mixto (se conserva de la web): series de la semana activa;
    // ejercicios, volumen y peso máximo de los resultados del día con fecha de hoy.
    public ResumenDiaResponse resumenDelDia(UsuarioAutenticado autenticado, int jugadorId, int dia) {
        accesoJugadorService.verificarLectura(autenticado, jugadorId);
        Usuario jugador = cargarJugador(jugadorId);
        Entrenamiento entrenamiento = entrenamientoRepository.findByJugadorIdAndDia(jugadorId, dia)
                .orElseThrow(() -> new RecursoNoEncontradoException("Día no encontrado"));

        LocalDate hoy = LocalDate.now(clock);
        int totales = entrenamientoService.obtenerTotalSeries(entrenamiento);
        int completadas = (int) entrenamientoService.obtenerSeriesCompletadasHoy(jugador, entrenamiento);
        List<ResultadoSerie> deHoy = resultadoSerieService.obtenerPorDiaYFecha(jugador, dia, hoy);

        return new ResumenDiaResponse(
                entrenamiento.getDia(),
                entrenamiento.getNombre(),
                hoy,
                totales,
                completadas,
                Math.max(totales - completadas, 0),
                totales == 0 ? 0 : completadas * 100.0 / totales,
                resultadoSerieService.contarEjerciciosDistintos(deHoy),
                resultadoSerieService.calcularVolumen(deHoy),
                resultadoSerieService.calcularPesoMaximo(deHoy));
    }

    // Del más reciente al más viejo.
    public List<ResultadoHistorialResponse> historial(UsuarioAutenticado autenticado, int jugadorId) {
        accesoJugadorService.verificarLectura(autenticado, jugadorId);
        return resultadoSerieService.obtenerTodas(cargarJugador(jugadorId)).stream()
                .map(ProgresoMapper::aHistorial)
                .toList();
    }

    public EstadisticasJugadorResponse estadisticas(UsuarioAutenticado autenticado, int jugadorId) {
        accesoJugadorService.verificarLectura(autenticado, jugadorId);
        List<ResultadoSerie> resultados = resultadoSerieService.obtenerTodas(cargarJugador(jugadorId));
        return new EstadisticasJugadorResponse(
                resultados.size(),
                resultadoSerieService.contarEjerciciosDistintos(resultados),
                resultadoSerieService.calcularVolumen(resultados),
                resultadoSerieService.calcularPesoMaximo(resultados));
    }

    public HistorialEjercicioResponse historialDeEjercicio(
            UsuarioAutenticado autenticado, int jugadorId, int ejercicioId) {

        accesoJugadorService.verificarLectura(autenticado, jugadorId);
        Ejercicio ejercicio = ejercicioRepository.findById(ejercicioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Ejercicio no encontrado"));
        List<ResultadoSerie> resultados = resultadoSerieService
                .obtenerPorEjercicio(cargarJugador(jugadorId), ejercicioId);

        return new HistorialEjercicioResponse(
                ejercicio.getId(),
                ejercicio.getNombre(),
                resultados.size(),
                resultadoSerieService.calcularPesoMaximo(resultados),
                resultadoSerieService.calcularVolumen(resultados),
                resultados.stream().map(ProgresoMapper::aHistorial).toList());
    }

    private Usuario cargarJugador(int jugadorId) {
        return usuarioRepository.findById(jugadorId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Jugador no encontrado"));
    }
}
