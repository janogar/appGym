package com.entrenamiento.app_entrenamiento.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.CrearPlantillaRequest;
import com.entrenamiento.app_entrenamiento.dto.PlanAsignadoResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoEjercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSemana;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSerie;
import com.entrenamiento.app_entrenamiento.model.TipoCarga;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSeriePlanRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

// Edición del plan asignado (T28), con las operaciones de la edición de
// plantillas (decisión 71) salvo borrar el plan y mover un día (T29). Edita
// solo el entrenador del jugador (decisiones 24 y 41); el ADMIN y el jugador
// reciben 403. Un plan inactivo no se edita (409). Una parte inexistente o de
// otro plan, 404. La plantilla de origen no cambia (decisión 26).
// Al quitar o mover, semanas, ejercicios y series se renumeran sin huecos; los
// días conservan su número y, si su semana cambia de número, toman la fecha
// que les da la fórmula (decisión 22). Los UNIQUE de orden se comprueban al
// confirmar (V11).
@Service
@Transactional
public class EdicionPlanAsignadoService {

    private final PlanAsignadoRepository planes;
    private final EjercicioRepository ejercicios;
    private final PlanAsignadoService planService;
    private final AccesoJugadorService acceso;
    private final ResultadoSeriePlanRepository resultados;
    private final VocabularioEntrenadorService vocabulario;

    public EdicionPlanAsignadoService(
            PlanAsignadoRepository planes,
            EjercicioRepository ejercicios,
            PlanAsignadoService planService,
            AccesoJugadorService acceso,
            ResultadoSeriePlanRepository resultados,
            VocabularioEntrenadorService vocabulario) {

        this.planes = planes;
        this.ejercicios = ejercicios;
        this.planService = planService;
        this.acceso = acceso;
        this.resultados = resultados;
        this.vocabulario = vocabulario;
    }

    public PlanAsignadoResponse renombrar(UsuarioAutenticado autenticado, int jugadorId, int planId, String nombre) {
        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        String limpio = PlantillaService.limpiar(nombre);
        if (limpio == null) {
            throw new DatosInvalidosException("El plan necesita un nombre.");
        }
        plan.renombrar(limpio);
        return planService.respuesta(plan);
    }

    // Semanas

    public PlanAsignadoResponse agregarSemana(
            UsuarioAutenticado autenticado, int jugadorId, int planId, CrearPlantillaRequest.Semana request) {

        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        PlanAsignadoSemana semana = plan.agregarSemana(plan.getSemanas().size() + 1);
        Map<Integer, Ejercicio> cargados = new HashMap<>();
        for (CrearPlantillaRequest.Dia dia : request.dias()) {
            agregarDia(semana, dia, cargados);
        }
        return guardar(plan);
    }

    public PlanAsignadoResponse quitarSemana(UsuarioAutenticado autenticado, int jugadorId, int planId, int semanaId) {
        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        plan.quitarSemana(semana(plan, semanaId));
        return planService.respuesta(plan);
    }

    public PlanAsignadoResponse moverSemana(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int semanaId, int posicion) {

        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        PlanAsignadoSemana semana = semana(plan, semanaId);
        validarPosicion(posicion, plan.getSemanas());
        plan.moverSemana(semana, posicion);
        return planService.respuesta(plan);
    }

    // Días

    public PlanAsignadoResponse agregarDia(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int semanaId, CrearPlantillaRequest.Dia request) {

        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        agregarDia(semana(plan, semanaId), request, new HashMap<>());
        return guardar(plan);
    }

    public PlanAsignadoResponse quitarDia(UsuarioAutenticado autenticado, int jugadorId, int planId, int diaId) {
        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        PlanAsignadoDia dia = dia(plan, diaId);
        dia.getSemana().quitarDia(dia);
        return planService.respuesta(plan);
    }

