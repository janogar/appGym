package com.entrenamiento.app_entrenamiento.service;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.ResultadoPlanRequest;
import com.entrenamiento.app_entrenamiento.dto.ResultadoPlanResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSerie;
import com.entrenamiento.app_entrenamiento.model.RegistroRM;
import com.entrenamiento.app_entrenamiento.model.ResultadoSeriePlan;
import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSeriePlanRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;
import com.entrenamiento.app_entrenamiento.service.mapper.PlanAsignadoMapper;
import com.entrenamiento.app_entrenamiento.service.mapper.RegistroRMMapper;

// Resultados de las series del plan asignado (T30, decisión 75). Escribe solo
// el propio jugador (41); su entrenador, el ADMIN y otro jugador reciben 403
// (13, 32). Un plan inactivo da 409, como la edición (73). "Hoy" sale del
// Clock de app.zona-horaria.
// - Alta: no en un día futuro (fecha actual del día después de hoy, 400); una
//   serie ya registrada da 409, también si la frena el UNIQUE de la base.
// - Edición y borrado: hasta 7 días después de la carga (32); después, 400.
// - RM (68, 155): sube solo con 1 repetición (sin parte 2), un peso que
//   supera el RM vigente del ejercicio de la serie y si el ejercicio no tiene
//   rmBase configurado; el RM nuevo lleva fecha de hoy y queda como ALTA_RM en
//   la auditoría. Nunca baja: borrar o editar un resultado no toca el RM.
@Service
@Transactional
public class ResultadoPlanService {

    static final int DIAS_DE_EDICION = 7;

    private final PlanAsignadoService planService;
    private final AccesoJugadorService acceso;
    private final ResultadoSeriePlanRepository resultados;
    private final RegistroRMRepository registrosRM;
    private final AuditoriaService auditoria;
    private final AvisoService avisos;
    private final Clock clock;

    public ResultadoPlanService(
            PlanAsignadoService planService,
            AccesoJugadorService acceso,
            ResultadoSeriePlanRepository resultados,
            RegistroRMRepository registrosRM,
            AuditoriaService auditoria,
            AvisoService avisos,
            Clock clock) {

        this.planService = planService;
        this.acceso = acceso;
        this.resultados = resultados;
        this.registrosRM = registrosRM;
        this.auditoria = auditoria;
        this.avisos = avisos;
        this.clock = clock;
    }

    public ResultadoPlanResponse registrar(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int serieId, ResultadoPlanRequest request) {

        PlanAsignado plan = planActivo(autenticado, jugadorId, planId);
        PlanAsignadoSerie serie = serie(plan, serieId);
        PlanAsignadoDia dia = serie.getEjercicioDia().getDia();
        LocalDate hoy = LocalDate.now(clock);
        if (dia.getFechaActual().isAfter(hoy)) {
            throw new DatosInvalidosException("El día todavía no llegó: no se puede registrar un resultado.");
        }
        if (resultados.existsBySerieId(serieId)) {
            throw new ConflictoException("La serie ya está registrada.");
        }
        if (request.rpe() != null && !plan.getJugador().isUsaRpe()) {
            throw new ConflictoException("La función de RPE no está activada para este jugador.");
        }
        Ejercicio ejercicio = serie.getEjercicioDia().getEjercicio();
        ResultadoSeriePlan resultado = new ResultadoSeriePlan(
                serie, plan.getJugador(), ejercicio, dia.getFechaActual(), clock.instant());
        cargar(resultado, request, request.rpe());
        try {
            resultado = resultados.saveAndFlush(resultado);
        } catch (DataIntegrityViolationException e) {
            // Otro pedido registró la misma serie entre el chequeo y el insert.
            throw new ConflictoException("La serie ya está registrada.");
        }
        avisos.resultadoCargado(dia);
        return PlanAsignadoMapper.aResultado(resultado, subirRM(autenticado, plan, resultado, hoy));
    }

    public ResultadoPlanResponse editar(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int serieId, ResultadoPlanRequest request) {

        PlanAsignado plan = planActivo(autenticado, jugadorId, planId);
        if (request.rpe() != null && !plan.getJugador().isUsaRpe()) {
            throw new ConflictoException("La función de RPE no está activada para este jugador.");
        }
        ResultadoSeriePlan resultado = editable(plan, serieId);
        Integer rpe = plan.getJugador().isUsaRpe() ? request.rpe() : resultado.getRpe();
        cargar(resultado, request, rpe);
        return PlanAsignadoMapper.aResultado(resultado, subirRM(autenticado, plan, resultado, LocalDate.now(clock)));
    }

