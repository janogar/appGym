package com.entrenamiento.app_entrenamiento.service;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import com.entrenamiento.app_entrenamiento.dto.ClipEnlaceResponse;
import com.entrenamiento.app_entrenamiento.dto.ClipJugadorResponse;
import com.entrenamiento.app_entrenamiento.dto.ClipTecnicaResponse;
import com.entrenamiento.app_entrenamiento.model.ClipTecnica;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSerie;
import com.entrenamiento.app_entrenamiento.model.TipoCarga;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.ClipTecnicaRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

import jakarta.persistence.EntityManager;

// Clips de técnica (T89, decisión 123). El jugador con la función clips activa
// sube un clip a una serie de su plan activo (uno por serie, en un día de hoy o
// pasado, de hasta 30 s y 100 MB); lo ven el propio jugador, su entrenador y el
// ADMIN (13). Solo el jugador sube y borra; solo su entrenador comenta (una
// excepción de la sección 5, solo para los clips).
// - Archivos: el MP4 y la portada van a app.clips.carpeta, con un nombre al azar
//   (UUID). La subida no se corta por tiempo y no abre una transacción durante la
//   conversión: valida, convierte y recién entonces guarda la fila.
// - Enlaces: el <video> no manda el token, así que el archivo se sirve en una
//   ruta pública con firma (EnlacesClip) que vence a los 5 minutos.
// - Retención: sin backup (117). El borrado programado (84) llama a
//   borrarVencidosYHuerfanos: borra los clips de más de 30 días y los archivos
//   sin fila (los que dejó una cuenta borrada o una subida cortada).
// - El clip guarda el ejercicio, la fecha del día y la descripción de la serie
//   (decisión 158): no se borra con la serie, así dura sus 30 días aunque el
//   entrenador cambie el plan. Solo lo borran el jugador, el vencimiento o el
//   borrado de la cuenta.
@Service
public class ClipTecnicaService {

    private static final Logger log = LoggerFactory.getLogger(ClipTecnicaService.class);

    public static final String VIDEO = "video";
    public static final String PORTADA = "portada";

    static final int SEGUNDOS_MAXIMOS = 30;
    // Un clip de 30 s del iPhone puede medir 30,03 s: se acepta esa décima.
    static final double TOLERANCIA_SEGUNDOS = 0.5;
    public static final int DIAS_DE_VIDA = 30;
    static final Duration VIGENCIA_ENLACE = Duration.ofMinutes(5);
    // Un archivo sin fila más nuevo que esto puede ser una subida en curso.
    static final Duration GRACIA_HUERFANOS = Duration.ofDays(1);

    private final PlanAsignadoService planService;
    private final AccesoJugadorService acceso;
    private final ClipTecnicaRepository clips;
    private final AvisoService avisos;
    private final ConversorVideo conversor;
    private final EnlacesClip enlaces;
    private final EntityManager em;
    private final TransactionTemplate transaccion;
    private final Clock clock;
    private final Path carpeta;

    public ClipTecnicaService(
            PlanAsignadoService planService,
            AccesoJugadorService acceso,
            ClipTecnicaRepository clips,
            AvisoService avisos,
            ConversorVideo conversor,
            EnlacesClip enlaces,
            EntityManager em,
            PlatformTransactionManager transactionManager,
            Clock clock,
            @Value("${app.clips.carpeta}") String carpeta) {

        this.planService = planService;
        this.acceso = acceso;
        this.clips = clips;
        this.avisos = avisos;
        this.conversor = conversor;
        this.enlaces = enlaces;
        this.em = em;
        this.transaccion = new TransactionTemplate(transactionManager);
        this.clock = clock;
        this.carpeta = Path.of(carpeta).toAbsolutePath().normalize();
    }

    // Datos de la serie ya validada, para guardar la fila tras la conversión.
    private record Destino(int jugadorId, int serieId, int ejercicioId, LocalDate fecha, String serieTexto) {
    }

