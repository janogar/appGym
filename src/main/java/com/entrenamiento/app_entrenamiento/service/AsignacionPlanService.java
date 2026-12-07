package com.entrenamiento.app_entrenamiento.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.AsignarPlantillaRequest;
import com.entrenamiento.app_entrenamiento.dto.PlanAsignadoResumenResponse;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoEjercicio;
import com.entrenamiento.app_entrenamiento.model.Plantilla;
import com.entrenamiento.app_entrenamiento.model.PlantillaDia;
import com.entrenamiento.app_entrenamiento.model.PlantillaEjercicio;
import com.entrenamiento.app_entrenamiento.model.PlantillaSemana;
import com.entrenamiento.app_entrenamiento.model.PlantillaSerie;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository;
import com.entrenamiento.app_entrenamiento.repository.PlantillaRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;
import com.entrenamiento.app_entrenamiento.service.mapper.PlanAsignadoMapper;

// Asignación de una plantilla a jugadores (sección 5, decisiones 25 y 26).
// Asigna solo el entrenador dueño de la plantilla y solo a sus jugadores
// (decisión 41); el ADMIN no asigna (decisión 13). Cada jugador recibe una
// copia independiente, activa; su plan activo anterior se desactiva. Todo o
// nada: si un jugador falla, no se asigna a ninguno. Una plantilla con un
// ejercicio desactivado no se asigna (decisión 80).
@Service
@Transactional
public class AsignacionPlanService {

    private final PlantillaRepository plantillas;
    private final PlanAsignadoRepository planes;
    private final UsuarioRepository usuarios;
    private final AccesoJugadorService acceso;
    private final AvisoService avisos;

    public AsignacionPlanService(
            PlantillaRepository plantillas,
            PlanAsignadoRepository planes,
            UsuarioRepository usuarios,
            AccesoJugadorService acceso,
            AvisoService avisos) {

        this.plantillas = plantillas;
        this.planes = planes;
        this.usuarios = usuarios;
        this.acceso = acceso;
        this.avisos = avisos;
    }

    // Devuelve los planes creados, en el orden de jugadorIds.
    public List<PlanAsignadoResumenResponse> asignar(
            UsuarioAutenticado autenticado,
            int plantillaId,
            AsignarPlantillaRequest request) {

        if (autenticado.rol() != Rol.ENTRENADOR) {
            throw new AccesoDenegadoException("Solo un entrenador puede asignar plantillas");
        }
        Plantilla plantilla = plantillas.findById(plantillaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Plantilla no encontrada"));
        if (plantilla.getEntrenador().getId() != autenticado.id()) {
            throw new AccesoDenegadoException("No tenés acceso a esta plantilla");
        }
        List<Integer> jugadorIds = request.jugadorIds();
        if (new HashSet<>(jugadorIds).size() != jugadorIds.size()) {
            throw new DatosInvalidosException("Un jugador está repetido en la asignación.");
        }

        // Primero se verifican todos: si uno falla, no se toca nada.
        for (int jugadorId : jugadorIds) {
            acceso.verificarEscrituraPlan(autenticado, jugadorId);
        }
        verificarEjerciciosActivos(plantilla);

        // El índice único parcial de plan activo no se puede diferir y
        // Hibernate inserta antes de actualizar: las bajas van a la base antes
        // de insertar los planes nuevos.
        for (int jugadorId : jugadorIds) {
            planes.findByJugadorIdAndActivoTrue(jugadorId).ifPresent(PlanAsignado::desactivar);
        }
        planes.flush();

        Instant ahora = Instant.now();
        List<PlanAsignadoResumenResponse> asignados = new ArrayList<>();
        for (int jugadorId : jugadorIds) {
            PlanAsignado plan = PlanAsignado.desde(
                    plantilla, usuarios.getReferenceById(jugadorId), request.fechaInicio(), ahora);
            copiarBloques(plantilla, plan);
            PlanAsignado guardado = planes.save(plan);
            avisos.planAsignado(guardado);
            asignados.add(PlanAsignadoMapper.aResumen(guardado));
        }
        return asignados;
    }

    // Los bloques de ejercicios combinados pasan al plan (decisión 121). desde
    // copia semanas, días y ejercicios en el mismo orden que la plantilla.
    private static void copiarBloques(Plantilla plantilla, PlanAsignado plan) {
        for (int s = 0; s < plantilla.getSemanas().size(); s++) {
            List<PlantillaDia> diasOrigen = plantilla.getSemanas().get(s).getDias();
            List<PlanAsignadoDia> dias = plan.getSemanas().get(s).getDias();
            for (int d = 0; d < diasOrigen.size(); d++) {
                List<PlantillaEjercicio> origen = diasOrigen.get(d).getEjercicios();
                List<PlanAsignadoEjercicio> copia = dias.get(d).getEjercicios();
                for (int e = 0; e < origen.size(); e++) {
                    copia.get(e).combinarConAnterior(origen.get(e).isCombinadoConAnterior());
                    copia.get(e).configurarCircuito(origen.get(e).isCircuito(), origen.get(e).getVueltas());
                }
            }
        }
    }

    // Asignar crea un plan nuevo: un ejercicio desactivado de la plantilla, del
    // día o base, da 409 (decisiones 21 y 80).
    private static void verificarEjerciciosActivos(Plantilla plantilla) {
        for (PlantillaSemana semana : plantilla.getSemanas()) {
            for (PlantillaDia dia : semana.getDias()) {
                for (PlantillaEjercicio delDia : dia.getEjercicios()) {
                    PlantillaService.activo(delDia.getEjercicio());
                    for (PlantillaSerie serie : delDia.getSeries()) {
                        if (serie.getEjercicioBase() != null) {
                            PlantillaService.activo(serie.getEjercicioBase());
                        }
                    }
                }
            }
        }
    }
}
