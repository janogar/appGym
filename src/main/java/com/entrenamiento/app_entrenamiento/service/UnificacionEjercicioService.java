package com.entrenamiento.app_entrenamiento.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.EjercicioResponse;
import com.entrenamiento.app_entrenamiento.dto.UnificacionEjercicioResponse;
import com.entrenamiento.app_entrenamiento.dto.UnificarEjercicioRequest;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;
import com.entrenamiento.app_entrenamiento.repository.ClipTecnicaRepository;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository;
import com.entrenamiento.app_entrenamiento.repository.PlantillaRepository;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSeriePlanRepository;
import com.entrenamiento.app_entrenamiento.repository.VocabularioEntrenadorRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;
import com.entrenamiento.app_entrenamiento.service.mapper.EjercicioMapper;

// Unificar un ejercicio duplicado con el que queda (decisiones 19 y 81). Solo
// el ADMIN. Las seis referencias de "usado" (decisión 80) y los clips de técnica
// (decisión 158) pasan al que queda; peso, repeticiones y fechas no cambian. El duplicado queda desactivado.
@Service
public class UnificacionEjercicioService {

    private final EjercicioRepository ejercicioRepository;
    private final PlantillaRepository plantillaRepository;
    private final PlanAsignadoRepository planAsignadoRepository;
    private final ResultadoSeriePlanRepository resultadoRepository;
    private final RegistroRMRepository registroRMRepository;
    private final VocabularioEntrenadorRepository vocabularioRepository;
    private final ClipTecnicaRepository clipRepository;
    private final AuditoriaService auditoriaService;

    public UnificacionEjercicioService(
            EjercicioRepository ejercicioRepository,
            PlantillaRepository plantillaRepository,
            PlanAsignadoRepository planAsignadoRepository,
            ResultadoSeriePlanRepository resultadoRepository,
            RegistroRMRepository registroRMRepository,
            VocabularioEntrenadorRepository vocabularioRepository,
            ClipTecnicaRepository clipRepository,
            AuditoriaService auditoriaService) {

        this.ejercicioRepository = ejercicioRepository;
        this.plantillaRepository = plantillaRepository;
        this.planAsignadoRepository = planAsignadoRepository;
        this.resultadoRepository = resultadoRepository;
        this.registroRMRepository = registroRMRepository;
        this.vocabularioRepository = vocabularioRepository;
        this.clipRepository = clipRepository;
        this.auditoriaService = auditoriaService;
    }

    // duplicadoId es el {id} de la ruta; el que queda viene en el cuerpo.
    @Transactional
    public UnificacionEjercicioResponse unificar(
            UsuarioAutenticado autenticado, int duplicadoId, UnificarEjercicioRequest request) {

        if (autenticado.rol() != Rol.ADMIN) {
            throw new AccesoDenegadoException("Solo un administrador puede hacer esto");
        }
        Integer quedaId = request == null ? null : request.ejercicioId();
        if (quedaId == null) {
            throw new DatosInvalidosException("Indica el ejercicio que queda.");
        }
        if (quedaId == duplicadoId) {
            throw new DatosInvalidosException("Un ejercicio no se unifica consigo mismo.");
        }
        Ejercicio duplicado = buscar(duplicadoId);
        Ejercicio queda = buscar(quedaId);
        if (!queda.isActivo()) {
            throw new ConflictoException("El ejercicio que queda está desactivado.");
        }

        // Antes de los UPDATE: vacían el contexto de persistencia y las
        // entidades quedan desconectadas. El primero baja la desactivación y las
        // referencias limpiadas de queda.
        if (queda.getRmBase() != null && queda.getRmBase().getId() == duplicadoId) {
            queda.setRmBase(null);
        }
        if (queda.getRmEstimadoDe() != null && queda.getRmEstimadoDe().getId() == duplicadoId) {
            queda.setRmEstimadoDe(null);
            queda.setRmEstimadoPorcentaje(null);
        }
        EjercicioResponse respuesta = EjercicioMapper.aResponse(queda);
        String detalle = detalle(duplicado, queda);
        String textoQueda = VocabularioEntrenadorService.normalizar(queda.getNombre());
        duplicado.setActivo(false);

        int ejerciciosPlantilla = plantillaRepository.unificarEjercicio(duplicadoId, quedaId);
        int seriesPlantilla = plantillaRepository.unificarEjercicioBase(duplicadoId, quedaId);
        int ejerciciosPlan = planAsignadoRepository.unificarEjercicio(duplicadoId, quedaId);
        int seriesPlan = planAsignadoRepository.unificarEjercicioBase(duplicadoId, quedaId);
        int resultados = resultadoRepository.unificarEjercicio(duplicadoId, quedaId);
        int rm = registroRMRepository.unificarEjercicio(duplicadoId, quedaId);
        ejercicioRepository.limpiarRmBaseAlUnificar(duplicadoId, quedaId);
        ejercicioRepository.unificarRmBase(duplicadoId, quedaId);
        ejercicioRepository.limpiarRmEstimadoAlUnificar(duplicadoId, quedaId);
        ejercicioRepository.unificarRmEstimadoDe(duplicadoId, quedaId);
        vocabularioRepository.sumarAlUnificar(duplicadoId, quedaId);
        vocabularioRepository.borrarDuplicadosAlUnificar(duplicadoId, quedaId);
        vocabularioRepository.unificarEjercicio(duplicadoId, quedaId);
        vocabularioRepository.borrarExactosAlUnificar(quedaId, textoQueda);
        clipRepository.unificarEjercicio(duplicadoId, quedaId);

        auditoriaService.registrar(TipoEventoAuditoria.UNIFICACION_EJERCICIO, autenticado.id(), autenticado.id(),
                detalle);
        return new UnificacionEjercicioResponse(
                respuesta, ejerciciosPlantilla, seriesPlantilla, ejerciciosPlan, seriesPlan, resultados, rm);
    }

    private Ejercicio buscar(int id) {
        return ejercicioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Ejercicio no encontrado"));
    }

    // Sin emails ni nombres de personas (decisión 66): ids y nombres de los dos
    // ejercicios, cortado a los 255 caracteres de la columna.
    static String detalle(Ejercicio duplicado, Ejercicio queda) {
        String detalle = "Ejercicio " + duplicado.getId() + " (" + duplicado.getNombre() + ") unificado en "
                + queda.getId() + " (" + queda.getNombre() + ")";
        return detalle.length() <= 255 ? detalle : detalle.substring(0, 255);
    }
}