    public ClipTecnicaResponse subir(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int serieId, MultipartFile archivo) {

        Destino destino = transaccion.execute(estado -> validarSubida(autenticado, jugadorId, planId, serieId));
        if (archivo == null || archivo.isEmpty()) {
            throw new DatosInvalidosException("Falta el archivo del clip.");
        }
        String nombre = UUID.randomUUID().toString();
        Path original = carpeta.resolve(nombre + ".original");
        Path mp4 = rutaDe(nombre, VIDEO);
        Path portada = rutaDe(nombre, PORTADA);
        boolean guardado = false;
        try {
            Files.createDirectories(carpeta);
            archivo.transferTo(original);
            double duracion = conversor.duracion(original);
            if (duracion > SEGUNDOS_MAXIMOS + TOLERANCIA_SEGUNDOS) {
                throw new DatosInvalidosException("El clip dura más de " + SEGUNDOS_MAXIMOS + " segundos.");
            }
            conversor.convertir(original, mp4, portada);
            int segundos = Math.min(SEGUNDOS_MAXIMOS, (int) Math.ceil(duracion));
            long tamano = Files.size(mp4);
            ClipTecnicaResponse respuesta = transaccion.execute(
                    estado -> guardar(destino, nombre, segundos, tamano));
            guardado = true;
            return respuesta;
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo guardar el clip", e);
        } finally {
            borrarSilencioso(original);
            if (!guardado) {
                borrarSilencioso(mp4);
                borrarSilencioso(portada);
            }
        }
    }

    private Destino validarSubida(UsuarioAutenticado autenticado, int jugadorId, int planId, int serieId) {
        acceso.verificarEscrituraPropia(autenticado, jugadorId);
        PlanAsignado plan = planService.delJugador(jugadorId, planId);
        if (!plan.isActivo()) {
            throw new ConflictoException("El plan no está activo: no se pueden subir clips.");
        }
        if (!plan.getJugador().isUsaClips()) {
            throw new ConflictoException("La función de clips no está activada para este jugador.");
        }
        PlanAsignadoSerie serie = serie(plan, serieId);
        LocalDate hoy = LocalDate.now(clock);
        LocalDate fecha = serie.getEjercicioDia().getDia().getFechaActual();
        if (fecha.isAfter(hoy)) {
            throw new DatosInvalidosException("El día todavía no llegó: no se puede subir un clip.");
        }
        if (clips.existsBySerieId(serieId)) {
            throw new ConflictoException("La serie ya tiene un clip.");
        }
        return new Destino(jugadorId, serieId, serie.getEjercicioDia().getEjercicio().getId(), fecha,
                textoSerie(serie));
    }

    private ClipTecnicaResponse guardar(Destino destino, String nombre, int segundos, long tamano) {
        if (clips.existsBySerieId(destino.serieId())) {
            throw new ConflictoException("La serie ya tiene un clip.");
        }
        ClipTecnica clip = new ClipTecnica(
                em.getReference(PlanAsignadoSerie.class, destino.serieId()),
                em.getReference(Ejercicio.class, destino.ejercicioId()),
                destino.fecha(),
                destino.serieTexto(),
                em.getReference(Usuario.class, destino.jugadorId()),
                nombre, segundos, tamano, clock.instant());
        try {
            clip = clips.saveAndFlush(clip);
        } catch (DataIntegrityViolationException e) {
            // Otro pedido subió un clip a la misma serie entre el chequeo y el insert.
            throw new ConflictoException("La serie ya tiene un clip.");
        }
        avisos.clipSubido(clip);
        return aRespuesta(clip);
    }

    // Los clips del plan, del más nuevo al más viejo: el propio jugador, su
    // entrenador o el ADMIN. También con la función apagada: los que quedan se ven.
    @Transactional(readOnly = true)
    public List<ClipTecnicaResponse> listar(UsuarioAutenticado autenticado, int jugadorId, int planId) {
        acceso.verificarLectura(autenticado, jugadorId);
        planService.delJugador(jugadorId, planId);
        return clips.findByPlanId(planId).stream().map(ClipTecnicaService::aRespuesta).toList();
    }