    public void borrar(UsuarioAutenticado autenticado, int jugadorId, int planId, int serieId) {
        PlanAsignado plan = planActivo(autenticado, jugadorId, planId);
        resultados.delete(editable(plan, serieId));
    }

    private PlanAsignado planActivo(UsuarioAutenticado autenticado, int jugadorId, int planId) {
        acceso.verificarEscrituraPropia(autenticado, jugadorId);
        PlanAsignado plan = planService.delJugador(jugadorId, planId);
        if (!plan.isActivo()) {
            throw new ConflictoException("El plan no está activo: no se pueden cargar resultados.");
        }
        return plan;
    }

    // El resultado de la serie, si todavía está dentro de los 7 días.
    private ResultadoSeriePlan editable(PlanAsignado plan, int serieId) {
        serie(plan, serieId);
        ResultadoSeriePlan resultado = resultados.findBySerieId(serieId)
                .orElseThrow(() -> new RecursoNoEncontradoException("La serie no tiene un resultado registrado"));
        LocalDate cargado = LocalDate.ofInstant(resultado.getRegistradoEn(), clock.getZone());
        if (LocalDate.now(clock).isAfter(cargado.plusDays(DIAS_DE_EDICION))) {
            throw new DatosInvalidosException(
                    "Pasaron más de " + DIAS_DE_EDICION + " días desde la carga: el resultado ya no se puede cambiar.");
        }
        return resultado;
    }

    private static void cargar(ResultadoSeriePlan resultado, ResultadoPlanRequest request, Integer rpe) {
        resultado.cargar(
                request.peso(),
                request.repeticiones(),
                request.repeticionesParte2(),
                request.duracionSegundos(),
                request.alturaSaltoCm(),
                rpe);
    }

    // Decisiones 68 y 155: 1 repetición, sin parte 2, más peso que el RM
    // vigente (o sin RM) y solo en ejercicios con RM propio (sin rmBase).
    // El alta queda en la auditoría.
    private boolean subirRM(
            UsuarioAutenticado autenticado, PlanAsignado plan, ResultadoSeriePlan resultado, LocalDate hoy) {

        Ejercicio ejercicio = resultado.getEjercicio();
        if (ejercicio.getRmBase() != null) {
            return false;
        }
        Integer parte2 = resultado.getRepeticionesParte2();
        boolean unaRepeticion = resultado.getRepeticiones() == 1 && (parte2 == null || parte2 == 0);
        double peso = resultado.getPeso();
        int jugadorId = plan.getJugador().getId();
        if (!unaRepeticion || peso <= 0 || peso <= rmVigente(jugadorId, ejercicio.getId())) {
            return false;
        }
        RegistroRM nuevo = new RegistroRM(ejercicio, peso, hoy);
        nuevo.setJugador(plan.getJugador());
        registrosRM.save(nuevo);
        avisos.rmNuevo(plan.getJugador(), ejercicio);
        auditoria.registrar(TipoEventoAuditoria.ALTA_RM, autenticado.id(), jugadorId,
                RegistroRMService.detalleAltaRM(ejercicio.getId(), peso, "resultado"));
        return true;
    }

    // RM vigente (decisión 28); 0 si no hay ninguno.
    private double rmVigente(int jugadorId, int ejercicioId) {
        return registrosRM.findByJugadorIdAndEjercicioId(jugadorId, ejercicioId).stream()
                .max(RegistroRMMapper.VIGENCIA)
                .map(RegistroRM::getPeso)
                .orElse(0.0);
    }

    private static PlanAsignadoSerie serie(PlanAsignado plan, int serieId) {
        return plan.getSemanas().stream()
                .flatMap(semana -> semana.getDias().stream())
                .flatMap(dia -> dia.getEjercicios().stream())
                .flatMap(ejercicio -> ejercicio.getSeries().stream())
                .filter(serie -> serie.getId() == serieId)
                .findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("Serie no encontrada en el plan"));
    }
}
