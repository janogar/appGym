package com.entrenamiento.app_entrenamiento.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.CrearEjercicioRequest;
import com.entrenamiento.app_entrenamiento.dto.EjercicioResponse;
import com.entrenamiento.app_entrenamiento.dto.EjercicioSimilarResponse;
import com.entrenamiento.app_entrenamiento.dto.GrupoDuplicadosResponse;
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

    // Puntajes de NombresEjercicio.similitud, medidos sobre ejercicios.csv
    // (T82): desde SIMILAR se avisa al escribir; desde DUPLICADO, el par va a
    // "Posibles duplicados".
    static final int SIMILAR = 60;
    static final int DUPLICADO = 85;
    private static final int MAX_SIMILARES = 5;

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

    // Los más parecidos a un nombre en el catálogo activo, del más parecido al
    // menos (T82). Sin nombre, ninguno. Solo avisan: no bloquean nada.
    public List<EjercicioSimilarResponse> similares(String nombre) {
        String buscado = NombresEjercicio.normalizar(nombre);
        if (buscado.isEmpty()) {
            return List.of();
        }
        record Puntuado(Ejercicio ejercicio, int puntaje) {
        }
        return ejercicioRepository.findByActivoTrue().stream()
                .map(e -> new Puntuado(e, NombresEjercicio.similitud(buscado, NombresEjercicio.normalizar(e.getNombre()))))
                .filter(p -> p.puntaje() >= SIMILAR)
                .sorted(Comparator.comparingInt(Puntuado::puntaje).reversed()
                        .thenComparing(p -> p.ejercicio().getNombre(), String.CASE_INSENSITIVE_ORDER))
                .limit(MAX_SIMILARES)
                .map(p -> new EjercicioSimilarResponse(
                        p.ejercicio().getId(), p.ejercicio().getNombre(), p.ejercicio().getTipo(), p.puntaje()))
                .toList();
    }

    // Grupos de ejercicios activos que pueden ser el mismo (T82), solo para el
    // ADMIN: dos con puntaje DUPLICADO o más van al mismo grupo, y los grupos
    // se juntan si comparten un ejercicio. Del más parecido al menos.
    public List<GrupoDuplicadosResponse> duplicados(UsuarioAutenticado autenticado) {
        if (autenticado.rol() != Rol.ADMIN) {
            throw new AccesoDenegadoException("Solo un administrador puede hacer esto");
        }
        List<Ejercicio> activos = ejercicioRepository.findByActivoTrue();
        List<String> normalizados = activos.stream().map(e -> NombresEjercicio.normalizar(e.getNombre())).toList();

        int[] grupo = new int[activos.size()];
        int[] puntaje = new int[activos.size()];
        for (int i = 0; i < grupo.length; i++) {
            grupo[i] = i;
        }
        for (int i = 0; i < activos.size(); i++) {
            for (int j = i + 1; j < activos.size(); j++) {
                int similitud = NombresEjercicio.similitud(normalizados.get(i), normalizados.get(j));
                if (similitud >= DUPLICADO) {
                    int a = raiz(grupo, i);
                    int b = raiz(grupo, j);
                    grupo[b] = a;
                    puntaje[a] = Math.max(similitud, Math.max(puntaje[a], puntaje[b]));
                }
            }
        }

        Map<Integer, List<Ejercicio>> porGrupo = new HashMap<>();
        for (int i = 0; i < activos.size(); i++) {
            porGrupo.computeIfAbsent(raiz(grupo, i), k -> new ArrayList<>()).add(activos.get(i));
        }
        return porGrupo.entrySet().stream()
                .filter(e -> e.getValue().size() > 1)
                .map(e -> new GrupoDuplicadosResponse(puntaje[e.getKey()], e.getValue().stream()
                        .sorted(Comparator.comparing(Ejercicio::getNombre, String.CASE_INSENSITIVE_ORDER))
                        .map(EjercicioMapper::aResponse)
                        .toList()))
                .sorted(Comparator.comparingInt(GrupoDuplicadosResponse::puntaje).reversed()
                        .thenComparing(g -> g.ejercicios().get(0).nombre(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static int raiz(int[] grupo, int i) {
        while (grupo[i] != i) {
            grupo[i] = grupo[grupo[i]];
            i = grupo[i];
        }
        return i;
    }

    // Alta en el catálogo: un entrenador o el ADMIN, que queda como creador.
    // Nombre y tipo obligatorios (el tipo es texto libre: WU, P, PLIO…); el
    // nombre no se puede repetir, tampoco escrito de otra forma (T82).
    @Transactional
    public EjercicioResponse crear(UsuarioAutenticado autenticado, CrearEjercicioRequest request) {
        if (autenticado.rol() == Rol.JUGADOR) {
            throw new AccesoDenegadoException("Solo un entrenador o un administrador puede hacer esto");
        }

        String nombre = limpiar(request.nombre());
        String tipo = limpiar(request.tipo());
        validar(nombre, tipo);
        verificarNombreLibre(nombre, null);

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
        verificarNombreLibre(nombre, ejercicio);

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

    // El nombre es único después de normalizarlo (T82), entre todos los
    // ejercicios, también los desactivados; el 409 nombra al que ya existe. Al
    // editar no cuenta el propio, y un nombre que normalizado no cambia pasa
    // igual: los que ya coincidían quedan para que el ADMIN los unifique.
    private void verificarNombreLibre(String nombre, Ejercicio propio) {
        String normalizado = NombresEjercicio.normalizar(nombre);
        if (normalizado.isEmpty()
                || propio != null && normalizado.equals(NombresEjercicio.normalizar(propio.getNombre()))) {
            return;
        }
        ejercicioRepository.findAll().stream()
                .filter(otro -> propio == null || otro.getId() != propio.getId())
                .filter(otro -> normalizado.equals(NombresEjercicio.normalizar(otro.getNombre())))
                .findFirst()
                .ifPresent(otro -> {
                    throw new ConflictoException("Ya existe un ejercicio con ese nombre: " + otro.getNombre() + ".");
                });
    }

    private static ConflictoException enUso() {
        return new ConflictoException("El ejercicio está en uso: no se puede borrar, solo desactivar.");
    }

    private static String limpiar(String texto) {
        return texto == null ? "" : texto.trim();
    }
}
