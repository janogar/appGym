package com.entrenamiento.app_entrenamiento.service;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.HistorialEjercicioPlanResponse;
import com.entrenamiento.app_entrenamiento.dto.ProgresoPlanResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoCircuitoRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSeriePlanRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;
import com.entrenamiento.app_entrenamiento.service.mapper.ProgresoPlanMapper;

// Progreso sobre el plan asignado (T31, decisión 76): cumplimiento y volumen
// por semana ISO de un plan, y el historial con el peso máximo de un ejercicio.
// Leen el jugador, su entrenador y el ADMIN (decisiones 13 y 41). "Hoy" sale
// del Clock de app.zona-horaria. Los endpoints de progreso del modelo viejo
// (ProgresoService) siguen hasta T33.
@Service
@Transactional(readOnly = true)
public class ProgresoPlanService {

    private final PlanAsignadoService planService;
    private final AccesoJugadorService acceso;
    private final ResultadoSeriePlanRepository resultados;
    private final ResultadoCircuitoRepository resultadosCircuito;
    private final EjercicioRepository ejercicios;
    private final Clock clock;

    public ProgresoPlanService(
            PlanAsignadoService planService,
            AccesoJugadorService acceso,
            ResultadoSeriePlanRepository resultados,
            ResultadoCircuitoRepository resultadosCircuito,
            EjercicioRepository ejercicios,
            Clock clock) {

        this.planService = planService;
        this.acceso = acceso;
        this.resultados = resultados;
        this.resultadosCircuito = resultadosCircuito;
        this.ejercicios = ejercicios;
        this.clock = clock;
    }

    // Un plan del jugador, activo o no; uno de otro jugador o inexistente, 404.
    public ProgresoPlanResponse delPlan(UsuarioAutenticado autenticado, int jugadorId, int planId) {
        acceso.verificarLectura(autenticado, jugadorId);
        PlanAsignado plan = planService.delJugador(jugadorId, planId);
        return ProgresoPlanMapper.aProgreso(
                plan, resultados.findByPlanId(planId), resultadosCircuito.findByPlanId(planId), LocalDate.now(clock));
    }

    // Todos los resultados del jugador en el ejercicio, de cualquier plan.
    public HistorialEjercicioPlanResponse historialDeEjercicio(
            UsuarioAutenticado autenticado, int jugadorId, int ejercicioId) {

        acceso.verificarLectura(autenticado, jugadorId);
        Ejercicio ejercicio = ejercicios.findById(ejercicioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Ejercicio no encontrado"));
        return ProgresoPlanMapper.aHistorial(
                ejercicio, resultados.findByJugadorIdAndEjercicioIdOrderByFechaDescIdDesc(jugadorId, ejercicioId));
    }
}