    public PlanAsignadoResponse renombrarDia(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int diaId, String nombre) {

        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        dia(plan, diaId).renombrar(PlantillaService.limpiar(nombre));
        return planService.respuesta(plan);
    }

    // Todo el contenido del día por los ejercicios nuevos, como en la
    // plantilla (decisión 139). Con alguna serie hecha en el día, 409. Se
    // validan antes de tocar nada: todo o nada.
    public PlanAsignadoResponse reemplazarDia(
            UsuarioAutenticado autenticado,
            int jugadorId,
            int planId,
            int diaId,
            List<CrearPlantillaRequest.Ejercicio> request) {

        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        PlanAsignadoDia dia = dia(plan, diaId);
        if (resultados.existsByDiaId(dia.getId())) {
            throw new ConflictoException("El día tiene series hechas: no se puede reemplazar su contenido.");
        }
        Map<Integer, Ejercicio> cargados = new HashMap<>();
        EdicionPlantillaService.validarDia(request, ejercicioId -> ejercicio(ejercicioId, cargados));
        for (PlanAsignadoEjercicio anterior : List.copyOf(dia.getEjercicios())) {
            dia.quitarEjercicio(anterior);
        }
        agregarEjercicios(dia, request, cargados);
        vocabulario.registrarConfirmaciones(autenticado.id(), request, cargados);
        return guardar(plan);
    }

    // Ejercicios del día

    public PlanAsignadoResponse agregarEjercicio(
            UsuarioAutenticado autenticado,
            int jugadorId,
            int planId,
            int diaId,
            CrearPlantillaRequest.Ejercicio request) {

        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        Map<Integer, Ejercicio> cargados = new HashMap<>();
        agregarEjercicios(dia(plan, diaId), List.of(request), cargados);
        vocabulario.registrarConfirmacion(autenticado.id(), request.textoConfirmado(), cargados.get(request.ejercicioId()));
        return guardar(plan);
    }

    // Inserta el ejercicio al final del bloque que contiene a ejercicioId con
    // combinadoConAnterior = true (ignora el del body) y renumera 1..N (decisión 135).
    public PlanAsignadoResponse agregarEjercicioAlBloque(
            UsuarioAutenticado autenticado,
            int jugadorId,
            int planId,
            int ejercicioId,
            CrearPlantillaRequest.Ejercicio request) {

        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        PlanAsignadoEjercicio referencia = ejercicio(plan, ejercicioId);
        PlanAsignadoDia dia = referencia.getDia();
        if (Boolean.TRUE.equals(request.circuito()) || request.vueltas() != null) {
            throw new DatosInvalidosException("No se puede iniciar un circuito dentro de un bloque existente.");
        }
        if (EdicionPlantillaService.esDeCircuito(dia.getEjercicios(), referencia,
                PlanAsignadoEjercicio::isCombinadoConAnterior, PlanAsignadoEjercicio::isCircuito)
                && request.series().size() > 1) {
            throw new DatosInvalidosException(PlantillaService.UNA_SERIE_CIRCUITO);
        }
        Map<Integer, Ejercicio> cargados = new HashMap<>();
        Ejercicio ejercicio = ejercicio(request.ejercicioId(), cargados);
        for (CrearPlantillaRequest.Serie serie : request.series()) {
            PlantillaService.validar(serie);
            if (serie.tipoCarga() == TipoCarga.PORCENTAJE_RM) {
                if (serie.ejercicioBaseId() != null) {
                    ejercicio(serie.ejercicioBaseId(), cargados);
                } else {
                    PlantillaService.basePorDefecto(ejercicio);
                }
            }
        }
        int fin = EdicionPlantillaService.finDelBloque(
                dia.getEjercicios(), referencia, PlanAsignadoEjercicio::isCombinadoConAnterior);
        PlanAsignadoEjercicio delDia = dia.insertarEjercicio(
                ejercicio, fin + 2, PlantillaService.limpiar(request.observacion()));
        delDia.combinarConAnterior(true);
        for (CrearPlantillaRequest.Serie serie : request.series()) {
            agregarSerie(delDia, serie, cargados);
        }
        vocabulario.registrarConfirmacion(autenticado.id(), request.textoConfirmado(), ejercicio);
        return guardar(plan);
    }

