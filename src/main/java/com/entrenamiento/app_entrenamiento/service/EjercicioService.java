package com.entrenamiento.app_entrenamiento.service;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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

    private static final Set<String> HOSTS_YOUTUBE = Set.of("youtube.com", "www.youtube.com", "m.youtube.com");
    private static final Set<String> HOSTS_YOUTU_BE = Set.of("youtu.be", "www.youtu.be");
    private static final Set<String> HOSTS_NOCOOKIE = Set.of("youtube-nocookie.com", "www.youtube-nocookie.com");
    private static final Pattern ID_YOUTUBE = Pattern.compile("^[A-Za-z0-9_-]{11}$");
    private static final Pattern PATH_YOUTU_BE = Pattern.compile("^/([A-Za-z0-9_-]{11})$");
    private static final Pattern PATH_SHORTS_O_EMBED = Pattern.compile("^/(?:shorts|embed)/([A-Za-z0-9_-]{11})$");
    private static final Pattern PATH_EMBED = Pattern.compile("^/embed/([A-Za-z0-9_-]{11})$");
    private static final Pattern DIGITOS = Pattern.compile("^\\d+$");
    private static final Pattern TIEMPO_YOUTUBE = Pattern.compile("^(?:(\\d+)h)?(?:(\\d+)m)?(?:(\\d+)s)?$");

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
        String video = validarVideo(request.video());
        validarEstimado(request.rmEstimadoDeId(), request.rmEstimadoPorcentaje());
        verificarNombreLibre(nombre, null);

        Ejercicio rmBase = resolverReferencia(request.rmBaseId(), null, null,
                "Un ejercicio no puede tomarse a sí mismo como RM base.");
        Ejercicio rmEstimadoDe = resolverReferencia(request.rmEstimadoDeId(), null, null,
                "Un ejercicio no puede estimarse a sí mismo.");

        Ejercicio ejercicio = new Ejercicio(nombre, tipo, usuarioRepository.getReferenceById(autenticado.id()));
        ejercicio.setVideo(video);
        ejercicio.setRmBase(rmBase);
        ejercicio.setRmEstimadoDe(rmEstimadoDe);
        ejercicio.setRmEstimadoPorcentaje(rmEstimadoDe == null ? null : request.rmEstimadoPorcentaje());
        return EjercicioMapper.aResponse(ejercicioRepository.save(ejercicio));
    }

    // Cambia nombre, tipo, link de video y configuración de RM, también de un
    // ejercicio usado o desactivado. El nombre sigue único, sin contar el propio.
    @Transactional
    public EjercicioResponse editar(UsuarioAutenticado autenticado, int id, CrearEjercicioRequest request) {
        Ejercicio ejercicio = buscar(id);
        verificarCreadorOAdmin(autenticado, ejercicio);

        String nombre = limpiar(request.nombre());
        String tipo = limpiar(request.tipo());
        validar(nombre, tipo);
        String video = validarVideo(request.video());
        validarAutoReferencia(id, request.rmBaseId(), request.rmEstimadoDeId());
        validarEstimado(request.rmEstimadoDeId(), request.rmEstimadoPorcentaje());
        verificarNombreLibre(nombre, ejercicio);

        Ejercicio rmBase = resolverReferencia(request.rmBaseId(), id, ejercicio.getRmBase(),
                "Un ejercicio no puede tomarse a sí mismo como RM base.");
        Ejercicio rmEstimadoDe = resolverReferencia(request.rmEstimadoDeId(), id, ejercicio.getRmEstimadoDe(),
                "Un ejercicio no puede estimarse a sí mismo.");

        ejercicio.setNombre(nombre);
        ejercicio.setTipo(tipo);
        ejercicio.setVideo(video);
        ejercicio.setRmBase(rmBase);
        ejercicio.setRmEstimadoDe(rmEstimadoDe);
        ejercicio.setRmEstimadoPorcentaje(rmEstimadoDe == null ? null : request.rmEstimadoPorcentaje());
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

    private static void validarAutoReferencia(int id, Integer rmBaseId, Integer rmEstimadoDeId) {
        if (rmBaseId != null && rmBaseId == id) {
            throw new DatosInvalidosException("Un ejercicio no puede tomarse a sí mismo como RM base.");
        }
        if (rmEstimadoDeId != null && rmEstimadoDeId == id) {
            throw new DatosInvalidosException("Un ejercicio no puede estimarse a sí mismo.");
        }
    }

    private static void validarEstimado(Integer rmEstimadoDeId, Double rmEstimadoPorcentaje) {
        if ((rmEstimadoDeId == null) != (rmEstimadoPorcentaje == null)) {
            throw new DatosInvalidosException("Para estimar el RM completá el ejercicio y el porcentaje.");
        }
        if (rmEstimadoPorcentaje != null && (Double.isNaN(rmEstimadoPorcentaje)
                || Double.isInfinite(rmEstimadoPorcentaje)
                || rmEstimadoPorcentaje <= 0
                || rmEstimadoPorcentaje > 200)) {
            throw new DatosInvalidosException("El porcentaje de RM estimado va de mayor que 0 hasta 200.");
        }
    }

    private Ejercicio resolverReferencia(Integer id, Integer propioId, Ejercicio previo, String mensajePropio) {
        if (id == null) {
            return null;
        }
        if (propioId != null && id.equals(propioId)) {
            throw new DatosInvalidosException(mensajePropio);
        }
        Ejercicio encontrado = buscar(id);
        boolean conservado = previo != null && previo.getId() == encontrado.getId();
        if (!encontrado.isActivo() && !conservado) {
            throw new ConflictoException("El ejercicio " + encontrado.getNombre() + " está desactivado.");
        }
        return encontrado;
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

    // Valida y normaliza un link de YouTube opcional (decisión 129). Vacío o
    // null devuelve null (borra el video); otro formato lanza 400.
    static String validarVideo(String raw) {
        String limpio = limpiar(raw);
        if (limpio.isEmpty()) {
            return null;
        }
        URI uri;
        try {
            uri = new URI(limpio);
        } catch (URISyntaxException e) {
            throw videoInvalido();
        }
        String esquema = uri.getScheme();
        if (esquema == null
                || (!esquema.equalsIgnoreCase("http") && !esquema.equalsIgnoreCase("https"))
                || uri.getUserInfo() != null
                || uri.getPort() != -1
                || uri.getHost() == null) {
            throw videoInvalido();
        }
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        String path = uri.getPath() == null ? "" : uri.getPath();
        if (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        Map<String, String> query = parsearQuery(uri.getRawQuery());

        String id = extraerIdYoutube(host, path, query);
        if (id == null) {
            throw videoInvalido();
        }

        Integer startParam = query.containsKey("start") ? parsearSegundos(query.get("start"), false) : null;
        Integer tParam = query.containsKey("t") ? parsearTiempoYoutube(query.get("t")) : null;
        Integer start = startParam != null ? startParam : tParam;
        Integer end = query.containsKey("end") ? parsearSegundos(query.get("end"), true) : null;

        if (start != null && end != null && end <= start) {
            throw new DatosInvalidosException("El fin del video tiene que ser mayor que el inicio.");
        }

        StringBuilder url = new StringBuilder("https://www.youtube.com/watch?v=").append(id);
        if (start != null) {
            url.append("&start=").append(start);
        }
        if (end != null) {
            url.append("&end=").append(end);
        }
        return url.toString();
    }

    private static String extraerIdYoutube(String host, String path, Map<String, String> query) {
        if (HOSTS_YOUTU_BE.contains(host)) {
            Matcher m = PATH_YOUTU_BE.matcher(path);
            return m.matches() ? m.group(1) : null;
        }
        if (HOSTS_NOCOOKIE.contains(host)) {
            Matcher m = PATH_EMBED.matcher(path);
            return m.matches() ? m.group(1) : null;
        }
        if (HOSTS_YOUTUBE.contains(host)) {
            if ("/watch".equals(path)) {
                String v = query.get("v");
                return v != null && ID_YOUTUBE.matcher(v).matches() ? v : null;
            }
            Matcher m = PATH_SHORTS_O_EMBED.matcher(path);
            return m.matches() ? m.group(1) : null;
        }
        return null;
    }

    private static Map<String, String> parsearQuery(String rawQuery) {
        Map<String, String> params = new HashMap<>();
        if (rawQuery == null || rawQuery.isEmpty()) {
            return params;
        }
        for (String par : rawQuery.split("&")) {
            if (par.isEmpty()) {
                continue;
            }
            int eq = par.indexOf('=');
            try {
                String clave = URLDecoder.decode(eq < 0 ? par : par.substring(0, eq), StandardCharsets.UTF_8);
                String valor = eq < 0 ? "" : URLDecoder.decode(par.substring(eq + 1), StandardCharsets.UTF_8);
                params.put(clave, valor);
            } catch (IllegalArgumentException e) {
                throw videoInvalido();
            }
        }
        return params;
    }

    private static int parsearSegundos(String texto, boolean estrictamentePositivo) {
        if (texto == null || !DIGITOS.matcher(texto).matches()) {
            throw new DatosInvalidosException("Los segundos de inicio y fin tienen que ser números enteros.");
        }
        int valor;
        try {
            valor = Integer.parseInt(texto);
        } catch (NumberFormatException e) {
            throw new DatosInvalidosException("Los segundos de inicio y fin tienen que ser números enteros.");
        }
        if (estrictamentePositivo && valor <= 0) {
            throw new DatosInvalidosException("El fin del video tiene que ser mayor que 0.");
        }
        return valor;
    }

    private static int parsearTiempoYoutube(String texto) {
        if (texto == null || texto.isEmpty()) {
            throw new DatosInvalidosException("Los segundos de inicio y fin tienen que ser números enteros.");
        }
        if (DIGITOS.matcher(texto).matches()) {
            return parsearSegundos(texto, false);
        }
        Matcher m = TIEMPO_YOUTUBE.matcher(texto);
        if (!m.matches() || (m.group(1) == null && m.group(2) == null && m.group(3) == null)) {
            throw new DatosInvalidosException("Los segundos de inicio y fin tienen que ser números enteros.");
        }
        try {
            long horas = m.group(1) == null ? 0 : Long.parseLong(m.group(1));
            long minutos = m.group(2) == null ? 0 : Long.parseLong(m.group(2));
            long segundos = m.group(3) == null ? 0 : Long.parseLong(m.group(3));
            long total = Math.addExact(
                    Math.addExact(Math.multiplyExact(horas, 3600L), Math.multiplyExact(minutos, 60L)),
                    segundos);
            if (total > Integer.MAX_VALUE) {
                throw new DatosInvalidosException("Los segundos de inicio y fin tienen que ser números enteros.");
            }
            return (int) total;
        } catch (NumberFormatException | ArithmeticException e) {
            throw new DatosInvalidosException("Los segundos de inicio y fin tienen que ser números enteros.");
        }
    }

    private static DatosInvalidosException videoInvalido() {
        return new DatosInvalidosException("El link del video tiene que ser una URL válida de YouTube.");
    }
}
