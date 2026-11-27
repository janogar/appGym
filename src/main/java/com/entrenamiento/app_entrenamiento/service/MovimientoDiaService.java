package com.entrenamiento.app_entrenamiento.service;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.PlanAsignadoResponse;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSeriePlanRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

// Mover un día del plan asignado (T29): cambia su fechaActual; fechaOriginal y
// el número no cambian (decisión 23). Mueven el propio jugador y su
// entrenador (41); el ADMIN, otro jugador y un entrenador ajeno reciben 403.
// Un plan inactivo da 409, como la edición (73).
// - Jugador: solo días sin resultados, nunca a una fecha pasada ni desde un
//   día pasado (400), y no un día que movió el entrenador (409, decisión 24).
//   "Hoy" sale del Clock de app.zona-horaria.
// - Entrenador: a cualquier fecha; el día queda fijado para el jugador.
// Dos días pueden quedar en la misma fecha y un día puede salir de su semana.
@Service
@Transactional
public class MovimientoDiaService {

    private final PlanAsignadoService planService;
    private final AccesoJugadorService acceso;
    private final ResultadoSeriePlanRepository resultados;
    private final Clock clock;

    public MovimientoDiaService(
            PlanAsignadoService planService,
            AccesoJugadorService acceso,
            ResultadoSeriePlanRepository resultados,
            Clock clock) {

        this.planService = planService;
        this.acceso = acceso;
        this.resultados = resultados;
        this.clock = clock;
    }

    public PlanAsignadoResponse mover(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int diaId, LocalDate fecha) {

        boolean esJugador = autenticado.rol() == Rol.JUGADOR;
        if (esJugador) {
            acceso.verificarEscrituraPropia(autenticado, jugadorId);
        } else {
            acceso.verificarEscrituraPlan(autenticado, jugadorId);
        }
        PlanAsignado plan = planService.delJugador(jugadorId, planId);
        if (!plan.isActivo()) {
            throw new ConflictoException("El plan no está activo: no se puede mover un día.");
        }
        PlanAsignadoDia dia = dia(plan, diaId);
        if (esJugador) {
            verificarJugador(dia, fecha);
        }
        dia.mover(fecha, !esJugador);
        return planService.respuesta(plan);
    }

    private void verificarJugador(PlanAsignadoDia dia, LocalDate fecha) {
        if (dia.isMovidoPorEntrenador()) {
            throw new ConflictoException("El entrenador fijó la fecha de este día: no se puede mover.");
        }
        LocalDate hoy = LocalDate.now(clock);
        if (dia.getFechaActual().isBefore(hoy)) {
            throw new DatosInvalidosException("El día ya pasó: no se puede mover.");
        }
        if (fecha.isBefore(hoy)) {
            throw new DatosInvalidosException("No se puede mover un día a una fecha pasada.");
        }
        if (resultados.existsByDiaId(dia.getId())) {
            throw new DatosInvalidosException("El día tiene resultados: no se puede mover.");
        }
    }

    private static PlanAsignadoDia dia(PlanAsignado plan, int diaId) {
        return plan.getSemanas().stream()
                .flatMap(semana -> semana.getDias().stream())
                .filter(dia -> dia.getId() == diaId)
                .findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("Día no encontrado en el plan"));
    }
}