    public PlanAsignadoResponse quitarEjercicio(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int ejercicioId) {

        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        PlanAsignadoEjercicio delDia = ejercicio(plan, ejercicioId);
        PlanAsignadoDia dia = delDia.getDia();
        EdicionPlantillaService.quitarEjercicio(dia.getEjercicios(), delDia,
                PlanAsignadoEjercicio::isCombinadoConAnterior, PlanAsignadoEjercicio::isCircuito,
                PlanAsignadoEjercicio::getVueltas, PlanAsignadoEjercicio::combinarConAnterior,
                PlanAsignadoEjercicio::configurarCircuito, dia::quitarEjercicio);
        return planService.respuesta(plan);
    }

    public PlanAsignadoResponse moverEjercicio(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int ejercicioId, int posicion) {

        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        PlanAsignadoEjercicio delDia = ejercicio(plan, ejercicioId);
        PlanAsignadoDia dia = delDia.getDia();
        EdicionPlantillaService.moverEjercicio(dia.getEjercicios(), delDia, posicion,
                PlanAsignadoEjercicio::isCombinadoConAnterior, PlanAsignadoEjercicio::isCircuito,
                PlanAsignadoEjercicio::getVueltas, PlanAsignadoEjercicio::combinarConAnterior,
                PlanAsignadoEjercicio::configurarCircuito, dia::moverEjercicio);
        return planService.respuesta(plan);
    }

    // Mueve el bloque entero a otra posición entre los bloques del día (1..N bloques).
    public PlanAsignadoResponse moverBloque(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int ejercicioId, int posicion) {

        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        PlanAsignadoEjercicio delDia = ejercicio(plan, ejercicioId);
        PlanAsignadoDia dia = delDia.getDia();
        EdicionPlantillaService.moverBloque(dia.getEjercicios(), delDia, posicion,
                PlanAsignadoEjercicio::isCombinadoConAnterior, dia::reordenarEjercicios);
        return planService.respuesta(plan);
    }

    // Deja sueltos todos los ejercicios del bloque sin cambiar su orden (idempotente).
    public PlanAsignadoResponse deshacerBloque(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int ejercicioId) {

        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        PlanAsignadoEjercicio delDia = ejercicio(plan, ejercicioId);
        EdicionPlantillaService.deshacerBloque(delDia.getDia().getEjercicios(), delDia,
                PlanAsignadoEjercicio::isCombinadoConAnterior, PlanAsignadoEjercicio::combinarConAnterior,
                PlanAsignadoEjercicio::configurarCircuito);
        return planService.respuesta(plan);
    }

    // Saca el ejercicio de su bloque dejando unido al resto (idempotente si está suelto).
    public PlanAsignadoResponse sacarDelBloque(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int ejercicioId) {

        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        PlanAsignadoEjercicio delDia = ejercicio(plan, ejercicioId);
        PlanAsignadoDia dia = delDia.getDia();
        EdicionPlantillaService.sacarDelBloque(dia.getEjercicios(), delDia,
                PlanAsignadoEjercicio::isCombinadoConAnterior, PlanAsignadoEjercicio::isCircuito,
                PlanAsignadoEjercicio::getVueltas, PlanAsignadoEjercicio::combinarConAnterior,
                PlanAsignadoEjercicio::configurarCircuito, dia::moverEjercicio);
        return planService.respuesta(plan);
    }

