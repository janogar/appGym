package com.entrenamiento.app_entrenamiento.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.AvisoResponse;
import com.entrenamiento.app_entrenamiento.model.Aviso;
import com.entrenamiento.app_entrenamiento.model.ClipTecnica;
import com.entrenamiento.app_entrenamiento.model.ComentarioDia;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSerie;
import com.entrenamiento.app_entrenamiento.model.SensacionDia;
import com.entrenamiento.app_entrenamiento.model.TipoAviso;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.model.ZonaDolor;
import com.entrenamiento.app_entrenamiento.repository.AvisoRepository;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository.ResumenDiaSemana;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;
import com.entrenamiento.app_entrenamiento.service.mapper.AvisoMapper;

// Avisos (T143, decisión 159). Los otros services llaman a estos métodos dentro
// de su transacción, después de guardar el hecho: el aviso se escribe con él.
// Para el entrenador: ENTRENAMIENTO_EMPEZADO y DIA_TERMINADO (una sola vez por
// día, lo asegura el índice parcial de V36), RM_NUEVO, CLIP_SUBIDO,
// COMENTARIO y DOLOR_ALTO (T151, una vez por día, índice de V39). Para el jugador: CLIP_COMENTADO y PLAN_ASIGNADO. Un jugador sin
// entrenador no genera avisos para el entrenador. Cada usuario lee y marca
// leídos solo los suyos. Se borran a los 90 días (decisión 84).
@Service
@Transactional
public class AvisoService {

    public static final int DIAS_DE_VIDA = 90;

    private static final Map<ZonaDolor, String> ETIQUETAS_ZONA = Map.of(
            ZonaDolor.CUELLO, "cuello",
            ZonaDolor.HOMBRO, "hombro",
            ZonaDolor.CODO, "codo",
            ZonaDolor.MUNECA, "muñeca",
            ZonaDolor.ESPALDA_ALTA, "espalda alta",
            ZonaDolor.ESPALDA_BAJA, "espalda baja",
            ZonaDolor.CADERA, "cadera",
            ZonaDolor.RODILLA, "rodilla",
            ZonaDolor.TOBILLO, "tobillo",
            ZonaDolor.OTRA, "otra");

    private final AvisoRepository avisos;
    private final UsuarioRepository usuarios;
    private final PlanAsignadoRepository planes;
    private final Clock clock;
    private final ApplicationEventPublisher publicador;

    public AvisoService(
            AvisoRepository avisos,
            UsuarioRepository usuarios,
            PlanAsignadoRepository planes,
            Clock clock,
            ApplicationEventPublisher publicador) {

        this.avisos = avisos;
        this.usuarios = usuarios;
        this.planes = planes;
        this.clock = clock;
        this.publicador = publicador;
    }

    // Primera serie o circuito con resultado del día: EMPEZADO; con el día
    // completo (decisión 154: los circuitos con resultado cuentan), TERMINADO.
    public void resultadoCargado(PlanAsignadoDia dia) {
        PlanAsignado plan = dia.getSemana().getPlan();
        Usuario jugador = plan.getJugador();
        unaVezPorDia(TipoAviso.ENTRENAMIENTO_EMPEZADO, jugador, plan.getId(), dia.getId());
        if (completo(jugador.getId(), dia)) {
            unaVezPorDia(TipoAviso.DIA_TERMINADO, jugador, plan.getId(), dia.getId());
        }
    }

    // El jugador tocó "Día terminado".
    public void diaTerminado(PlanAsignadoDia dia) {
        PlanAsignado plan = dia.getSemana().getPlan();
        unaVezPorDia(TipoAviso.DIA_TERMINADO, plan.getJugador(), plan.getId(), dia.getId());
    }

    public void rmNuevo(Usuario jugador, Ejercicio ejercicio) {
        paraElEntrenador(TipoAviso.RM_NUEVO, jugador, null, null, null, ejercicio);
    }

    public void clipSubido(ClipTecnica clip) {
        Usuario jugador = jugadorDe(clip);
        paraElEntrenador(TipoAviso.CLIP_SUBIDO, jugador, planDe(clip), diaDe(clip), clip.getId(),
                clip.getEjercicio());
    }

    public void comentarioDia(ComentarioDia comentario) {
        PlanAsignadoDia dia = comentario.getDia();
        PlanAsignado plan = dia.getSemana().getPlan();
        paraElEntrenador(TipoAviso.COMENTARIO, plan.getJugador(), plan.getId(), dia.getId(), null, null);
    }

    // Dolor alto al terminar el día (T151): una vez por día. El detalle del push
    // lleva el dolor y las zonas, por ejemplo "dolor 4 (rodilla, espalda alta)".
    public void dolorAlto(SensacionDia sensacion) {
        PlanAsignadoDia dia = sensacion.getDia();
        PlanAsignado plan = dia.getSemana().getPlan();
        unaVezPorDia(TipoAviso.DOLOR_ALTO, plan.getJugador(), plan.getId(), dia.getId(), detalleDolor(sensacion));
    }

    public void clipComentado(ClipTecnica clip) {
        Usuario jugador = jugadorDe(clip);
        registrar(jugador.getId(), TipoAviso.CLIP_COMENTADO, jugador, planDe(clip), diaDe(clip), clip.getId(),
                clip.getEjercicio());
    }

    public void planAsignado(PlanAsignado plan) {
        Usuario jugador = plan.getJugador();
        registrar(jugador.getId(), TipoAviso.PLAN_ASIGNADO, jugador, plan.getId(), null, null, null);
    }

