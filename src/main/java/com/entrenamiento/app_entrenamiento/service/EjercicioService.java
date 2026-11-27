package com.entrenamiento.app_entrenamiento.service;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.CrearEjercicioRequest;
import com.entrenamiento.app_entrenamiento.dto.EjercicioResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;
import com.entrenamiento.app_entrenamiento.service.mapper.EjercicioMapper;

// Catálogo de ejercicios (sección 5, decisiones 18, 20, 21 y 80). Crean el
// ENTRENADOR y el ADMIN; editan y borran su creador o el ADMIN; desactiva y
// reactiva solo el ADMIN. Un ejercicio usado no se borra: se desactiva.
@Service
@Transactional(readOnly = true)
public class EjercicioService {

    private final EjercicioRepository ejercicioRepository;
    private final UsuarioRepository usuarioRepository;
    private final AuditoriaService auditoriaService;

    public EjercicioService(
            EjercicioRepository ejercicioRepository,
            UsuarioRepository usuarioRepository,
            AuditoriaService auditoriaService) {

        this.ejercicioRepository = ejercicioRepository;
        this.usuarioRepository = usuarioRepository;
        this.auditoriaService = auditoriaService;
    }

    // El catálogo activo (decisión 18); con incluirInactivos, todos.
    public List<EjercicioResponse> listar(boolean incluirInactivos) {
        List<Ejercicio> lista = incluirInactivos
                ? ejercicioRepository.findAll()
                : ejercicioRepository.findByActivoTrue();
        return lista.stream()
                .map(EjercicioMapper::aResponse)
                .toList();
    }

    // También un ejercicio desactivado: los planes lo siguen mostrando.
    public EjercicioResponse obtener(int id) {
        return EjercicioMapper.aResponse(buscar(id));
    }

    // Alta en el catálogo: un entrenador o el ADMIN, que queda como creador.
    // Nombre y tipo obligatorios (el tipo es texto libre: WU, P, PLIO…); el
    // nombre no se puede repetir.
    @Transactional
    public EjercicioResponse crear(UsuarioAutenticado autenticado, CrearEjercicioRequest request) {
        if (autenticado.rol() == Rol.JUGADOR) {
            throw new AccesoDenegadoException("Solo un entrenador o un administrador puede hacer esto");
        }

        String nombre = limpiar(request.nombre());
        String tipo = limpiar(request.tipo());
        validar(nombre, tipo);
        if (ejercicioRepository.existsByNombreIgnoreCase(nombre)) {
            throw nombreRepetido();
        }

        Ejercicio ejercicio = new Ejercicio(nombre, tipo, usuarioRepository.getReferenceById(autenticado.id()));
        return EjercicioMapper.aResponse(ejercicioRepository.save(ejercicio));
    }

    // Cambia nombre y tipo, también de un ejercicio usado o desactivado. El
    // nombre sigue único, sin contar el propio.
    @Transactional
    public EjercicioResponse editar(UsuarioAutenticado autenticado, int id, CrearEjercicioRequest request) {
        Ejercicio ejercicio = buscar(id);
        verificarCreadorOAdmin(autenticado, ejercicio);

        String nombre = limpiar(request.nombre());
        String tipo = limpiar(request.tipo());
        validar(nombre, tipo);
        if (ejercicioRepository.existsByNombreIgnoreCaseAndIdNot(nombre, id)) {
            throw nombreRepetido();
        }

        ejercicio.setNombre(nombre);
        ejercicio.setTipo(tipo);
        return EjercicioMapper.aResponse(ejercicio);
    }

    // Borra un ejercicio sin uso (decisión 20); uno usado da 409.
    @Transactional
    public void borrar(UsuarioAutenticado autenticado, int id) {
        Ejercicio ejercicio = buscar(id);
        verificarCreadorOAdmin(autenticado, ejercicio);
        if (ejercicioRepository.estaUsado(id)) {
            throw enUso();
        }

        auditoriaService.registrar(TipoEventoAuditoria.BORRADO_EJERCICIO, autenticado.id(), autenticado.id(),
                detalle(ejercicio));
        try {
            ejercicioRepository.delete(ejercicio);
            ejercicioRepository.flush();
        } catch (DataIntegrityViolationException e) {
            // Otro pedido lo usó entre el chequeo y el borrado.
            throw enUso();
        }
    }

    // Solo el ADMIN. Idempotente: si ya estaba desactivado, no deja evento.
    @Transactional
    public EjercicioResponse desactivar(UsuarioAutenticado autenticado, int id) {
        return cambiarActivo(autenticado, id, false, TipoEventoAuditoria.DESACTIVACION_EJERCICIO);
    }

    // Solo el ADMIN. Idempotente: si ya estaba activo, no deja evento.
    @Transactional
    public EjercicioResponse reactivar(UsuarioAutenticado autenticado, int id) {
        return cambiarActivo(autenticado, id, true, TipoEventoAuditoria.REACTIVACION_EJERCICIO);
    }

    private EjercicioResponse cambiarActivo(
            UsuarioAutenticado autenticado, int id, boolean activo, TipoEventoAuditoria tipo) {

        if (autenticado.rol() != Rol.ADMIN) {
            throw new AccesoDenegadoException("Solo un administrador puede hacer esto");
        }
        Ejercicio ejercicio = buscar(id);
        if (ejercicio.isActivo() != activo) {
            ejercicio.setActivo(activo);
            auditoriaService.registrar(tipo, autenticado.id(), autenticado.id(), detalle(ejercicio));
        }
        return EjercicioMapper.aResponse(ejercicio);
    }

    // El ADMIN, o el entrenador que lo creó. Un ejercicio sin creador (los
    // iniciales) lo escribe solo el ADMIN.
    private static void verificarCreadorOAdmin(UsuarioAutenticado autenticado, Ejercicio ejercicio) {
        if (autenticado.rol() == Rol.ADMIN) {
            return;
        }
        boolean esCreador = autenticado.rol() == Rol.ENTRENADOR
                && ejercicio.getCreadoPor() != null
                && ejercicio.getCreadoPor().getId() == autenticado.id();
        if (!esCreador) {
            throw new AccesoDenegadoException("Solo su creador o un administrador puede hacer esto");
        }
    }

    private Ejercicio buscar(int id) {
        return ejercicioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Ejercicio no encontrado"));
    }

    private static void validar(String nombre, String tipo) {
        if (nombre.isBlank() || tipo.isBlank()) {
            throw new DatosInvalidosException("Completa el nombre y el tipo del ejercicio.");
        }
    }

    // Sin emails ni nombres de personas (decisión 66): el id y el nombre del
    // ejercicio, cortado a los 255 caracteres de la columna.
    static String detalle(Ejercicio ejercicio) {
        String detalle = "Ejercicio " + ejercicio.getId() + " (" + ejercicio.getNombre() + ")";
        return detalle.length() <= 255 ? detalle : detalle.substring(0, 255);
    }

    private static ConflictoException nombreRepetido() {
        return new ConflictoException("Ya existe un ejercicio con ese nombre.");
    }

    private static ConflictoException enUso() {
        return new ConflictoException("El ejercicio está en uso: no se puede borrar, solo desactivar.");
    }

    private static String limpiar(String texto) {
        return texto == null ? "" : texto.trim();
    }
}