    // Cambia las vueltas de un circuito desde cualquiera de sus ejercicios (decisión 153).
    public PlanAsignadoResponse cambiarVueltasCircuito(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int ejercicioId, Integer vueltas) {

        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        PlanAsignadoEjercicio delDia = ejercicio(plan, ejercicioId);
        EdicionPlantillaService.cambiarVueltasCircuito(delDia.getDia().getEjercicios(), delDia, vueltas,
                PlanAsignadoEjercicio::isCombinadoConAnterior, PlanAsignadoEjercicio::isCircuito,
                PlanAsignadoEjercicio::configurarCircuito);
        return planService.respuesta(plan);
    }

    // Deja sueltos todos los ejercicios del circuito y quita la marca (idempotente).
    public PlanAsignadoResponse deshacerCircuito(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int ejercicioId) {

        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        PlanAsignadoEjercicio delDia = ejercicio(plan, ejercicioId);
        EdicionPlantillaService.deshacerCircuito(delDia.getDia().getEjercicios(), delDia,
                PlanAsignadoEjercicio::isCombinadoConAnterior, PlanAsignadoEjercicio::isCircuito,
                PlanAsignadoEjercicio::combinarConAnterior, PlanAsignadoEjercicio::configurarCircuito);
        return planService.respuesta(plan);
    }

    // Une el ejercicio al bloque del anterior del día (decisión 121). El
    // primero del día no tiene anterior: 400.
    public PlanAsignadoResponse unirEjercicio(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int ejercicioId) {

        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        PlanAsignadoEjercicio delDia = ejercicio(plan, ejercicioId);
        EdicionPlantillaService.unirEjercicio(delDia.getDia().getEjercicios(), delDia,
                PlanAsignadoEjercicio::isCombinadoConAnterior, PlanAsignadoEjercicio::isCircuito,
                e -> e.getSeries().size(), PlanAsignadoEjercicio::combinarConAnterior);
        return planService.respuesta(plan);
    }

    // Saca el ejercicio del bloque del anterior: empieza un bloque nuevo.
    public PlanAsignadoResponse separarEjercicio(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int ejercicioId) {

        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        ejercicio(plan, ejercicioId).combinarConAnterior(false);
        return planService.respuesta(plan);
    }

    // Pone otro ejercicio del catálogo (activo) en el lugar de uno del día,
    // como en la plantilla. Con alguna serie hecha, 409: el resultado guarda el
    // ejercicio que hizo el jugador (decisión 75) y no debe quedar bajo otro.
    public PlanAsignadoResponse reemplazarEjercicio(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int ejercicioId, int nuevoId) {

        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        PlanAsignadoEjercicio delDia = ejercicio(plan, ejercicioId);
        if (resultados.existsByEjercicioDiaId(delDia.getId())) {
            throw new ConflictoException("El ejercicio tiene series hechas: no se puede reemplazar.");
        }
        Ejercicio anterior = delDia.getEjercicio();
        Ejercicio nuevo = ejercicio(nuevoId, new HashMap<>());
        Ejercicio baseNuevo = PlantillaService.baseAlReemplazar(nuevo);
        for (PlanAsignadoSerie serie : delDia.getSeries()) {
            if (EdicionPlantillaService.mismoEjercicio(serie.getEjercicioBase(), anterior)) {
                serie.cambiarBase(baseNuevo);
            }
        }
        delDia.cambiarEjercicio(nuevo);
        return planService.respuesta(plan);
    }

    public PlanAsignadoResponse cambiarObservacion(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int ejercicioId, String observacion) {

        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        ejercicio(plan, ejercicioId).cambiarObservacion(PlantillaService.limpiar(observacion));
        return planService.respuesta(plan);
    }

    // Series