    // Todos los clips del jugador, de todos sus planes y también los que quedaron
    // sin serie, del más nuevo al más viejo; con ejercicioId, solo los de ese ejercicio.
    @Transactional(readOnly = true)
    public List<ClipJugadorResponse> listarDelJugador(
            UsuarioAutenticado autenticado, int jugadorId, Integer ejercicioId) {

        acceso.verificarLectura(autenticado, jugadorId);
        List<ClipTecnica> encontrados = ejercicioId == null
                ? clips.findByJugadorIdOrderByCreadoEnDescIdDesc(jugadorId)
                : clips.findByJugadorIdAndEjercicioIdOrderByCreadoEnDescIdDesc(jugadorId, ejercicioId);
        return encontrados.stream().map(this::aRespuestaJugador).toList();
    }

    // Enlaces del video y la portada, firmados y válidos 5 minutos.
    @Transactional(readOnly = true)
    public ClipEnlaceResponse enlace(UsuarioAutenticado autenticado, int jugadorId, int planId, int clipId) {
        acceso.verificarLectura(autenticado, jugadorId);
        return enlaceDe(delPlan(jugadorId, planId, clipId));
    }

    // Igual, sin pasar por el plan: sirve también para un clip sin serie (T140).
    @Transactional(readOnly = true)
    public ClipEnlaceResponse enlace(UsuarioAutenticado autenticado, int jugadorId, int clipId) {
        acceso.verificarLectura(autenticado, jugadorId);
        return enlaceDe(delJugador(jugadorId, clipId));
    }

    private ClipEnlaceResponse enlaceDe(ClipTecnica clip) {
        Instant vence = clock.instant().plus(VIGENCIA_ENLACE);
        return new ClipEnlaceResponse(
                url(clip.getId(), VIDEO, vence), url(clip.getId(), PORTADA, vence), vence);
    }

    private String url(int clipId, String tipo, Instant vence) {
        long epoch = vence.getEpochSecond();
        return "/api/clips/" + clipId + "/" + tipo + "?vence=" + epoch + "&firma="
                + enlaces.firmar(clipId, tipo, epoch);
    }

