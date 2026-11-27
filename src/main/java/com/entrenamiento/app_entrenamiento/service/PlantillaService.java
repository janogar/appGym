package com.entrenamiento.app_entrenamiento.service;

import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.CrearPlantillaRequest;
import com.entrenamiento.app_entrenamiento.dto.PlantillaResponse;
import com.entrenamiento.app_entrenamiento.dto.PlantillaResumenResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Plantilla;
import com.entrenamiento.app_entrenamiento.model.PlantillaDia;
import com.entrenamiento.app_entrenamiento.model.PlantillaEjercicio;
import com.entrenamiento.app_entrenamiento.model.PlantillaSemana;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoCarga;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.PlantillaRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;
import com.entrenamiento.app_entrenamiento.service.mapper.PlantillaMapper;

// Plantillas del entrenador (sección 5). Son privadas de su entrenador; el
// ADMIN las lee pero no las escribe (decisiones 13 y 26); un jugador no las ve.
@Service
@Transactional
public class PlantillaService {

    private final PlantillaRepository plantillas;
    private final EjercicioRepository ejercicios;
    private final UsuarioRepository usuarios;

    public PlantillaService(
            PlantillaRepository plantillas,
            EjercicioRepository ejercicios,
            UsuarioRepository usuarios) {

        this.plantillas = plantillas;
        this.ejercicios = ejercicios;
        this.usuarios = usuarios;
    }

    // Crea la plantilla completa del entrenador autenticado. Un ejercicio
    // inexistente (del día o base) da 404; una serie con campos que no
    // corresponden a su tipo de carga, 400.
    public PlantillaResponse crear(UsuarioAutenticado autenticado, CrearPlantillaRequest request) {
        if (autenticado.rol() != Rol.ENTRENADOR) {
            throw new AccesoDenegadoException("Solo un entrenador puede crear plantillas");
        }
        String nombre = limpiar(request.nombre());
        if (nombre == null) {
            throw new DatosInvalidosException("La plantilla necesita un nombre.");
        }

        Plantilla plantilla = new Plantilla(usuarios.getReferenceById(autenticado.id()), nombre, Instant.now());
        Map<Integer, Ejercicio> cargados = new HashMap<>();
        int numeroSemana = 1;
        for (CrearPlantillaRequest.Semana semanaRequest : request.semanas()) {
            PlantillaSemana semana = plantilla.agregarSemana(numeroSemana);
            Set<Integer> numerosDeDia = new HashSet<>();
            for (CrearPlantillaRequest.Dia diaRequest : semanaRequest.dias()) {
                if (!numerosDeDia.add(diaRequest.numero())) {
                    throw new DatosInvalidosException(
                            "El día " + diaRequest.numero() + " está repetido en la semana " + numeroSemana + ".");
                }
                PlantillaDia dia = semana.agregarDia(diaRequest.numero(), limpiar(diaRequest.nombre()));
                agregarEjercicios(dia, diaRequest.ejercicios(), cargados);
            }
            numeroSemana++;
        }
        return PlantillaMapper.aResponse(plantillas.save(plantilla));
    }

    // El entrenador ve las suyas; el ADMIN, todas. La más nueva primero.
    @Transactional(readOnly = true)
    public List<PlantillaResumenResponse> listar(UsuarioAutenticado autenticado) {
        List<Plantilla> lista = switch (autenticado.rol()) {
            case ENTRENADOR -> plantillas.findByEntrenadorIdOrderByCreadaEnDescIdDesc(autenticado.id());
            case ADMIN -> plantillas.findAllByOrderByCreadaEnDescIdDesc();
            case JUGADOR -> throw sinAcceso();
        };
        return lista.stream().map(PlantillaMapper::aResumen).toList();
    }