    public PlanAsignadoResponse agregarSerie(
            UsuarioAutenticado autenticado,
            int jugadorId,
            int planId,
            int ejercicioId,
            CrearPlantillaRequest.Serie request) {

        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        PlanAsignadoEjercicio delDia = ejercicio(plan, ejercicioId);
        if (EdicionPlantillaService.esDeCircuito(delDia.getDia().getEjercicios(), delDia,
                PlanAsignadoEjercicio::isCombinadoConAnterior, PlanAsignadoEjercicio::isCircuito)
                && !delDia.getSeries().isEmpty()) {
            throw new DatosInvalidosException(PlantillaService.UNA_SERIE_CIRCUITO);
        }
        agregarSerie(delDia, request, new HashMap<>());
        return guardar(plan);
    }

    // Varias series al final del ejercicio (decisión 120). La cantidad, cada
    // serie y sus bases se validan antes de agregar: entran todas o ninguna.
    public PlanAsignadoResponse agregarSeries(
            UsuarioAutenticado autenticado,
            int jugadorId,
            int planId,
            int ejercicioId,
            List<CrearPlantillaRequest.Serie> series) {

        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        PlanAsignadoEjercicio delDia = ejercicio(plan, ejercicioId);
        EdicionPlantillaService.validarCantidad(series);
        if (EdicionPlantillaService.esDeCircuito(delDia.getDia().getEjercicios(), delDia,
                PlanAsignadoEjercicio::isCombinadoConAnterior, PlanAsignadoEjercicio::isCircuito)
                && delDia.getSeries().size() + series.size() > 1) {
            throw new DatosInvalidosException(PlantillaService.UNA_SERIE_CIRCUITO);
        }
        Map<Integer, Ejercicio> cargados = new HashMap<>();
        for (CrearPlantillaRequest.Serie serie : series) {
            PlantillaService.validar(serie);
            base(delDia, serie, cargados);
        }
        for (CrearPlantillaRequest.Serie serie : series) {
            agregarSerie(delDia, serie, cargados);
        }
        return guardar(plan);
    }

    // Todas las series del ejercicio por las nuevas (decisión 138), con la
    // observación si llega. Con alguna serie hecha, 409: se edita serie por
    // serie. Se validan antes de tocar nada: todo o nada.
    public PlanAsignadoResponse reemplazarSeries(
            UsuarioAutenticado autenticado,
            int jugadorId,
            int planId,
            int ejercicioId,
            List<CrearPlantillaRequest.Serie> series,
            String observacion) {

        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        PlanAsignadoEjercicio delDia = ejercicio(plan, ejercicioId);
        if (resultados.existsByEjercicioDiaId(delDia.getId())) {
            throw new ConflictoException("El ejercicio tiene series hechas: editalo serie por serie.");
        }
        EdicionPlantillaService.validarCantidad(series);
        if (EdicionPlantillaService.esDeCircuito(delDia.getDia().getEjercicios(), delDia,
                PlanAsignadoEjercicio::isCombinadoConAnterior, PlanAsignadoEjercicio::isCircuito)
                && series.size() > 1) {
            throw new DatosInvalidosException(PlantillaService.UNA_SERIE_CIRCUITO);
        }
        Map<Integer, Ejercicio> cargados = new HashMap<>();
        for (CrearPlantillaRequest.Serie serie : series) {
            PlantillaService.validar(serie);
            base(delDia, serie, cargados);
        }
        for (PlanAsignadoSerie anterior : List.copyOf(delDia.getSeries())) {
            delDia.quitarSerie(anterior);
        }
        for (CrearPlantillaRequest.Serie serie : series) {
            agregarSerie(delDia, serie, cargados);
        }
        if (observacion != null) {
            delDia.cambiarObservacion(PlantillaService.limpiar(observacion));
        }
        return guardar(plan);
    }

    public PlanAsignadoResponse quitarSerie(UsuarioAutenticado autenticado, int jugadorId, int planId, int serieId) {
        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        PlanAsignadoSerie serie = serie(plan, serieId);
        serie.getEjercicioDia().quitarSerie(serie);
        return planService.respuesta(plan);
    }