    // El archivo detrás de un enlace firmado (ruta pública, sin token). Firma
    // incorrecta o vencida, 403; clip o archivo inexistente, 404.
    @Transactional(readOnly = true)
    public ArchivoClip archivo(int clipId, String tipo, long venceEpoch, String firma) {
        if (!VIDEO.equals(tipo) && !PORTADA.equals(tipo)) {
            throw new RecursoNoEncontradoException("Archivo no encontrado");
        }
        if (!enlaces.esValida(clipId, tipo, venceEpoch, firma)) {
            throw new AccesoDenegadoException("El enlace del clip no es válido");
        }
        if (clock.instant().getEpochSecond() > venceEpoch) {
            throw new AccesoDenegadoException("El enlace del clip venció");
        }
        ClipTecnica clip = clips.findById(clipId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Clip no encontrado"));
        Path ruta = rutaDe(clip.getArchivo(), tipo);
        if (!Files.isRegularFile(ruta)) {
            throw new RecursoNoEncontradoException("El archivo del clip ya no está");
        }
        return new ArchivoClip(new FileSystemResource(ruta),
                VIDEO.equals(tipo) ? MediaType.valueOf("video/mp4") : MediaType.IMAGE_JPEG);
    }

    // Lo borra el propio jugador, sin plazo y también con el plan inactivo (409
    // solo si el jugador está desactivado).
    public void borrar(UsuarioAutenticado autenticado, int jugadorId, int planId, int clipId) {
        acceso.verificarEscrituraPropia(autenticado, jugadorId);
        borrarClip(() -> delPlan(jugadorId, planId, clipId));
    }

    // Igual, sin pasar por el plan: sirve también para un clip sin serie (T140).
    public void borrar(UsuarioAutenticado autenticado, int jugadorId, int clipId) {
        acceso.verificarEscrituraPropia(autenticado, jugadorId);
        borrarClip(() -> delJugador(jugadorId, clipId));
    }

    private void borrarClip(Supplier<ClipTecnica> busqueda) {
        ClipTecnica clip = transaccion.execute(estado -> {
            ClipTecnica encontrado = busqueda.get();
            clips.delete(encontrado);
            return encontrado;
        });
        borrarArchivos(List.of(clip.getArchivo()));
    }

    // Deja o reemplaza el comentario del entrenador (también con el plan inactivo,
    // como marcar leído; 409 si el jugador está desactivado).
    @Transactional
    public ClipTecnicaResponse comentar(
            UsuarioAutenticado autenticado, int jugadorId, int planId, int clipId, String texto) {

        acceso.verificarEscrituraPlan(autenticado, jugadorId);
        ClipTecnica clip = delPlan(jugadorId, planId, clipId);
        clip.comentar(texto, clock.instant());
        avisos.clipComentado(clip);
        return aRespuesta(clip);
    }

    // Igual, sin pasar por el plan: sirve también para un clip sin serie (T140).
    @Transactional
    public ClipJugadorResponse comentarDelJugador(
            UsuarioAutenticado autenticado, int jugadorId, int clipId, String texto) {

        acceso.verificarEscrituraPlan(autenticado, jugadorId);
        ClipTecnica clip = delJugador(jugadorId, clipId);
        clip.comentar(texto, clock.instant());
        avisos.clipComentado(clip);
        return aRespuestaJugador(clip);
    }

    @Transactional
    public void quitarComentario(UsuarioAutenticado autenticado, int jugadorId, int planId, int clipId) {
        acceso.verificarEscrituraPlan(autenticado, jugadorId);
        quitarComentarioDe(delPlan(jugadorId, planId, clipId));
    }

    @Transactional
    public void quitarComentario(UsuarioAutenticado autenticado, int jugadorId, int clipId) {
        acceso.verificarEscrituraPlan(autenticado, jugadorId);
        quitarComentarioDe(delJugador(jugadorId, clipId));
    }

    private static void quitarComentarioDe(ClipTecnica clip) {
        if (clip.getComentario() == null) {
            throw new RecursoNoEncontradoException("El clip no tiene comentario");
        }
        clip.quitarComentario();
    }

    // Borrado programado (decisión 84): lo llama BorradoProgramadoService cada
    // día. Borra los clips de más de 30 días y después los archivos sin fila.
    public void borrarVencidosYHuerfanos() {
        Instant limite = ZonedDateTime.now(clock).minusDays(DIAS_DE_VIDA).toInstant();
        List<String> vencidos = transaccion.execute(estado -> {
            List<ClipTecnica> viejos = clips.findByCreadoEnBefore(limite);
            List<String> nombres = viejos.stream().map(ClipTecnica::getArchivo).toList();
            clips.deleteAll(viejos);
            return nombres;
        });
        borrarArchivos(vencidos);
        borrarHuerfanos();
    }

    // Borrado de la cuenta del jugador (84): borra sus filas y, al confirmarse la
    // transacción de quien llama, sus archivos.
    public void borrarDelJugador(int jugadorId) {
        List<String> nombres = clips.findByJugadorId(jugadorId).stream().map(ClipTecnica::getArchivo).toList();
        clips.borrarDelJugador(jugadorId);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    borrarArchivos(nombres);
                }
            });
        } else {
            borrarArchivos(nombres);
        }
    }

    private void borrarHuerfanos() {
        if (!Files.isDirectory(carpeta)) {
            return;
        }
        List<String> conFila = transaccion.execute(estado -> clips.findArchivos());
        Instant limite = clock.instant().minus(GRACIA_HUERFANOS);
        try (Stream<Path> archivos = Files.list(carpeta)) {
            for (Path ruta : archivos.filter(Files::isRegularFile).toList()) {
                String nombre = ruta.getFileName().toString();
                String base = nombre.contains(".") ? nombre.substring(0, nombre.indexOf('.')) : nombre;
                if (!conFila.contains(base) && Files.getLastModifiedTime(ruta).toInstant().isBefore(limite)) {
                    borrarSilencioso(ruta);
                }
            }
        } catch (IOException e) {
            log.error("No se pudo revisar la carpeta de clips {}", carpeta, e);
        }
    }

    private void borrarArchivos(List<String> nombres) {
        for (String nombre : nombres) {
            borrarSilencioso(rutaDe(nombre, VIDEO));
            borrarSilencioso(rutaDe(nombre, PORTADA));
        }
    }

    private void borrarSilencioso(Path ruta) {
        try {
            Files.deleteIfExists(ruta);
        } catch (IOException e) {
            log.warn("No se pudo borrar {}", ruta, e);
        }
    }

    Path rutaDe(String nombre, String tipo) {
        return carpeta.resolve(VIDEO.equals(tipo) ? nombre + ".mp4" : nombre + ".jpg");
    }

    // El clip del jugador y del plan; de otro jugador u otro plan, 404.
    private ClipTecnica delPlan(int jugadorId, int planId, int clipId) {
        planService.delJugador(jugadorId, planId);
        return clips.findById(clipId)
                .filter(clip -> clip.getJugador().getId() == jugadorId
                        && clip.getSerie() != null
                        && clip.getSerie().getEjercicioDia().getDia().getSemana().getPlan().getId() == planId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Clip no encontrado"));
    }

    // El clip del jugador, tenga o no serie; de otro jugador, 404.
    private ClipTecnica delJugador(int jugadorId, int clipId) {
        return clips.findById(clipId)
                .filter(clip -> clip.getJugador().getId() == jugadorId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Clip no encontrado"));
    }

    private static PlanAsignadoSerie serie(PlanAsignado plan, int serieId) {
        return plan.getSemanas().stream()
                .flatMap(semana -> semana.getDias().stream())
                .flatMap(dia -> dia.getEjercicios().stream())
                .flatMap(ejercicio -> ejercicio.getSeries().stream())
                .filter(serie -> serie.getId() == serieId)
                .findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("Serie no encontrada en el plan"));
    }

    private static String textoSerie(PlanAsignadoSerie serie) {
        return textoSerie(serie.getTipoCarga(), serie.getRepeticiones(), serie.getRepeticionesParte2(),
                serie.getSegundos(), serie.isAlMaximo(), serie.getPorcentajeRm(), serie.getKilos());
    }

    // Descripción de la serie que guarda el clip (V35): volumen y, si hay carga,
    // " · " + carga. Es el mismo formato que usa el relleno de V35 en SQL.
    public static String textoSerie(
            TipoCarga tipoCarga, Integer repeticiones, Integer repeticionesParte2, Integer segundos,
            boolean alMaximo, Double porcentajeRm, Double kilos) {

        String volumen;
        if (alMaximo) {
            volumen = "máx. reps";
        } else if (segundos != null) {
            volumen = segundos < 60 ? segundos + " s"
                    : segundos % 60 == 0 ? segundos / 60 + " min"
                    : segundos / 60 + " min " + segundos % 60 + " s";
        } else {
            String reps = (repeticiones == null ? 0 : repeticiones)
                    + (repeticionesParte2 == null ? "" : "+" + repeticionesParte2);
            volumen = reps + ("1".equals(reps) ? " rep" : " reps");
        }
        if (tipoCarga == TipoCarga.KILOS_FIJOS && kilos != null) {
            return volumen + " · " + numero(kilos) + " kg";
        }
        if (tipoCarga == TipoCarga.PORCENTAJE_RM && porcentajeRm != null) {
            return volumen + " · " + numero(porcentajeRm) + " %";
        }
        return volumen;
    }

    // Hasta 2 decimales, sin ceros finales y con coma decimal.
    private static String numero(double valor) {
        return BigDecimal.valueOf(valor).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
                .toPlainString().replace('.', ',');
    }

    private ClipJugadorResponse aRespuestaJugador(ClipTecnica clip) {
        return new ClipJugadorResponse(
                clip.getId(),
                clip.getEjercicio().getId(),
                clip.getEjercicio().getNombre(),
                clip.getFecha(),
                clip.getSerieTexto(),
                clip.getComentario(),
                clip.getCreadoEn(),
                clip.getCreadoEn().plus(Duration.ofDays(DIAS_DE_VIDA)).atZone(clock.getZone()).toLocalDate());
    }

    private static ClipTecnicaResponse aRespuesta(ClipTecnica clip) {
        return new ClipTecnicaResponse(
                clip.getId(),
                clip.getSerie().getId(),
                clip.getDuracionSegundos(),
                clip.getTamanoBytes(),
                clip.getCreadoEn(),
                clip.getComentario(),
                clip.getComentadoEn());
    }
}