    // Los avisos del autenticado, del más nuevo al más viejo.
    @Transactional(readOnly = true)
    public List<AvisoResponse> listar(UsuarioAutenticado autenticado) {
        return avisos.findByDestinatarioIdOrderByCreadoEnDescIdDesc(autenticado.id()).stream()
                .map(AvisoMapper::aResponse)
                .toList();
    }

    // Solo su destinatario (403 otro usuario); idempotente.
    public AvisoResponse marcarLeido(UsuarioAutenticado autenticado, int avisoId) {
        Aviso aviso = avisos.findById(avisoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Aviso no encontrado"));
        if (aviso.getDestinatarioId() != autenticado.id()) {
            throw new AccesoDenegadoException("El aviso es de otro usuario");
        }
        aviso.marcarLeido(clock.instant());
        return AvisoMapper.aResponse(aviso);
    }

    // Solo los del autenticado; los ya leídos conservan su fecha; idempotente.
    public void marcarTodosLeidos(UsuarioAutenticado autenticado) {
        Instant ahora = clock.instant();
        avisos.findByDestinatarioIdAndLeidoEnIsNull(autenticado.id()).forEach(a -> a.marcarLeido(ahora));
    }

    private void paraElEntrenador(
            TipoAviso tipo, Usuario jugador, Integer planId, Integer diaId, Integer clipId, Ejercicio ejercicio) {

        Usuario entrenador = jugador.getEntrenador();
        if (entrenador != null) {
            registrar(entrenador.getId(), tipo, jugador, planId, diaId, clipId, ejercicio);
        }
    }

    private static String detalleDolor(SensacionDia sensacion) {
        String detalle = "dolor " + sensacion.getDolor();
        List<ZonaDolor> zonas = sensacion.getZonas();
        if (zonas.isEmpty()) {
            return detalle;
        }
        return detalle + " (" + zonas.stream().map(ETIQUETAS_ZONA::get).collect(Collectors.joining(", ")) + ")";
    }

    private void unaVezPorDia(TipoAviso tipo, Usuario jugador, int planId, int diaId) {
        unaVezPorDia(tipo, jugador, planId, diaId, null);
    }

    private void unaVezPorDia(TipoAviso tipo, Usuario jugador, int planId, int diaId, String detalle) {
        Usuario entrenador = jugador.getEntrenador();
        if (entrenador != null) {
            int insertados = avisos.insertarUnaVezPorDia(
                    entrenador.getId(), jugador.getId(), tipo.name(), planId, diaId, clock.instant());
            // Solo el aviso nuevo se publica: si el día ya lo tenía, no hay otro push.
            if (insertados == 1) {
                int avisoId = avisos.idPorTipoYDia(tipo, diaId)
                        .orElseThrow(() -> new RecursoNoEncontradoException("Aviso no encontrado"));
                publicar(avisoId, entrenador.getId(), tipo, jugador, planId, diaId, null, null, detalle);
            }
        }
    }

    private void registrar(
            int destinatarioId, TipoAviso tipo, Usuario jugador,
            Integer planId, Integer diaId, Integer clipId, Ejercicio ejercicio) {

        Aviso aviso = avisos.save(
                new Aviso(destinatarioId, jugador, tipo, planId, diaId, clipId, ejercicio, clock.instant()));
        publicar(aviso.getId(), destinatarioId, tipo, jugador, planId, diaId, clipId, ejercicio, null);
    }

    // El push sale después del commit (EnvioPushListener): con rollback no se manda.
    private void publicar(
            int avisoId, int destinatarioId, TipoAviso tipo, Usuario jugador,
            Integer planId, Integer diaId, Integer clipId, Ejercicio ejercicio, String detalle) {

        publicador.publishEvent(new AvisoGuardado(
                avisoId, destinatarioId, tipo, jugador.getId(),
                AvisoMapper.nombreCompleto(jugador),
                planId, diaId, clipId,
                ejercicio == null ? null : ejercicio.getId(),
                ejercicio == null ? null : ejercicio.getNombre(),
                detalle));
    }

    // Completo: tiene series planificadas y todas están hechas (resumen de la semana, decisión 154).
    private boolean completo(int jugadorId, PlanAsignadoDia dia) {
        return planes.resumenDiasSemana(List.of(jugadorId), dia.getFechaActual(), dia.getFechaActual()).stream()
                .filter(resumen -> resumen.diaId() == dia.getId())
                .anyMatch(AvisoService::estaCompleto);
    }

    private static boolean estaCompleto(ResumenDiaSemana resumen) {
        return resumen.seriesPlanificadas() > 0 && resumen.seriesHechas() == resumen.seriesPlanificadas();
    }

    // El clip trae el jugador como referencia: se carga para leer su entrenador.
    private Usuario jugadorDe(ClipTecnica clip) {
        return usuarios.findById(clip.getJugador().getId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Jugador no encontrado"));
    }

    private static Integer planDe(ClipTecnica clip) {
        PlanAsignadoDia dia = diaDeLaSerie(clip);
        return dia == null ? null : dia.getSemana().getPlan().getId();
    }

    private static Integer diaDe(ClipTecnica clip) {
        PlanAsignadoDia dia = diaDeLaSerie(clip);
        return dia == null ? null : dia.getId();
    }

    private static PlanAsignadoDia diaDeLaSerie(ClipTecnica clip) {
        PlanAsignadoSerie serie = clip.getSerie();
        return serie == null ? null : serie.getEjercicioDia().getDia();
    }
}
