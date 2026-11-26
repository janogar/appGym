package com.entrenamiento.app_entrenamiento.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.CrearEjercicioRequest;
import com.entrenamiento.app_entrenamiento.dto.EjercicioResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;
import com.entrenamiento.app_entrenamiento.service.mapper.EjercicioMapper;

// Catálogo de ejercicios. Sacado de EntrenamientoService (obtenerEjercicios,
// obtenerEjercicio, guardarEjercicio), que sigue sirviendo a la web hasta T13.
@Service
@Transactional(readOnly = true)
public class EjercicioService {

    private final EjercicioRepository ejercicioRepository;

    public EjercicioService(EjercicioRepository ejercicioRepository) {
        this.ejercicioRepository = ejercicioRepository;
    }

    public List<EjercicioResponse> listar() {
        return ejercicioRepository.findAll()
                .stream()
                .map(EjercicioMapper::aResponse)
                .toList();
    }

    public EjercicioResponse obtener(int id) {
        return ejercicioRepository.findById(id)
                .map(EjercicioMapper::aResponse)
                .orElseThrow(() -> new RecursoNoEncontradoException("Ejercicio no encontrado"));
    }

    // Alta en el catálogo: solo un entrenador. Nombre y tipo obligatorios
    // (el tipo es texto libre: WU, P, PLIO…); el nombre no se puede repetir.
    @Transactional
    public EjercicioResponse crear(UsuarioAutenticado autenticado, CrearEjercicioRequest request) {
        if (autenticado.rol() != Rol.ENTRENADOR) {
            throw new AccesoDenegadoException("Solo un entrenador puede hacer esto");
        }

        String nombre = limpiar(request.nombre());
        String tipo = limpiar(request.tipo());

        if (nombre.isBlank() || tipo.isBlank()) {
            throw new DatosInvalidosException("Completa el nombre y el tipo del ejercicio.");
        }
        if (ejercicioRepository.existsByNombreIgnoreCase(nombre)) {
            throw new ConflictoException("Ya existe un ejercicio con ese nombre.");
        }

        return EjercicioMapper.aResponse(ejercicioRepository.save(new Ejercicio(nombre, tipo)));
    }

    private static String limpiar(String texto) {
        return texto == null ? "" : texto.trim();
    }
}
