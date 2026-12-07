package com.entrenamiento.app_entrenamiento.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.PlanAsignadoListaResponse;
import com.entrenamiento.app_entrenamiento.dto.PlanAsignadoResponse;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.repository.ComentarioDiaRepository;
import com.entrenamiento.app_entrenamiento.repository.EstadoDiaRepository;
import com.entrenamiento.app_entrenamiento.repository.SensacionDiaRepository;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoCircuitoRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSeriePlanRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;
import com.entrenamiento.app_entrenamiento.service.mapper.PlanAsignadoMapper;

// Lectura de los planes asignados de un jugador (T28): los leen el jugador,
// su entrenador y el ADMIN (decisiones 13 y 41). El plan completo lleva la
// fecha de cada día y los kilos de cada serie con el RM según la fecha
// (decisión 29), si cada serie está hecha (33, T30) y el comentario de cada
// día (36, T32); "hoy" sale del Clock de app.zona-horaria.
@Service
@Transactional
public class PlanAsignadoService {

    private final PlanAsignadoRepository planes;
    private final RegistroRMRepository registrosRM;
    private final ResultadoSeriePlanRepository resultados;
    private final ResultadoCircuitoRepository resultadosCircuito;
    private final ComentarioDiaRepository comentarios;
    private final EstadoDiaRepository estados;
    private final SensacionDiaRepository sensaciones;
    private final AccesoJugadorService acceso;
    private final Clock clock;

    public PlanAsignadoService(
            PlanAsignadoRepository planes,
            RegistroRMRepository registrosRM,
            ResultadoSeriePlanRepository resultados,
            ResultadoCircuitoRepository resultadosCircuito,
            ComentarioDiaRepository comentarios,
            EstadoDiaRepository estados,
            SensacionDiaRepository sensaciones,
            AccesoJugadorService acceso,
            Clock clock) {

        this.planes = planes;
        this.registrosRM = registrosRM;
        this.resultados = resultados;
        this.resultadosCircuito = resultadosCircuito;
        this.comentarios = comentarios;
        this.estados = estados;
        this.sensaciones = sensaciones;
        this.acceso = acceso;
        this.clock = clock;
    }

    // El plan activo del jugador; 404 si no tiene.
    @Transactional(readOnly = true)
    public PlanAsignadoResponse activo(UsuarioAutenticado autenticado, int jugadorId) {
        acceso.verificarLectura(autenticado, jugadorId);
        PlanAsignado plan = planes.findByJugadorIdAndActivoTrue(jugadorId)
                .orElseThrow(() -> new RecursoNoEncontradoException("El jugador no tiene un plan activo"));
        return respuesta(plan);
    }

    // Todos sus planes, activos e inactivos, del más nuevo al más viejo.
    @Transactional(readOnly = true)
    public List<PlanAsignadoListaResponse> listar(UsuarioAutenticado autenticado, int jugadorId) {
        acceso.verificarLectura(autenticado, jugadorId);
        return planes.findByJugadorIdOrderByAsignadoEnDescIdDesc(jugadorId).stream()
                .map(PlanAsignadoMapper::aLista)
                .toList();
    }

    // Un plan del jugador, activo o no; uno de otro jugador o inexistente, 404.
    @Transactional(readOnly = true)
    public PlanAsignadoResponse obtener(UsuarioAutenticado autenticado, int jugadorId, int planId) {
        acceso.verificarLectura(autenticado, jugadorId);
        return respuesta(delJugador(jugadorId, planId));
    }

    // También lo usan EdicionPlanAsignadoService, MovimientoDiaService,
    // ResultadoPlanService, ComentarioDiaService, EstadoDiaService y SensacionDiaService.
    PlanAsignado delJugador(int jugadorId, int planId) {
        return planes.findById(planId)
                .filter(plan -> plan.getJugador().getId() == jugadorId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Plan no encontrado"));
    }

    PlanAsignadoResponse respuesta(PlanAsignado plan) {
        return PlanAsignadoMapper.aResponse(
                plan,
                registrosRM.findByJugadorId(plan.getJugador().getId()),
                resultados.findByPlanId(plan.getId()),
                resultadosCircuito.findByPlanId(plan.getId()),
                comentarios.findByPlanId(plan.getId()),
                estados.findByPlanId(plan.getId()),
                sensaciones.findByPlanId(plan.getId()),
                LocalDate.now(clock));
    }
}
