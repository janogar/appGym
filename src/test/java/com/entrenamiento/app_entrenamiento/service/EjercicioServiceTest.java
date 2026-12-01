package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import com.entrenamiento.app_entrenamiento.dto.CrearEjercicioRequest;
import com.entrenamiento.app_entrenamiento.dto.EjercicioResponse;
import com.entrenamiento.app_entrenamiento.dto.EjercicioSimilarResponse;
import com.entrenamiento.app_entrenamiento.dto.GrupoDuplicadosResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EjercicioServiceTest {

    @Mock
    private EjercicioRepository ejercicioRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private AuditoriaService auditoriaService;

    @InjectMocks
    private EjercicioService service;

    private final UsuarioAutenticado entrenador = new UsuarioAutenticado(1, Rol.ENTRENADOR);
    private final UsuarioAutenticado otroEntrenador = new UsuarioAutenticado(2, Rol.ENTRENADOR);
    private final UsuarioAutenticado admin = new UsuarioAutenticado(99, Rol.ADMIN);
    private final UsuarioAutenticado jugador = new UsuarioAutenticado(10, Rol.JUGADOR);

    @BeforeEach
    void preparar() {
        when(ejercicioRepository.save(any(Ejercicio.class))).thenAnswer(i -> i.getArgument(0));
        when(usuarioRepository.getReferenceById(anyInt())).thenAnswer(i -> usuario(i.getArgument(0)));
    }

    private static Usuario usuario(int id) {
        Usuario usuario = mock(Usuario.class);
        when(usuario.getId()).thenReturn(id);
        return usuario;
    }

    // Ejercicio 5 creado por el entrenador 1 (o sin creador si creador es null).
    private Ejercicio guardado(Integer creador) {
        Ejercicio ejercicio = creador == null
                ? new Ejercicio("Remo", "P")
                : new Ejercicio("Remo", "P", usuario(creador));
        Ejercicio conId = org.mockito.Mockito.spy(ejercicio);
        when(conId.getId()).thenReturn(5);
        when(ejercicioRepository.findById(5)).thenReturn(Optional.of(conId));
        return conId;
    }

    // ---------- listar / obtener ----------

    @Test
    void listarMapeaLosActivos() {
        Ejercicio sentadilla = new Ejercicio(1, "Sentadilla", "P");
        sentadilla.setFoto("foto.jpg");
        sentadilla.setVideo("https://www.youtube.com/watch?v=dQw4w9WgXcQ");
        when(ejercicioRepository.findByActivoTrue()).thenReturn(List.of(sentadilla, new Ejercicio(2, "Saltos", "PLIO")));

        assertThat(service.listar(false)).containsExactly(
                new EjercicioResponse(1, "Sentadilla", "P", true, null, "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                        null, null, null, null, null),
                new EjercicioResponse(2, "Saltos", "PLIO", true, null, null, null, null, null, null, null));
        verify(ejercicioRepository, never()).findAll();
    }

    @Test
    void listarConInactivosMapeaTodos() {
        Ejercicio desactivado = new Ejercicio(2, "Saltos", "PLIO");
        desactivado.setActivo(false);
        when(ejercicioRepository.findAll()).thenReturn(List.of(new Ejercicio(1, "Sentadilla", "P"), desactivado));

        assertThat(service.listar(true)).containsExactly(
                new EjercicioResponse(1, "Sentadilla", "P", true, null, null, null, null, null, null, null),
                new EjercicioResponse(2, "Saltos", "PLIO", false, null, null, null, null, null, null, null));
    }

    @Test
    void obtenerDevuelveElEjercicio() {
        when(ejercicioRepository.findById(5)).thenReturn(Optional.of(new Ejercicio(5, "Peso muerto", "P")));

        assertThat(service.obtener(5))
                .isEqualTo(new EjercicioResponse(5, "Peso muerto", "P", true, null, null, null, null, null, null, null));
    }

    @Test
    void obtenerInexistenteLanzaNoEncontrado() {
        when(ejercicioRepository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.obtener(99))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    // ---------- crear ----------

    @Test
    void crearGuardaElEjercicioConNombreYTipoSinEspacios() {
        EjercicioResponse respuesta = service.crear(entrenador,
                new CrearEjercicioRequest("  Sentadilla  ", " P ", null));

        ArgumentCaptor<Ejercicio> guardado = ArgumentCaptor.forClass(Ejercicio.class);
        verify(ejercicioRepository).save(guardado.capture());
        assertThat(guardado.getValue().getNombre()).isEqualTo("Sentadilla");
        assertThat(guardado.getValue().getTipo()).isEqualTo("P");
        assertThat(guardado.getValue().getVideo()).isNull();
        assertThat(respuesta.nombre()).isEqualTo("Sentadilla");
        assertThat(respuesta.tipo()).isEqualTo("P");
        assertThat(respuesta.activo()).isTrue();
        assertThat(respuesta.creadoPorId()).isEqualTo(1);
        assertThat(respuesta.video()).isNull();
    }

    @Test
    void elAdminTambienCreaYQuedaComoCreador() {
        assertThat(service.crear(admin, new CrearEjercicioRequest("Remo", "P", null)).creadoPorId()).isEqualTo(99);
    }

    @Test
    void crearSinNombreLanzaDatosInvalidos() {
        assertThatThrownBy(() -> service.crear(entrenador, new CrearEjercicioRequest(null, "P", null)))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.crear(entrenador, new CrearEjercicioRequest("   ", "P", null)))
                .isInstanceOf(DatosInvalidosException.class);
        verify(ejercicioRepository, never()).save(any());
    }

    @Test
    void crearSinTipoLanzaDatosInvalidos() {
        assertThatThrownBy(() -> service.crear(entrenador, new CrearEjercicioRequest("Sentadilla", null, null)))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.crear(entrenador, new CrearEjercicioRequest("Sentadilla", " ", null)))
                .isInstanceOf(DatosInvalidosException.class);
        verify(ejercicioRepository, never()).save(any());
    }

    @Test
    void crearConNombreRepetidoLanzaConflicto() {
        when(ejercicioRepository.findAll()).thenReturn(List.of(new Ejercicio(1, "Sentadilla", "P")));

        assertThatThrownBy(() -> service.crear(entrenador, new CrearEjercicioRequest(" sentadilla ", "P", null)))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("Ya existe un ejercicio con ese nombre: Sentadilla.");
        verify(ejercicioRepository, never()).save(any());
    }

    // El nombre es único después de normalizarlo (T82), también contra un
    // ejercicio desactivado; lo que solo se parece no bloquea.
    @Test
    void crearConElMismoNombreEscritoDeOtraFormaLanzaConflicto() {
        Ejercicio desactivado = new Ejercicio(2, "ABDOMINALES CON DISCO", "WU");
        desactivado.setActivo(false);
        when(ejercicioRepository.findAll()).thenReturn(List.of(new Ejercicio(1, "ARRANQUE DE FUERZA", "P"), desactivado));

        for (String nombre : List.of("ARRANQUE DE FZA", "Arranque fza", "arranque  de  fuerza.")) {
            assertThatThrownBy(() -> service.crear(entrenador, new CrearEjercicioRequest(nombre, "P", null)))
                    .as(nombre)
                    .isInstanceOf(ConflictoException.class)
                    .hasMessage("Ya existe un ejercicio con ese nombre: ARRANQUE DE FUERZA.");
        }
        assertThatThrownBy(() -> service.crear(entrenador, new CrearEjercicioRequest("ABD C/DISCO", "WU", null)))
                .hasMessage("Ya existe un ejercicio con ese nombre: ABDOMINALES CON DISCO.");
        verify(ejercicioRepository, never()).save(any());

        assertThat(service.crear(entrenador, new CrearEjercicioRequest("ATRANQUE DE FUERZA", "P", null)).nombre())
                .isEqualTo("ATRANQUE DE FUERZA");
    }

    @Test
    void crearComoJugadorLanzaAccesoDenegado() {
        assertThatThrownBy(() -> service.crear(jugador, new CrearEjercicioRequest("Sentadilla", "P", null)))
                .isInstanceOf(AccesoDenegadoException.class);
        verify(ejercicioRepository, never()).save(any());
    }

    // ---------- editar ----------

    @Test
    void elCreadorEditaNombreYTipoSinEspacios() {
        Ejercicio ejercicio = guardado(1);

        EjercicioResponse respuesta = service.editar(entrenador, 5,
                new CrearEjercicioRequest(" Remo bajo ", " PLIO ", null));

        assertThat(ejercicio.getNombre()).isEqualTo("Remo bajo");
        assertThat(ejercicio.getTipo()).isEqualTo("PLIO");
        assertThat(respuesta.nombre()).isEqualTo("Remo bajo");
    }

    @Test
    void elAdminEditaUnoAjenoOSinCreador() {
        guardado(1);
        assertThat(service.editar(admin, 5, new CrearEjercicioRequest("Remo A", "P", null)).nombre()).isEqualTo("Remo A");
        guardado(null);
        assertThat(service.editar(admin, 5, new CrearEjercicioRequest("Remo B", "P", null)).nombre()).isEqualTo("Remo B");
    }

    @Test
    void otroEntrenadorUnJugadorOUnEntrenadorSobreUnoSinCreadorNoEditan() {
        Ejercicio ejercicio = guardado(1);
        for (UsuarioAutenticado usuario : List.of(otroEntrenador, jugador)) {
            assertThatThrownBy(() -> service.editar(usuario, 5, new CrearEjercicioRequest("Otro", "P", null)))
                    .isInstanceOf(AccesoDenegadoException.class);
        }
        assertThat(ejercicio.getNombre()).isEqualTo("Remo");

        guardado(null);
        assertThatThrownBy(() -> service.editar(entrenador, 5, new CrearEjercicioRequest("Otro", "P", null)))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void editarConNombreDeOtroDatosInvalidosOInexistenteFalla() {
        Ejercicio ejercicio = guardado(1);
        when(ejercicioRepository.findAll()).thenReturn(List.of(ejercicio, new Ejercicio(1, "Sentadilla", "P")));

        assertThatThrownBy(() -> service.editar(entrenador, 5, new CrearEjercicioRequest("Sentadillas", "P", null)))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("Ya existe un ejercicio con ese nombre: Sentadilla.");
        assertThatThrownBy(() -> service.editar(entrenador, 5, new CrearEjercicioRequest(" ", "P", null)))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.editar(entrenador, 6, new CrearEjercicioRequest("Remo", "P", null)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThat(ejercicio.getNombre()).isEqualTo("Remo");
    }

    // Uno que ya coincidía con otro al normalizar (de antes de T82) se sigue
    // editando si su nombre normalizado no cambia; queda para unificar.
    @Test
    void editarSinCambiarElNombreNormalizadoPasaAunqueYaCoincidiera() {
        Ejercicio ejercicio = guardado(1);
        when(ejercicioRepository.findAll()).thenReturn(List.of(ejercicio, new Ejercicio(1, "REMOS", "P")));

        assertThat(service.editar(entrenador, 5, new CrearEjercicioRequest("remo", "WU", null)).tipo()).isEqualTo("WU");
        assertThat(ejercicio.getNombre()).isEqualTo("remo");
    }

    // ---------- videos de YouTube (T87, decisión 129) ----------

    @Test
    void crearYEditarAceptanYNormalizanLinksDeYoutubeConTramo() {
        EjercicioResponse creado = service.crear(entrenador, new CrearEjercicioRequest(
                "Sentadilla", "P", " https://youtu.be/dQw4w9WgXcQ?si=abc&t=1m30s&end=120 "));
        assertThat(creado.video()).isEqualTo("https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=90&end=120");

        assertThat(service.crear(entrenador, new CrearEjercicioRequest(
                "Salto", "PLIO", "http://m.youtube.com/watch?v=dQw4w9WgXcQ&start=0&end=15")).video())
                .isEqualTo("https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=0&end=15");
        assertThat(service.crear(entrenador, new CrearEjercicioRequest(
                "Plancha", "WU", "https://youtube.com/shorts/dQw4w9WgXcQ/")).video())
                .isEqualTo("https://www.youtube.com/watch?v=dQw4w9WgXcQ");
        assertThat(service.crear(entrenador, new CrearEjercicioRequest(
                "Press", "P", "https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ?start=45")).video())
                .isEqualTo("https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=45");

        Ejercicio ejercicio = guardado(1);
        ejercicio.setVideo("https://www.youtube.com/watch?v=dQw4w9WgXcQ");
        EjercicioResponse editado = service.editar(entrenador, 5,
                new CrearEjercicioRequest("Remo", "P", "https://www.youtube.com/embed/AbCdEf_12-3?t=45"));
        assertThat(editado.video()).isEqualTo("https://www.youtube.com/watch?v=AbCdEf_12-3&start=45");

        // Vacío o null borra el video.
        assertThat(service.editar(entrenador, 5, new CrearEjercicioRequest("Remo", "P", "   ")).video()).isNull();
        ejercicio.setVideo("https://www.youtube.com/watch?v=AbCdEf_12-3");
        assertThat(service.editar(entrenador, 5, new CrearEjercicioRequest("Remo", "P", null)).video()).isNull();
    }

    @Test
    void crearOEditarConVideoInvalidoLanzaDatosInvalidos() {
        Ejercicio ejercicio = guardado(1);
        ejercicio.setVideo("https://www.youtube.com/watch?v=dQw4w9WgXcQ");

        for (String invalido : List.of(
                "https://vimeo.com/12345",
                "https://youtube.com.evil.com/watch?v=dQw4w9WgXcQ",
                "javascript:alert(1)",
                "https://www.youtube.com/watch?v=corto",
                "https://www.youtube.com/watch",
                "https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=60&end=60",
                "https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=60&end=30",
                "https://www.youtube.com/watch?v=dQw4w9WgXcQ&end=0",
                "https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=-1",
                "https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=abc",
                "https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=")) {
            assertThatThrownBy(() -> service.crear(entrenador, new CrearEjercicioRequest("X", "P", invalido)))
                    .as(invalido)
                    .isInstanceOf(DatosInvalidosException.class);
            assertThatThrownBy(() -> service.editar(entrenador, 5, new CrearEjercicioRequest("Remo", "P", invalido)))
                    .as(invalido)
                    .isInstanceOf(DatosInvalidosException.class);
        }
        verify(ejercicioRepository, never()).save(any());
        assertThat(ejercicio.getVideo()).isEqualTo("https://www.youtube.com/watch?v=dQw4w9WgXcQ");
    }

    // ---------- similares y duplicados (T82) ----------

    @Test
    void normalizaTildesMayusculasSignosAbreviaturasPluralesYPalabrasDeUnion() {
        assertThat(NombresEjercicio.normalizar("Arranque de FZA")).isEqualTo("ARRANQUE FUERZA");
        assertThat(NombresEjercicio.normalizar("ABD C/DISCO")).isEqualTo("ABDOMINAL DISCO");
        assertThat(NombresEjercicio.normalizar("Abdominales c disco")).isEqualTo("ABDOMINAL DISCO");
        assertThat(NombresEjercicio.normalizar("Saltos al cajón")).isEqualTo("SALTO CAJON");
        assertThat(NombresEjercicio.normalizar("Act. escapular (sentado) c/manc"))
                .isEqualTo("ACTIVACION ESCAPULAR SENTADO MANCUERNA");
        assertThat(NombresEjercicio.normalizar("Flexiones de la cadera")).isEqualTo("FLEXION CADERA");
        assertThat(NombresEjercicio.normalizar("Press")).isEqualTo("PRESS");
        // El "+" une ejercicios: cuenta.
        assertThat(NombresEjercicio.normalizar("TIRON+ARRANQUE")).isEqualTo("TIRON + ARRANQUE");
        assertThat(NombresEjercicio.normalizar("TIRON DE ARRANQUE")).isEqualTo("TIRON ARRANQUE");
    }

    @Test
    void similaresDevuelveLosMasParecidosDelCatalogoActivoConSuPuntaje() {
        when(ejercicioRepository.findByActivoTrue()).thenReturn(List.of(
                new Ejercicio(1, "ARRANQUE DE FUERZA", "P"),
                new Ejercicio(2, "ARRANQUE DE POTENCIA", "P"),
                new Ejercicio(3, "SALTOS AL CAJON", "PLIO")));

        List<EjercicioSimilarResponse> similares = service.similares("arranque fza");

        assertThat(similares).extracting(EjercicioSimilarResponse::nombre)
                .containsExactly("ARRANQUE DE FUERZA", "ARRANQUE DE POTENCIA");
        assertThat(similares.get(0)).isEqualTo(new EjercicioSimilarResponse(1, "ARRANQUE DE FUERZA", "P", 100));
        assertThat(similares.get(1).puntaje()).isBetween(EjercicioService.SIMILAR, 99);

        List<EjercicioSimilarResponse> conError = service.similares("Atranque de fza");
        assertThat(conError).extracting(EjercicioSimilarResponse::nombre).containsExactly("ARRANQUE DE FUERZA");
        assertThat(conError.get(0).puntaje()).isBetween(90, 99);
        assertThat(service.similares(" ")).isEmpty();
        assertThat(service.similares(null)).isEmpty();
    }

    @Test
    void similaresDevuelveHastaCinco() {
        when(ejercicioRepository.findByActivoTrue()).thenReturn(java.util.stream.IntStream.range(0, 8)
                .mapToObj(i -> new Ejercicio(i, "REMO " + i, "P"))
                .toList());

        assertThat(service.similares("REMO")).hasSize(5);
    }

    @Test
    void duplicadosAgrupaLosParecidosDelCatalogoActivo() {
        when(ejercicioRepository.findByActivoTrue()).thenReturn(List.of(
                new Ejercicio(1, "ARRANQUE DE FUERZA", "P"),
                new Ejercicio(2, "ARRANQUE FZA", "P"),
                new Ejercicio(3, "ATRANQUE DE FUERZA", "P"),
                new Ejercicio(4, "SALTOS AL CAJON", "PLIO"),
                new Ejercicio(5, "ALTOS AL CAJON", "PLIO"),
                new Ejercicio(6, "PESO MUERTO", "P")));

        List<GrupoDuplicadosResponse> grupos = service.duplicados(admin);

        assertThat(grupos).hasSize(2);
        assertThat(grupos.get(0).puntaje()).isEqualTo(100);
        assertThat(grupos.get(0).ejercicios()).extracting(EjercicioResponse::nombre)
                .containsExactly("ARRANQUE DE FUERZA", "ARRANQUE FZA", "ATRANQUE DE FUERZA");
        assertThat(grupos.get(1).ejercicios()).extracting(EjercicioResponse::nombre)
                .containsExactly("ALTOS AL CAJON", "SALTOS AL CAJON");
        assertThat(grupos.get(1).puntaje()).isBetween(EjercicioService.DUPLICADO, 99);
    }

    @Test
    void soloElAdminVeLosDuplicados() {
        for (UsuarioAutenticado usuario : List.of(entrenador, jugador)) {
            assertThatThrownBy(() -> service.duplicados(usuario)).isInstanceOf(AccesoDenegadoException.class);
        }
    }

    // ---------- borrar ----------

    @Test
    void elCreadorBorraUnoSinUsoYQuedaEnLaAuditoria() {
        Ejercicio ejercicio = guardado(1);

        service.borrar(entrenador, 5);

        verify(ejercicioRepository).delete(ejercicio);
        verify(auditoriaService).registrar(TipoEventoAuditoria.BORRADO_EJERCICIO, 1, 1, "Ejercicio 5 (Remo)");
    }

    @Test
    void elAdminBorraUnoSinCreador() {
        Ejercicio ejercicio = guardado(null);

        service.borrar(admin, 5);

        verify(ejercicioRepository).delete(ejercicio);
        verify(auditoriaService).registrar(TipoEventoAuditoria.BORRADO_EJERCICIO, 99, 99, "Ejercicio 5 (Remo)");
    }

    @Test
    void unoUsadoNoSeBorraNiDejaEvento() {
        guardado(1);
        when(ejercicioRepository.estaUsado(5)).thenReturn(true);

        assertThatThrownBy(() -> service.borrar(admin, 5)).isInstanceOf(ConflictoException.class);

        verify(ejercicioRepository, never()).delete(any(Ejercicio.class));
        verifyNoInteractions(auditoriaService);
    }

    @Test
    void otroEntrenadorOUnJugadorNoBorran() {
        guardado(1);
        for (UsuarioAutenticado usuario : List.of(otroEntrenador, jugador)) {
            assertThatThrownBy(() -> service.borrar(usuario, 5)).isInstanceOf(AccesoDenegadoException.class);
        }
        verify(ejercicioRepository, never()).delete(any(Ejercicio.class));
        verifyNoInteractions(auditoriaService);
    }

    // ---------- desactivar / reactivar ----------

    @Test
    void elAdminDesactivaYReactivaConUnEventoCadaVez() {
        Ejercicio ejercicio = guardado(1);

        assertThat(service.desactivar(admin, 5).activo()).isFalse();
        assertThat(ejercicio.isActivo()).isFalse();
        verify(auditoriaService).registrar(TipoEventoAuditoria.DESACTIVACION_EJERCICIO, 99, 99, "Ejercicio 5 (Remo)");

        assertThat(service.reactivar(admin, 5).activo()).isTrue();
        verify(auditoriaService).registrar(TipoEventoAuditoria.REACTIVACION_EJERCICIO, 99, 99, "Ejercicio 5 (Remo)");
    }

    @Test
    void repetirLaMismaAccionNoDejaEvento() {
        Ejercicio ejercicio = guardado(1);

        assertThat(service.reactivar(admin, 5).activo()).isTrue();
        ejercicio.setActivo(false);
        assertThat(service.desactivar(admin, 5).activo()).isFalse();

        verifyNoInteractions(auditoriaService);
    }

    @Test
    void soloElAdminDesactivaOReactiva() {
        Ejercicio ejercicio = guardado(1);
        for (UsuarioAutenticado usuario : List.of(entrenador, otroEntrenador, jugador)) {
            assertThatThrownBy(() -> service.desactivar(usuario, 5)).isInstanceOf(AccesoDenegadoException.class);
            assertThatThrownBy(() -> service.reactivar(usuario, 5)).isInstanceOf(AccesoDenegadoException.class);
        }
        assertThat(ejercicio.isActivo()).isTrue();
        verifyNoInteractions(auditoriaService);
    }

    @Test
    void elDetalleSeCortaALos255Caracteres() {
        Ejercicio largo = new Ejercicio(7, "x".repeat(300), "P");

        assertThat(EjercicioService.detalle(largo)).hasSize(255).startsWith("Ejercicio 7 (xxx");
    }

    // ---------- RM base y RM estimado (decisión 137) ----------

    @Test
    void crearYEditarConfiguraYLimpiaRmBaseYEstimado() {
        Ejercicio arranque = new Ejercicio(1, "Arranque", "P");
        Ejercicio sentadilla = new Ejercicio(2, "Sentadilla", "P");
        when(ejercicioRepository.findById(1)).thenReturn(Optional.of(arranque));
        when(ejercicioRepository.findById(2)).thenReturn(Optional.of(sentadilla));

        EjercicioResponse creado = service.crear(entrenador, new CrearEjercicioRequest(
                "Tirón", "P", null, 1, 2, 80.0));
        assertThat(creado.rmBaseId()).isEqualTo(1);
        assertThat(creado.rmBaseNombre()).isEqualTo("Arranque");
        assertThat(creado.rmEstimadoDeId()).isEqualTo(2);
        assertThat(creado.rmEstimadoDeNombre()).isEqualTo("Sentadilla");
        assertThat(creado.rmEstimadoPorcentaje()).isEqualTo(80.0);

        Ejercicio propio = guardado(1);
        propio.setRmBase(arranque);
        propio.setRmEstimadoDe(sentadilla);
        propio.setRmEstimadoPorcentaje(80.0);

        EjercicioResponse limpiado = service.editar(entrenador, 5, new CrearEjercicioRequest("Remo", "P", null));
        assertThat(limpiado.rmBaseId()).isNull();
        assertThat(limpiado.rmBaseNombre()).isNull();
        assertThat(limpiado.rmEstimadoDeId()).isNull();
        assertThat(limpiado.rmEstimadoDeNombre()).isNull();
        assertThat(limpiado.rmEstimadoPorcentaje()).isNull();
    }

    @Test
    void rmBaseOEstimadoValidaAutoReferenciaParIncompletoPorcentajeInexistenteYDesactivado() {
        guardado(1);
        Ejercicio inactivo = new Ejercicio(8, "Viejo", "P");
        inactivo.setActivo(false);
        when(ejercicioRepository.findById(8)).thenReturn(Optional.of(inactivo));
        when(ejercicioRepository.findById(999)).thenReturn(Optional.empty());

        // Auto-referencia (400)
        assertThatThrownBy(() -> service.editar(entrenador, 5, new CrearEjercicioRequest("Remo", "P", null, 5, null, null)))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.editar(entrenador, 5, new CrearEjercicioRequest("Remo", "P", null, null, 5, 80.0)))
                .isInstanceOf(DatosInvalidosException.class);

        // Par incompleto y porcentaje fuera de (0, 200] (400)
        assertThatThrownBy(() -> service.crear(entrenador, new CrearEjercicioRequest("X", "P", null, null, 1, null)))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.crear(entrenador, new CrearEjercicioRequest("X", "P", null, null, null, 80.0)))
                .isInstanceOf(DatosInvalidosException.class);
        for (double invalido : new double[] { 0.0, -5.0, 200.5, Double.NaN, Double.POSITIVE_INFINITY }) {
            assertThatThrownBy(() -> service.crear(entrenador,
                    new CrearEjercicioRequest("X", "P", null, null, 1, invalido)))
                    .isInstanceOf(DatosInvalidosException.class);
        }

        // Inexistente (404)
        assertThatThrownBy(() -> service.crear(entrenador, new CrearEjercicioRequest("X", "P", null, 999, null, null)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> service.crear(entrenador, new CrearEjercicioRequest("X", "P", null, null, 999, 80.0)))
                .isInstanceOf(RecursoNoEncontradoException.class);

        // Desactivado (409)
        assertThatThrownBy(() -> service.crear(entrenador, new CrearEjercicioRequest("X", "P", null, 8, null, null)))
                .isInstanceOf(ConflictoException.class);
        assertThatThrownBy(() -> service.crear(entrenador, new CrearEjercicioRequest("X", "P", null, null, 8, 80.0)))
                .isInstanceOf(ConflictoException.class);

        // En PUT, conservar el mismo id desactivado que ya tenía guardado está permitido.
        Ejercicio conDesactivados = guardado(1);
        conDesactivados.setRmBase(inactivo);
        conDesactivados.setRmEstimadoDe(inactivo);
        conDesactivados.setRmEstimadoPorcentaje(75.0);
        EjercicioResponse conservado = service.editar(entrenador, 5,
                new CrearEjercicioRequest("Remo", "P", null, 8, 8, 75.0));
        assertThat(conservado.rmBaseId()).isEqualTo(8);
        assertThat(conservado.rmEstimadoDeId()).isEqualTo(8);
    }
}
