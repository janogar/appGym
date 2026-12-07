package com.entrenamiento.app_entrenamiento.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.ResultadoCircuitoRequest;
import com.entrenamiento.app_entrenamiento.dto.ResultadoCircuitoResponse;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoEjercicio;
import com.entrenamiento.app_entrenamiento.model.ResultadoCircuito;
import com.entrenamiento.app_entrenamiento.repository.ResultadoCircuitoRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;
import com.entrenamiento.app_entrenamiento.service.mapper.PlanAsignadoMapper;

// Resultados de los circuitos del plan asignado (T129, decisión 154).
// Aplica las reglas del resultado de una serie (decisión 75): escribe solo el
// propio jugador, en un día de hoy o pasado de su plan activo, una vez por
// circuito (ligado al primer ejercicio del circuito), con 7 días para editar
// o borrar desde la carga.
@Service
@Transactional
public class ResultadoCircuitoService {

    static final int DIAS_DE_EDICION = 7;

    private final PlanAsignadoService planService;
    private final AccesoJugadorService acceso;
    private final ResultadoCircuitoRepository resultados;
    private final AvisoService avisos;
    private final Clock clock;

    public ResultadoCircuitoService(
            PlanAsignadoService planService,
            AccesoJugadorService acceso,
            ResultadoCircuitoRepository resultados,
            AvisoService avisos,
            Clock clock) {

        this.planService = planService;
        this.acceso = acceso;
        this.resultados = resultados;
        this.avisos = avisos;
        this.clock = clock;
    }

    public ResultadoCircuitoResponse registrar(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int ejercicioId, ResultadoCircuitoRequest request) {

        PlanAsignado plan = planActivo(autenticado, jugadorId, planId);
        PlanAsignadoEjercicio delDia = ejercicioCircuito(plan, ejercicioId);
        PlanAsignadoDia dia = delDia.getDia();
        LocalDate hoy = LocalDate.now(clock);
        if (dia.getFechaActual().isAfter(hoy)) {
            throw new DatosInvalidosException("El día todavía no llegó: no se puede registrar el circuito.");
        }
        List<Integer> tiempos = validarTiempos(request);
        if (resultados.existsByEjercicioDiaId(ejercicioId)) {
            throw new ConflictoException("El circuito ya está registrado.");
        }
        ResultadoCircuito resultado = new ResultadoCircuito(
                delDia, plan.getJugador(), dia.getFechaActual(), clock.instant());
        resultado.cargar(request.vueltasCompletadas(), request.duracionSegundos(), tiempos);
        try {
            resultado = resultados.saveAndFlush(resultado);
        } catch (DataIntegrityViolationException e) {
            // Otro pedido registró el mismo circuito entre el chequeo y el insert.
            throw new ConflictoException("El circuito ya está registrado.");
        }
        avisos.resultadoCargado(dia);
        return PlanAsignadoMapper.aResultadoCircuito(resultado);
    }

    public ResultadoCircuitoResponse editar(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int ejercicioId, ResultadoCircuitoRequest request) {

        PlanAsignado plan = planActivo(autenticado, jugadorId, planId);
        ResultadoCircuito resultado = editable(plan, ejercicioId);
        List<Integer> tiempos = validarTiempos(request);
        resultado.cargar(request.vueltasCompletadas(), request.duracionSegundos(), tiempos);
        return PlanAsignadoMapper.aResultadoCircuito(resultado);
    }

    public void borrar(UsuarioAutenticado autenticado, int jugadorId, int planId, int ejercicioId) {
        PlanAsignado plan = planActivo(autenticado, jugadorId, planId);
        resultados.delete(editable(plan, ejercicioId));
    }

    private PlanAsignado planActivo(UsuarioAutenticado autenticado, int jugadorId, int planId) {
        acceso.verificarEscrituraPropia(autenticado, jugadorId);
        PlanAsignado plan = planService.delJugador(jugadorId, planId);
        if (!plan.isActivo()) {
            throw new ConflictoException("El plan no está activo: no se pueden cargar resultados.");
        }
        return plan;
    }

    private ResultadoCircuito editable(PlanAsignado plan, int ejercicioId) {
        ejercicioCircuito(plan, ejercicioId);
        ResultadoCircuito resultado = resultados.findByEjercicioDiaId(ejercicioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("El circuito no tiene un resultado registrado"));
        LocalDate cargado = LocalDate.ofInstant(resultado.getRegistradoEn(), clock.getZone());
        if (LocalDate.now(clock).isAfter(cargado.plusDays(DIAS_DE_EDICION))) {
            throw new DatosInvalidosException(
                    "Pasaron más de " + DIAS_DE_EDICION + " días desde la carga: el resultado ya no se puede cambiar.");
        }
        return resultado;
    }

    private static List<Integer> validarTiempos(ResultadoCircuitoRequest request) {
        List<Integer> tiempos = request.tiemposVueltas();
        if (tiempos == null || tiempos.isEmpty()) {
            return List.of();
        }
        if (tiempos.size() != request.vueltasCompletadas()) {
            throw new DatosInvalidosException(
                    "La cantidad de tiempos por vuelta debe coincidir con las vueltas completadas.");
        }
        return tiempos;
    }

    private static PlanAsignadoEjercicio ejercicioCircuito(PlanAsignado plan, int ejercicioId) {
        PlanAsignadoEjercicio delDia = plan.getSemanas().stream()
                .flatMap(semana -> semana.getDias().stream())
                .flatMap(dia -> dia.getEjercicios().stream())
                .filter(ejercicio -> ejercicio.getId() == ejercicioId)
                .findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("Ejercicio no encontrado en el plan"));
        if (!delDia.isCircuito()) {
            throw new DatosInvalidosException("El ejercicio no es el inicio de un circuito.");
        }
        return delDia;
    }
}