    // Su entrenador o el ADMIN; otro entrenador o un jugador, 403.
    @Transactional(readOnly = true)
    public PlantillaResponse obtener(UsuarioAutenticado autenticado, int id) {
        if (autenticado.rol() == Rol.JUGADOR) {
            throw sinAcceso();
        }
        Plantilla plantilla = plantillas.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Plantilla no encontrada"));
        if (autenticado.rol() == Rol.ENTRENADOR && plantilla.getEntrenador().getId() != autenticado.id()) {
            throw sinAcceso();
        }
        return PlantillaMapper.aResponse(plantilla);
    }

    private void agregarEjercicios(
            PlantillaDia dia,
            List<CrearPlantillaRequest.Ejercicio> ejerciciosRequest,
            Map<Integer, Ejercicio> cargados) {

        int orden = 1;
        for (CrearPlantillaRequest.Ejercicio ejercicioRequest : ejerciciosRequest) {
            Ejercicio ejercicio = ejercicio(ejercicioRequest.ejercicioId(), cargados);
            PlantillaEjercicio delDia = dia.agregarEjercicio(ejercicio, orden++, limpiar(ejercicioRequest.observacion()));
            int ordenSerie = 1;
            for (CrearPlantillaRequest.Serie serie : ejercicioRequest.series()) {
                validar(serie);
                Ejercicio base = null;
                if (serie.tipoCarga() == TipoCarga.PORCENTAJE_RM) {
                    // Por defecto, el mismo ejercicio (decisión 27).
                    base = serie.ejercicioBaseId() == null ? ejercicio : ejercicio(serie.ejercicioBaseId(), cargados);
                }
                delDia.agregarSerie(ordenSerie++, serie.tipoCarga(), serie.repeticiones(), serie.repeticionesParte2(),
                        serie.segundos(), serie.porcentaje(), serie.kilos(), base);
            }
        }
    }

    // Reglas entre campos de una serie; los rangos los valida Bean Validation.
    private static void validar(CrearPlantillaRequest.Serie serie) {
        if ((serie.repeticiones() == null) == (serie.segundos() == null)) {
            throw new DatosInvalidosException("Cada serie lleva repeticiones o segundos, uno de los dos.");
        }
        if (serie.repeticionesParte2() != null && serie.repeticiones() == null) {
            throw new DatosInvalidosException("repeticionesParte2 va solo junto con repeticiones.");
        }
        switch (serie.tipoCarga()) {
            case PORCENTAJE_RM -> {
                if (serie.porcentaje() == null) {
                    throw new DatosInvalidosException("Una serie en % del RM necesita el porcentaje.");
                }
                if (serie.kilos() != null) {
                    throw new DatosInvalidosException("Una serie en % del RM no lleva kilos.");
                }
            }
            case KILOS_FIJOS -> {
                if (serie.kilos() == null) {
                    throw new DatosInvalidosException("Una serie de kilos fijos necesita los kilos.");
                }
                if (serie.porcentaje() != null || serie.ejercicioBaseId() != null) {
                    throw new DatosInvalidosException(
                            "Una serie de kilos fijos no lleva porcentaje ni ejercicio base.");
                }
            }
            case SIN_CARGA -> {
                if (serie.porcentaje() != null || serie.kilos() != null || serie.ejercicioBaseId() != null) {
                    throw new DatosInvalidosException(
                            "Una serie sin carga no lleva porcentaje, kilos ni ejercicio base.");
                }
            }
        }
    }

    private Ejercicio ejercicio(int id, Map<Integer, Ejercicio> cargados) {
        Ejercicio ejercicio = cargados.get(id);
        if (ejercicio == null) {
            ejercicio = ejercicios.findById(id)
                    .orElseThrow(() -> new RecursoNoEncontradoException("Ejercicio no encontrado"));
            cargados.put(id, ejercicio);
        }
        return ejercicio;
    }

    // Sin espacios alrededor; vacío = null.
    private static String limpiar(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        return texto.trim();
    }

    private static AccesoDenegadoException sinAcceso() {
        return new AccesoDenegadoException("No tenés acceso a esta plantilla");
    }
}
