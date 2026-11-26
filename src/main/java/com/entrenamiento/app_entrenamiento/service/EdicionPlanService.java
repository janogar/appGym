package com.entrenamiento.app_entrenamiento.service;

import java.util.Collections;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.AgregarEjercicioRequest;
import com.entrenamiento.app_entrenamiento.dto.DiaDetalleResponse;
import com.entrenamiento.app_entrenamiento.dto.MoverEjercicioRequest;
import com.entrenamiento.app_entrenamiento.dto.RenombrarDiaRequest;
import com.entrenamiento.app_entrenamiento.dto.SemanaResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.EjercicioEntrenamiento;
import com.entrenamiento.app_entrenamiento.model.Entrenamiento;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.EntrenamientoRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;
import com.entrenamiento.app_entrenamiento.service.mapper.SemanaMapper;

// Edición del plan de un jugador (acceso de "Escritura del plan", decisión 41).
// Los datos inválidos lanzan excepciones de dominio en vez de ignorarse (decisión 40).
@Service
@Transactional
public class EdicionPlanService {

    private final AccesoJugadorService accesoJugadorService;
    private final PlanService planService;
    private final SemanaEntrenamientoService semanaEntrenamientoService;
    private final EntrenamientoRepository entrenamientoRepository;
    private final EjercicioRepository ejercicioRepository;
    private final UsuarioRepository usuarioRepository;

    public EdicionPlanService(
            AccesoJugadorService accesoJugadorService,
            PlanService planService,
            SemanaEntrenamientoService semanaEntrenamientoService,
            EntrenamientoRepository entrenamientoRepository,
            EjercicioRepository ejercicioRepository,
            UsuarioRepository usuarioRepository) {

        this.accesoJugadorService = accesoJugadorService;
        this.planService = planService;
        this.semanaEntrenamientoService = semanaEntrenamientoService;
        this.entrenamientoRepository = entrenamientoRepository;
        this.ejercicioRepository = ejercicioRepository;
        this.usuarioRepository = usuarioRepository;
    }

    public DiaDetalleResponse renombrarDia(
            UsuarioAutenticado autenticado, int jugadorId, int dia, RenombrarDiaRequest request) {

        accesoJugadorService.verificarEscrituraPlan(autenticado, jugadorId);
        String nombre = request.nombre() == null ? "" : request.nombre().trim();
        if (nombre.isEmpty()) {
            throw new DatosInvalidosException("El nombre del día es obligatorio");
        }
        Entrenamiento entrenamiento = diaDe(jugadorId, dia);
        entrenamiento.setNombre(nombre);
        entrenamientoRepository.save(entrenamiento);
        return planService.obtenerDia(autenticado, jugadorId, dia);
    }

    public DiaDetalleResponse agregarEjercicio(
            UsuarioAutenticado autenticado, int jugadorId, int dia, AgregarEjercicioRequest request) {

        accesoJugadorService.verificarEscrituraPlan(autenticado, jugadorId);
        Entrenamiento entrenamiento = diaDe(jugadorId, dia);
        Ejercicio ejercicio = ejercicioRepository.findById(request.ejercicioId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Ejercicio no encontrado"));
        entrenamiento.agregarEjercicio(new EjercicioEntrenamiento(ejercicio));
        entrenamientoRepository.save(entrenamiento);
        return planService.obtenerDia(autenticado, jugadorId, dia);
    }

    // Los resultados del ejercicio quitado quedan huérfanos hasta T10.
    public void quitarEjercicio(
            UsuarioAutenticado autenticado, int jugadorId, int dia, int ejercicioDelDiaId) {

        accesoJugadorService.verificarEscrituraPlan(autenticado, jugadorId);
        Entrenamiento entrenamiento = diaDe(jugadorId, dia);
        if (!entrenamiento.eliminarEjercicio(ejercicioDelDiaId)) {
            throw ejercicioDelDiaNoEncontrado();
        }
        entrenamientoRepository.save(entrenamiento);
    }

    // En los bordes (el primero no sube, el último no baja) no cambia nada y no es error.
    public DiaDetalleResponse moverEjercicio(
            UsuarioAutenticado autenticado, int jugadorId, int dia, int ejercicioDelDiaId,
            MoverEjercicioRequest request) {

        accesoJugadorService.verificarEscrituraPlan(autenticado, jugadorId);
        Entrenamiento entrenamiento = diaDe(jugadorId, dia);
        List<EjercicioEntrenamiento> ejercicios = entrenamiento.getEjercicios();

        int indice = -1;
        for (int i = 0; i < ejercicios.size(); i++) {
            if (ejercicios.get(i).getId() == ejercicioDelDiaId) {
                indice = i;
                break;
            }
        }
        if (indice < 0) {
            throw ejercicioDelDiaNoEncontrado();
        }

        int destino = request.direccion() == MoverEjercicioRequest.Direccion.ARRIBA
                ? indice - 1
                : indice + 1;
        if (destino >= 0 && destino < ejercicios.size()) {
            Collections.swap(ejercicios, indice, destino);
            entrenamientoRepository.save(entrenamiento);
        }
        return planService.obtenerDia(autenticado, jugadorId, dia);
    }

    // Cierra la semana activa y abre la siguiente.
    public SemanaResponse nuevaSemana(UsuarioAutenticado autenticado, int jugadorId) {
        accesoJugadorService.verificarEscrituraPlan(autenticado, jugadorId);
        Usuario jugador = usuarioRepository.findById(jugadorId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Jugador no encontrado"));
        return SemanaMapper.aResponse(semanaEntrenamientoService.iniciarNuevaSemana(jugador));
    }

    private Entrenamiento diaDe(int jugadorId, int dia) {
        return entrenamientoRepository.findByJugadorIdAndDia(jugadorId, dia)
                .orElseThrow(() -> new RecursoNoEncontradoException("Día no encontrado"));
    }

    private RecursoNoEncontradoException ejercicioDelDiaNoEncontrado() {
        return new RecursoNoEncontradoException("Ejercicio del día no encontrado");
    }
}
