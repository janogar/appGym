package com.entrenamiento.app_entrenamiento.service;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.EstadoDiaRequest;
import com.entrenamiento.app_entrenamiento.dto.EstadoDiaResponse;
import com.entrenamiento.app_entrenamiento.model.EstadoDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.repository.EstadoDiaRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;
import com.entrenamiento.app_entrenamiento.service.mapper.PlanAsignadoMapper;

// Estado previo del día ("cómo llega": sueño, fatiga y dolor; T86, decisión
// 128). Lo escribe, edita y borra solo el propio jugador (41) cuando tiene
// activa la función rpe; su entrenador, el ADMIN y otro jugador reciben 403
// (13). Se lee con el plan, conservando los datos previos si la función se
// apaga. Un plan inactivo, un jugador desactivado o la función apagada dan
// 409. "Hoy" y los instantes salen del Clock de app.zona-horaria.
@Service
@Transactional
public class EstadoDiaService {

    private final PlanAsignadoService planService;
    private final AccesoJugadorService acceso;
    private final EstadoDiaRepository estados;
    private final Clock clock;

    public EstadoDiaService(
            PlanAsignadoService planService,
            AccesoJugadorService acceso,
            EstadoDiaRepository estados,
            Clock clock) {

        this.planService = planService;
        this.acceso = acceso;
        this.estados = estados;
        this.clock = clock;
    }

    public EstadoDiaResponse crear(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int diaId, EstadoDiaRequest request) {

        PlanAsignadoDia dia = dia(planActivoConRpe(autenticado, jugadorId, planId), diaId);
        if (dia.getFechaActual().isAfter(LocalDate.now(clock))) {
            throw new DatosInvalidosException("El día todavía no llegó: no se puede cargar cómo llegás.");
        }
        if (estados.existsByDiaId(diaId)) {
            throw new ConflictoException("El día ya tiene un estado registrado.");
        }
        EstadoDia estado = new EstadoDia(dia, request.sueno(), request.fatiga(), request.dolor(), clock.instant());
        try {
            estado = estados.saveAndFlush(estado);
        } catch (DataIntegrityViolationException e) {
            // Otro pedido registró el mismo día entre el chequeo y el insert.
            throw new ConflictoException("El día ya tiene un estado registrado.");
        }
        return PlanAsignadoMapper.aEstado(estado);
    }

    public EstadoDiaResponse editar(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int diaId, EstadoDiaRequest request) {

        EstadoDia estado = existente(planActivoConRpe(autenticado, jugadorId, planId), diaId);
        estado.editar(request.sueno(), request.fatiga(), request.dolor(), clock.instant());
        return PlanAsignadoMapper.aEstado(estado);
    }

    public void borrar(UsuarioAutenticado autenticado, int jugadorId, int planId, int diaId) {
        estados.delete(existente(planActivoConRpe(autenticado, jugadorId, planId), diaId));
    }

    private PlanAsignado planActivoConRpe(UsuarioAutenticado autenticado, int jugadorId, int planId) {
        acceso.verificarEscrituraPropia(autenticado, jugadorId);
        PlanAsignado plan = planService.delJugador(jugadorId, planId);
        if (!plan.isActivo()) {
            throw new ConflictoException("El plan no está activo: no se puede registrar el estado del día.");
        }
        if (!plan.getJugador().isUsaRpe()) {
            throw new ConflictoException("La función de RPE no está activada para este jugador.");
        }
        return plan;
    }

    private EstadoDia existente(PlanAsignado plan, int diaId) {
        dia(plan, diaId);
        return estados.findByDiaId(diaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("El día no tiene un estado registrado"));
    }

    private static PlanAsignadoDia dia(PlanAsignado plan, int diaId) {
        return plan.getSemanas().stream()
                .flatMap(semana -> semana.getDias().stream())
                .filter(dia -> dia.getId() == diaId)
                .findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("Día no encontrado en el plan"));
    }
}