    public PlanAsignadoResponse moverSerie(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int serieId, int posicion) {

        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        PlanAsignadoSerie serie = serie(plan, serieId);
        validarPosicion(posicion, serie.getEjercicioDia().getSeries());
        serie.getEjercicioDia().moverSerie(serie, posicion);
        return planService.respuesta(plan);
    }

    // Reemplaza la carga y el volumen de la serie con las reglas del alta
    // (decisión 70); conserva su orden.
    public PlanAsignadoResponse reemplazarSerie(
            UsuarioAutenticado autenticado,
            int jugadorId,
            int planId,
            int serieId,
            CrearPlantillaRequest.Serie request) {

        PlanAsignado plan = editable(autenticado, jugadorId, planId);
        PlanAsignadoSerie serie = serie(plan, serieId);
        PlantillaService.validar(request);
        serie.reemplazar(request.tipoCarga(), request.repeticiones(), request.repeticionesParte2(),
                request.segundos(), Boolean.TRUE.equals(request.alMaximo()), request.porcentaje(), request.kilos(),
                base(serie.getEjercicioDia(), request, new HashMap<>()));
        return planService.respuesta(plan);
    }

    // Acceso y búsqueda

    // Primero el acceso (jugador inexistente 404, sin acceso 403), después el
    // plan (404) y su estado (409).
    private PlanAsignado editable(UsuarioAutenticado autenticado, int jugadorId, int planId) {
        acceso.verificarEscrituraPlan(autenticado, jugadorId);
        PlanAsignado plan = planService.delJugador(jugadorId, planId);
        if (!plan.isActivo()) {
            throw new ConflictoException("El plan no está activo: no se puede editar.");
        }
        return plan;
    }

