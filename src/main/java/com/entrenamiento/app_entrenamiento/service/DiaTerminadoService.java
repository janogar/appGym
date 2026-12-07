package com.entrenamiento.app_entrenamiento.service;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.DiaTerminadoResponse;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

// Botón "Día terminado" (T143, decisión 159). Lo toca solo el propio jugador
// (41); su entrenador, el ADMIN y otro jugador reciben 403 (13). Un plan
// inactivo da 409 y un día futuro (fecha actual después de hoy), 400. Marcar
// guarda terminadoEn y avisa al entrenador (una sola vez por día); quitar solo
// borra terminadoEn y no vuelve a avisar. Los dos son idempotentes.
@Service
@Transactional
public class DiaTerminadoService {

    private final PlanAsignadoService planService;
    private final AccesoJugadorService acceso;
    private final AvisoService avisos;
    private final Clock clock;

    public DiaTerminadoService(
            PlanAsignadoService planService,
            AccesoJugadorService acceso,
            AvisoService avisos,
            Clock clock) {

        this.planService = planService;
        this.acceso = acceso;
        this.avisos = avisos;
        this.clock = clock;
    }

    public DiaTerminadoResponse marcar(UsuarioAutenticado autenticado, int jugadorId, int planId, int diaId) {
        PlanAsignadoDia dia = diaDeHoyOPasado(autenticado, jugadorId, planId, diaId);
        dia.marcarTerminado(clock.instant());
        avisos.diaTerminado(dia);
        return new DiaTerminadoResponse(dia.getId(), dia.getTerminadoEn());
    }

    public void quitar(UsuarioAutenticado autenticado, int jugadorId, int planId, int diaId) {
        diaDeHoyOPasado(autenticado, jugadorId, planId, diaId).quitarTerminado();
    }

    private PlanAsignadoDia diaDeHoyOPasado(UsuarioAutenticado autenticado, int jugadorId, int planId, int diaId) {
        acceso.verificarEscrituraPropia(autenticado, jugadorId);
        PlanAsignado plan = planService.delJugador(jugadorId, planId);
        if (!plan.isActivo()) {
            throw new ConflictoException("El plan no está activo: no se puede marcar el día.");
        }
        PlanAsignadoDia dia = plan.getSemanas().stream()
                .flatMap(semana -> semana.getDias().stream())
                .filter(delPlan -> delPlan.getId() == diaId)
                .findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("Día no encontrado en el plan"));
        if (dia.getFechaActual().isAfter(LocalDate.now(clock))) {
            throw new DatosInvalidosException("El día todavía no llegó: no se puede marcar como terminado.");
        }
        return dia;
    }
}
