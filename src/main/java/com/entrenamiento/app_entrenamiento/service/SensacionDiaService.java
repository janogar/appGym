package com.entrenamiento.app_entrenamiento.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.SensacionDiaRequest;
import com.entrenamiento.app_entrenamiento.dto.SensacionDiaResponse;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.model.SensacionDia;
import com.entrenamiento.app_entrenamiento.model.ZonaDolor;
import com.entrenamiento.app_entrenamiento.repository.SensacionDiaRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;
import com.entrenamiento.app_entrenamiento.service.mapper.PlanAsignadoMapper;

// Sensación al terminar el día (cansancio, esfuerzo de la sesión, dolor y sus
// zonas; T149, decisión 160). Lo escribe, edita y borra solo el propio
// jugador (41) cuando tiene activa la función rpe; su entrenador, el ADMIN y
// otro jugador reciben 403 (13). Se lee con el plan, conservando los datos
// previos si la función se apaga. Un plan inactivo, un jugador desactivado o
// la función apagada dan 409. Con dolor 1 no puede haber zonas (400). "Hoy" y
// los instantes salen del Clock de app.zona-horaria.
@Service
@Transactional
public class SensacionDiaService {

    private final PlanAsignadoService planService;
    private final AccesoJugadorService acceso;
    private final SensacionDiaRepository sensaciones;
    private final Clock clock;

    public SensacionDiaService(
            PlanAsignadoService planService,
            AccesoJugadorService acceso,
            SensacionDiaRepository sensaciones,
            Clock clock) {

        this.planService = planService;
        this.acceso = acceso;
        this.sensaciones = sensaciones;
        this.clock = clock;
    }

    public SensacionDiaResponse crear(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int diaId, SensacionDiaRequest request) {

        PlanAsignadoDia dia = dia(planActivoConRpe(autenticado, jugadorId, planId), diaId);
        if (dia.getFechaActual().isAfter(LocalDate.now(clock))) {
            throw new DatosInvalidosException("El día todavía no llegó: no se puede cargar cómo terminaste.");
        }
        List<ZonaDolor> zonas = zonas(request);
        if (sensaciones.existsByDiaId(diaId)) {
            throw new ConflictoException("El día ya tiene una sensación registrada.");
        }
        SensacionDia sensacion = new SensacionDia(
                dia, request.cansancio(), request.esfuerzo(), request.dolor(), zonas, clock.instant());
        try {
            sensacion = sensaciones.saveAndFlush(sensacion);
        } catch (DataIntegrityViolationException e) {
            // Otro pedido registró el mismo día entre el chequeo y el insert.
            throw new ConflictoException("El día ya tiene una sensación registrada.");
        }
        return PlanAsignadoMapper.aSensacion(sensacion);
    }

    public SensacionDiaResponse editar(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int diaId, SensacionDiaRequest request) {

        SensacionDia sensacion = existente(planActivoConRpe(autenticado, jugadorId, planId), diaId);
        List<ZonaDolor> zonas = zonas(request);
        sensacion.editar(request.cansancio(), request.esfuerzo(), request.dolor(), zonas, clock.instant());
        return PlanAsignadoMapper.aSensacion(sensacion);
    }

    public void borrar(UsuarioAutenticado autenticado, int jugadorId, int planId, int diaId) {
        sensaciones.delete(existente(planActivoConRpe(autenticado, jugadorId, planId), diaId));
    }

    // Zonas sin repetir y en el orden del enum; null es ninguna. Con dolor 1
    // no puede haber zonas.
    private static List<ZonaDolor> zonas(SensacionDiaRequest request) {
        List<ZonaDolor> zonas = request.zonas() == null
                ? List.of()
                : request.zonas().stream().distinct().sorted().toList();
        if (!zonas.isEmpty() && request.dolor() == 1) {
            throw new DatosInvalidosException("Con dolor 1 no se pueden marcar zonas de dolor.");
        }
        return zonas;
    }

    private PlanAsignado planActivoConRpe(UsuarioAutenticado autenticado, int jugadorId, int planId) {
        acceso.verificarEscrituraPropia(autenticado, jugadorId);
        PlanAsignado plan = planService.delJugador(jugadorId, planId);
        if (!plan.isActivo()) {
            throw new ConflictoException("El plan no está activo: no se puede registrar la sensación del día.");
        }
        if (!plan.getJugador().isUsaRpe()) {
            throw new ConflictoException("La función de RPE no está activada para este jugador.");
        }
        return plan;
    }

    private SensacionDia existente(PlanAsignado plan, int diaId) {
        dia(plan, diaId);
        return sensaciones.findByDiaId(diaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("El día no tiene una sensación registrada"));
    }

    private static PlanAsignadoDia dia(PlanAsignado plan, int diaId) {
        return plan.getSemanas().stream()
                .flatMap(semana -> semana.getDias().stream())
                .filter(dia -> dia.getId() == diaId)
                .findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("Día no encontrado en el plan"));
    }
}
