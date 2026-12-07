package com.entrenamiento.app_entrenamiento.service;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.PanelEntrenadorResponse;
import com.entrenamiento.app_entrenamiento.model.ComentarioDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.model.RegistroRM;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.SensacionDia;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.ComentarioDiaRepository;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository.ResumenDiaSemana;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.SensacionDiaRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;

// Panel del entrenador "Hoy / esta semana" (T83, decisión 125).
// Devuelve en un pedido todos los jugadores activos del entrenador con su
// estado de hoy, los días y el cumplimiento de la semana ISO hasta hoy
// (decisión 76; bajo si es < 70 %), los RM nuevos de la semana y los
// comentarios sin leer y los días con dolor alto sin leer (T151). "Hoy" sale del Clock de app.zona-horaria.
@Service
@Transactional(readOnly = true)
public class PanelEntrenadorService {

    static final double UMBRAL_CUMPLIMIENTO_BAJO = 70.0;

    private final UsuarioRepository usuarios;
    private final PlanAsignadoRepository planes;
    private final RegistroRMRepository registrosRM;
    private final ComentarioDiaRepository comentarios;
    private final SensacionDiaRepository sensaciones;
    private final Clock clock;

    public PanelEntrenadorService(
            UsuarioRepository usuarios,
            PlanAsignadoRepository planes,
            RegistroRMRepository registrosRM,
            ComentarioDiaRepository comentarios,
            SensacionDiaRepository sensaciones,
            Clock clock) {

        this.usuarios = usuarios;
        this.planes = planes;
        this.registrosRM = registrosRM;
        this.comentarios = comentarios;
        this.sensaciones = sensaciones;
        this.clock = clock;
    }

    public PanelEntrenadorResponse panel(UsuarioAutenticado autenticado) {
        if (autenticado.rol() != Rol.ENTRENADOR) {
            throw new AccesoDenegadoException("Solo un entrenador puede ver su panel");
        }
        LocalDate hoy = LocalDate.now(clock);
        LocalDate inicioSemana = hoy.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate finSemana = inicioSemana.plusDays(6);

        List<Usuario> activos = usuarios
                .findByRolAndEntrenadorIdAndActivoTrueOrderByNombreAscApellidoAscIdAsc(Rol.JUGADOR, autenticado.id());
        if (activos.isEmpty()) {
            return new PanelEntrenadorResponse(hoy, inicioSemana, finSemana, List.of());
        }

        List<Integer> jugadorIds = activos.stream().map(Usuario::getId).toList();
        Map<Integer, PlanAsignado> planPorJugador = planes.findActivosPorJugadores(jugadorIds).stream()
                .collect(Collectors.toMap(plan -> plan.getJugador().getId(), Function.identity()));
        Map<Integer, List<ResumenDiaSemana>> diasPorJugador = planes
                .resumenDiasSemana(jugadorIds, inicioSemana, hoy).stream()
                .collect(Collectors.groupingBy(ResumenDiaSemana::jugadorId));
        Map<Integer, List<RegistroRM>> rmPorJugador = registrosRM
                .findDeJugadoresEnRango(jugadorIds, inicioSemana, hoy).stream()
                .collect(Collectors.groupingBy(rm -> rm.getJugador().getId()));
        Map<Integer, List<ComentarioDia>> comentariosPorJugador = comentarios
                .findSinLeerDeJugadores(jugadorIds).stream()
                .collect(Collectors.groupingBy(c -> c.getDia().getSemana().getPlan().getJugador().getId()));

        Map<Integer, List<SensacionDia>> dolorAltoPorJugador = sensaciones
                .findDolorAltoSinLeerDeJugadores(jugadorIds, inicioSemana, finSemana).stream()
                .collect(Collectors.groupingBy(s -> s.getDia().getSemana().getPlan().getJugador().getId()));

        List<PanelEntrenadorResponse.Jugador> resumenes = activos.stream()
                .map(jugador -> mapearJugador(
                        jugador,
                        planPorJugador.get(jugador.getId()),
                        diasPorJugador.getOrDefault(jugador.getId(), List.of()),
                        rmPorJugador.getOrDefault(jugador.getId(), List.of()),
                        comentariosPorJugador.getOrDefault(jugador.getId(), List.of()),
                        dolorAltoPorJugador.getOrDefault(jugador.getId(), List.of()),
                        hoy))
                .toList();
        return new PanelEntrenadorResponse(hoy, inicioSemana, finSemana, resumenes);
    }

