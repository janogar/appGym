package com.entrenamiento.app_entrenamiento.service;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.ResultadoSerieRequest;
import com.entrenamiento.app_entrenamiento.dto.ResultadoSerieResponse;
import com.entrenamiento.app_entrenamiento.model.BloqueCarga;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.EjercicioEntrenamiento;
import com.entrenamiento.app_entrenamiento.model.Entrenamiento;
import com.entrenamiento.app_entrenamiento.model.RegistroRM;
import com.entrenamiento.app_entrenamiento.model.ResultadoSerie;
import com.entrenamiento.app_entrenamiento.model.SemanaEntrenamiento;
import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.EntrenamientoRepository;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSerieRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;
import com.entrenamiento.app_entrenamiento.service.mapper.RegistroRMMapper;
import com.entrenamiento.app_entrenamiento.service.mapper.ResultadoMapper;

// Registro de resultados de series (acceso de "Escritura propia", decisión 41).
// Misma lógica que EntrenamientoService.guardarResultadoSerie, pero los datos
// inválidos lanzan excepciones de dominio en vez de ignorarse (decisión 40).
@Service
@Transactional
public class ResultadoService {

    private final AccesoJugadorService accesoJugadorService;
    private final SemanaEntrenamientoService semanaEntrenamientoService;
    private final EntrenamientoRepository entrenamientoRepository;
    private final ResultadoSerieRepository resultadoSerieRepository;
    private final RegistroRMRepository registroRMRepository;
    private final UsuarioRepository usuarioRepository;
    private final AuditoriaService auditoriaService;
    private final Clock clock;

    public ResultadoService(
            AccesoJugadorService accesoJugadorService,
            SemanaEntrenamientoService semanaEntrenamientoService,
            EntrenamientoRepository entrenamientoRepository,
            ResultadoSerieRepository resultadoSerieRepository,
            RegistroRMRepository registroRMRepository,
            UsuarioRepository usuarioRepository,
            AuditoriaService auditoriaService,
            Clock clock) {

        this.accesoJugadorService = accesoJugadorService;
        this.semanaEntrenamientoService = semanaEntrenamientoService;
        this.entrenamientoRepository = entrenamientoRepository;
        this.resultadoSerieRepository = resultadoSerieRepository;
        this.registroRMRepository = registroRMRepository;
        this.usuarioRepository = usuarioRepository;
        this.auditoriaService = auditoriaService;
        this.clock = clock;
    }

    // Guarda el resultado en la semana activa (la crea si no hay). Una serie ya
    // registrada esa semana da 409. Si el peso supera el RM vigente, el RM sube
// y el alta queda en la auditoría (decisión 58).
    public ResultadoSerieResponse registrar(
            UsuarioAutenticado autenticado, int jugadorId, int dia, ResultadoSerieRequest request) {

        accesoJugadorService.verificarEscrituraPropia(autenticado, jugadorId);
        Entrenamiento entrenamiento = entrenamientoRepository.findByJugadorIdAndDia(jugadorId, dia)
                .orElseThrow(() -> new RecursoNoEncontradoException("Día no encontrado"));
        EjercicioEntrenamiento ejercicioDelDia = entrenamiento.obtenerEjercicio(request.ejercicioDelDiaId());
        if (ejercicioDelDia == null) {
            throw new RecursoNoEncontradoException("Ejercicio del día no encontrado");
        }
        validarBloqueYSerie(ejercicioDelDia, request.bloque(), request.serie());

        Usuario jugador = usuarioRepository.findById(jugadorId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Jugador no encontrado"));
        SemanaEntrenamiento semana = semanaEntrenamientoService.crearPrimeraSemana(jugador);

        if (resultadoSerieRepository
                .existsBySemanaIdAndJugadorIdAndEjercicioEntrenamientoIdAndNumeroBloqueAndNumeroSerie(
                        semana.getId(), jugadorId, ejercicioDelDia.getId(), request.bloque(), request.serie())) {
            throw new ConflictoException("La serie ya está registrada esta semana");
        }

        Ejercicio ejercicio = ejercicioDelDia.getEjercicio();
        double rmAnterior = rmVigente(jugadorId, ejercicio.getId());
        double peso = request.peso();
        int repeticiones = request.repeticiones();
        LocalDate hoy = LocalDate.now(clock);

        ResultadoSerie resultado = new ResultadoSerie(
                ejercicio,
                ejercicioDelDia,
                dia,
                hoy,
                request.bloque(),
                request.serie(),
                peso,
                repeticiones,
                valor(request.repeticionesParte2()),
                rmAnterior);
        resultado.setJugador(jugador);
        resultado.setSemana(semana);
        resultado.setSegundos(valor(request.segundos()));
        resultado.setAlturaSaltoCm(request.alturaSaltoCm());
        resultado = resultadoSerieRepository.save(resultado);

        boolean rmActualizado = repeticiones > 0 && peso > 0 && peso > rmAnterior;
        if (rmActualizado) {
            RegistroRM nuevo = new RegistroRM(ejercicio, peso, hoy);
            nuevo.setJugador(jugador);
            registroRMRepository.save(nuevo);
            auditoriaService.registrar(TipoEventoAuditoria.ALTA_RM, autenticado.id(), jugadorId,
                    RegistroRMService.detalleAltaRM(ejercicio.getId(), peso, "resultado"));
        }
        return ResultadoMapper.aResponse(resultado, rmActualizado);
    }

    // El bloque tiene que estar configurado y la serie existir en él (mismo
    // conteo que DiaMapper: segundos si es por tiempo, si no repeticiones).
    private static void validarBloqueYSerie(EjercicioEntrenamiento ejercicioDelDia, int numeroBloque, int serie) {
        BloqueCarga bloque = ejercicioDelDia.getBloques().stream()
                .filter(b -> b.getNumeroBloque() == numeroBloque)
                .findFirst()
                .orElseThrow(() -> new DatosInvalidosException("El bloque " + numeroBloque + " no existe"));
        int cantidad = bloque.isUsaSegundos()
                ? bloque.getSegundos().size()
                : bloque.getRepeticiones().size();
        if (serie > cantidad) {
            throw new DatosInvalidosException("La serie " + serie + " no existe en el bloque " + numeroBloque);
        }
    }

    // RM vigente (decisión 28); 0 si no hay ninguno, como la web.
    private double rmVigente(int jugadorId, int ejercicioId) {
        return registroRMRepository.findByJugadorIdAndEjercicioId(jugadorId, ejercicioId).stream()
                .max(RegistroRMMapper.VIGENCIA)
                .map(RegistroRM::getPeso)
                .orElse(0.0);
    }

    private static int valor(Integer opcional) {
        return opcional == null ? 0 : opcional;
    }
}