    private static PlanAsignadoSemana semana(PlanAsignado plan, int semanaId) {
        return plan.getSemanas().stream()
                .filter(semana -> semana.getId() == semanaId)
                .findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("Semana no encontrada en el plan"));
    }

    private static PlanAsignadoDia dia(PlanAsignado plan, int diaId) {
        return plan.getSemanas().stream()
                .flatMap(semana -> semana.getDias().stream())
                .filter(dia -> dia.getId() == diaId)
                .findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("Día no encontrado en el plan"));
    }

    private static PlanAsignadoEjercicio ejercicio(PlanAsignado plan, int ejercicioId) {
        return plan.getSemanas().stream()
                .flatMap(semana -> semana.getDias().stream())
                .flatMap(dia -> dia.getEjercicios().stream())
                .filter(delDia -> delDia.getId() == ejercicioId)
                .findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("Ejercicio no encontrado en el plan"));
    }

    private static PlanAsignadoSerie serie(PlanAsignado plan, int serieId) {
        return plan.getSemanas().stream()
                .flatMap(semana -> semana.getDias().stream())
                .flatMap(dia -> dia.getEjercicios().stream())
                .flatMap(delDia -> delDia.getSeries().stream())
                .filter(serie -> serie.getId() == serieId)
                .findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("Serie no encontrada en el plan"));
    }

    // Partes nuevas

    private void agregarDia(PlanAsignadoSemana semana, CrearPlantillaRequest.Dia request, Map<Integer, Ejercicio> cargados) {
        if (semana.getDias().stream().anyMatch(dia -> dia.getNumero() == request.numero())) {
            throw new DatosInvalidosException(
                    "El día " + request.numero() + " ya está en la semana " + semana.getNumero() + ".");
        }
        PlanAsignadoDia dia = semana.insertarDia(request.numero(), PlantillaService.limpiar(request.nombre()));
        agregarEjercicios(dia, request.ejercicios(), cargados);
    }

    // Los ejercicios van después de los que ya tiene el día; el primero del día
    // nunca va combinado (decisión 121).
    private void agregarEjercicios(
            PlanAsignadoDia dia,
            List<CrearPlantillaRequest.Ejercicio> ejerciciosRequest,
            Map<Integer, Ejercicio> cargados) {

        List<PlanAsignadoEjercicio> existentes = dia.getEjercicios();
        boolean anteriorEnCircuito = !existentes.isEmpty() && EdicionPlantillaService.esDeCircuito(
                existentes,
                existentes.get(existentes.size() - 1),
                PlanAsignadoEjercicio::isCombinadoConAnterior,
                PlanAsignadoEjercicio::isCircuito);
        int ordenValidacion = existentes.size() + 1;
        for (CrearPlantillaRequest.Ejercicio ejercicioRequest : ejerciciosRequest) {
            anteriorEnCircuito = PlantillaService.validarCircuito(ejercicioRequest, ordenValidacion++, anteriorEnCircuito);
        }

        int orden = existentes.size() + 1;
        for (CrearPlantillaRequest.Ejercicio ejercicioRequest : ejerciciosRequest) {
            Ejercicio ejercicio = ejercicio(ejercicioRequest.ejercicioId(), cargados);
            PlanAsignadoEjercicio delDia = dia.agregarEjercicio(
                    ejercicio, orden, PlantillaService.limpiar(ejercicioRequest.observacion()));
            delDia.combinarConAnterior(PlantillaService.combinado(ejercicioRequest, orden));
            delDia.configurarCircuito(Boolean.TRUE.equals(ejercicioRequest.circuito()), ejercicioRequest.vueltas());
            orden++;
            for (CrearPlantillaRequest.Serie serie : ejercicioRequest.series()) {
                agregarSerie(delDia, serie, cargados);
            }
        }
    }

    // Al final del ejercicio, después de validarla con las reglas de la
    // decisión 70.
    private void agregarSerie(
            PlanAsignadoEjercicio delDia, CrearPlantillaRequest.Serie serie, Map<Integer, Ejercicio> cargados) {

        PlantillaService.validar(serie);
        delDia.agregarSerie(delDia.getSeries().size() + 1, serie.tipoCarga(), serie.repeticiones(),
                serie.repeticionesParte2(), serie.segundos(), Boolean.TRUE.equals(serie.alMaximo()),
                serie.porcentaje(), serie.kilos(), base(delDia, serie, cargados));
    }

    // Ejercicio del que toma el RM una serie en %: si no llega en el cuerpo, usa
    // el rmBase del ejercicio del día (validando que esté activo) o el mismo
    // ejercicio (decisiones 27 y 137). En los otros tipos de carga, null.
    private Ejercicio base(
            PlanAsignadoEjercicio delDia, CrearPlantillaRequest.Serie serie, Map<Integer, Ejercicio> cargados) {

        if (serie.tipoCarga() != TipoCarga.PORCENTAJE_RM) {
            return null;
        }
        return serie.ejercicioBaseId() == null
                ? PlantillaService.basePorDefecto(delDia.getEjercicio())
                : ejercicio(serie.ejercicioBaseId(), cargados);
    }

    // Inexistente, 404; desactivado, 409 (decisiones 21 y 80).
    private Ejercicio ejercicio(int id, Map<Integer, Ejercicio> cargados) {
        Ejercicio ejercicio = cargados.get(id);
        if (ejercicio == null) {
            ejercicio = PlantillaService.activo(ejercicios.findById(id)
                    .orElseThrow(() -> new RecursoNoEncontradoException("Ejercicio no encontrado")));
            cargados.put(id, ejercicio);
        }
        return ejercicio;
    }

    private static void validarPosicion(int posicion, List<?> partes) {
        if (posicion < 1 || posicion > partes.size()) {
            throw new DatosInvalidosException("La posición va de 1 a " + partes.size() + ".");
        }
    }

    // Las partes nuevas necesitan su id en la respuesta: el flush las inserta
    // en cascada desde el plan, que ya está en el contexto.
    private PlanAsignadoResponse guardar(PlanAsignado plan) {
        planes.flush();
        return planService.respuesta(plan);
    }
}
