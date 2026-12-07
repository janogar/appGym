package com.entrenamiento.app_entrenamiento.service;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.ComentarioDiaRequest;
import com.entrenamiento.app_entrenamiento.dto.ComentarioDiaResponse;
import com.entrenamiento.app_entrenamiento.model.ComentarioDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.repository.ComentarioDiaRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;
import com.entrenamiento.app_entrenamiento.service.mapper.PlanAsignadoMapper;

// Comentario del jugador por día del plan asignado (T32, decisión 36). Lo
// escribe, edita y borra solo el propio jugador (41); su entrenador, el ADMIN
// y otro jugador reciben 403 (13). Se lee con el plan (73). Un plan inactivo
// da 409, como los resultados (75). "Hoy" y los instantes salen del Clock de
// app.zona-horaria.
// - Alta: no en un día futuro (fecha actual del día después de hoy, 400); un
//   día que ya tiene comentario da 409, también si lo frena el UNIQUE.
// - Edición: guarda la fecha de edición; sin plazo, como el borrado.
@Service
@Transactional
public class ComentarioDiaService {

    private final PlanAsignadoService planService;
    private final AccesoJugadorService acceso;
    private final ComentarioDiaRepository comentarios;
    private final AvisoService avisos;
    private final Clock clock;

    public ComentarioDiaService(
            PlanAsignadoService planService,
            AccesoJugadorService acceso,
            ComentarioDiaRepository comentarios,
            AvisoService avisos,
            Clock clock) {

        this.planService = planService;
        this.acceso = acceso;
        this.comentarios = comentarios;
        this.avisos = avisos;
        this.clock = clock;
    }

    public ComentarioDiaResponse crear(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int diaId, ComentarioDiaRequest request) {

        PlanAsignadoDia dia = dia(planActivo(autenticado, jugadorId, planId), diaId);
        if (dia.getFechaActual().isAfter(LocalDate.now(clock))) {
            throw new DatosInvalidosException("El día todavía no llegó: no se puede comentar.");
        }
        if (comentarios.existsByDiaId(diaId)) {
            throw new ConflictoException("El día ya tiene un comentario.");
        }
        ComentarioDia comentario = new ComentarioDia(dia, request.texto(), clock.instant());
        try {
            comentario = comentarios.saveAndFlush(comentario);
        } catch (DataIntegrityViolationException e) {
            // Otro pedido comentó el mismo día entre el chequeo y el insert.
            throw new ConflictoException("El día ya tiene un comentario.");
        }
        avisos.comentarioDia(comentario);
        return PlanAsignadoMapper.aComentario(comentario);
    }

    public ComentarioDiaResponse editar(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int diaId, ComentarioDiaRequest request) {

        ComentarioDia comentario = existente(planActivo(autenticado, jugadorId, planId), diaId);
        comentario.editar(request.texto(), clock.instant());
        avisos.comentarioDia(comentario);
        return PlanAsignadoMapper.aComentario(comentario);
    }

    public void borrar(UsuarioAutenticado autenticado, int jugadorId, int planId, int diaId) {
        comentarios.delete(existente(planActivo(autenticado, jugadorId, planId), diaId));
    }

    // Marca como leído el comentario de un día (T83, decisión 125). Solo su
    // entrenador (403 otro entrenador, jugador o ADMIN; 409 jugador desactivado).
    // También funciona en un plan inactivo para poder limpiar comentarios previos.
    // Idempotente: repetirlo conserva el leidoEn original.
    public ComentarioDiaResponse marcarLeido(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int diaId) {

        acceso.verificarEscrituraPlan(autenticado, jugadorId);
        PlanAsignado plan = planService.delJugador(jugadorId, planId);
        ComentarioDia comentario = existente(plan, diaId);
        comentario.marcarLeido(clock.instant());
        return PlanAsignadoMapper.aComentario(comentario);
    }

    private PlanAsignado planActivo(UsuarioAutenticado autenticado, int jugadorId, int planId) {
        acceso.verificarEscrituraPropia(autenticado, jugadorId);
        PlanAsignado plan = planService.delJugador(jugadorId, planId);
        if (!plan.isActivo()) {
            throw new ConflictoException("El plan no está activo: no se puede comentar.");
        }
        return plan;
    }

    private ComentarioDia existente(PlanAsignado plan, int diaId) {
        dia(plan, diaId);
        return comentarios.findByDiaId(diaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("El día no tiene un comentario"));
    }

    private static PlanAsignadoDia dia(PlanAsignado plan, int diaId) {
        return plan.getSemanas().stream()
                .flatMap(semana -> semana.getDias().stream())
                .filter(dia -> dia.getId() == diaId)
                .findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("Día no encontrado en el plan"));
    }
}