    private static PanelEntrenadorResponse.Jugador mapearJugador(
            Usuario jugador,
            PlanAsignado planActivo,
            List<ResumenDiaSemana> diasSemana,
            List<RegistroRM> rmNuevos,
            List<ComentarioDia> sinLeer,
            List<SensacionDia> dolorAlto,
            LocalDate hoy) {

        boolean tieneDiaHoy = false;
        boolean entrenoHoy = false;
        int diasPlanificadosSemana = 0;
        int diasEntrenadosSemana = 0;
        int seriesPlanificadasSemana = 0;
        int seriesHechasSemana = 0;

        for (ResumenDiaSemana dia : diasSemana) {
            diasPlanificadosSemana++;
            if (dia.seriesHechas() > 0) {
                diasEntrenadosSemana++;
            }
            seriesPlanificadasSemana += (int) dia.seriesPlanificadas();
            seriesHechasSemana += (int) dia.seriesHechas();
            if (dia.fechaActual().equals(hoy)) {
                tieneDiaHoy = true;
                if (dia.seriesHechas() > 0) {
                    entrenoHoy = true;
                }
            }
        }

        Double cumplimientoSemana = seriesPlanificadasSemana == 0
                ? null
                : seriesHechasSemana * 100.0 / seriesPlanificadasSemana;
        boolean cumplimientoBajo = cumplimientoSemana != null && cumplimientoSemana < UMBRAL_CUMPLIMIENTO_BAJO;

        return new PanelEntrenadorResponse.Jugador(
                jugador.getId(),
                jugador.getNombre(),
                jugador.getApellido(),
                planActivo == null ? null : planActivo.getId(),
                planActivo == null ? null : planActivo.getNombre(),
                tieneDiaHoy,
                entrenoHoy,
                diasPlanificadosSemana,
                diasEntrenadosSemana,
                seriesPlanificadasSemana,
                seriesHechasSemana,
                cumplimientoSemana,
                cumplimientoBajo,
                rmNuevos.stream().map(PanelEntrenadorService::mapearRm).toList(),
                sinLeer.stream().map(PanelEntrenadorService::mapearComentario).toList(),
                dolorAlto.stream().map(PanelEntrenadorService::mapearDolorAlto).toList());
    }

    private static PanelEntrenadorResponse.RmNuevo mapearRm(RegistroRM rm) {
        return new PanelEntrenadorResponse.RmNuevo(
                rm.getId(),
                rm.getEjercicio().getId(),
                rm.getEjercicio().getNombre(),
                rm.getPeso(),
                rm.getFecha());
    }

    private static PanelEntrenadorResponse.DolorAlto mapearDolorAlto(SensacionDia sensacion) {
        PlanAsignadoDia dia = sensacion.getDia();
        return new PanelEntrenadorResponse.DolorAlto(
                sensacion.getId(),
                dia.getSemana().getPlan().getId(),
                dia.getId(),
                dia.getFechaActual(),
                dia.getNombre(),
                sensacion.getDolor(),
                sensacion.getZonas());
    }

    private static PanelEntrenadorResponse.ComentarioSinLeer mapearComentario(ComentarioDia comentario) {
        PlanAsignadoDia dia = comentario.getDia();
        return new PanelEntrenadorResponse.ComentarioSinLeer(
                comentario.getId(),
                dia.getSemana().getPlan().getId(),
                dia.getId(),
                dia.getFechaActual(),
                dia.getNombre(),
                comentario.getTexto(),
                comentario.getCreadoEn(),
                comentario.getEditadoEn());
    }
}
