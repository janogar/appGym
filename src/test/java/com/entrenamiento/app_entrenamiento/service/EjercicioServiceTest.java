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
        when(ejercicioRepository.existsByNombreIgnoreCase(anyString())).thenReturn(false);
        when(ejercicioRepository.existsByNombreIgnoreCaseAndIdNot(anyString(), anyInt())).thenReturn(false);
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
        sentadilla.setVideo("https://video");
        when(ejercicioRepository.findByActivoTrue()).thenReturn(List.of(sentadilla, new Ejercicio(2, "Saltos", "PLIO")));

        assertThat(service.listar(false)).containsExactly(
                new EjercicioResponse(1, "Sentadilla", "P", true, null),
                new EjercicioResponse(2, "Saltos", "PLIO", true, null));
        verify(ejercicioRepository, never()).findAll();
    }

    @Test
    void listarConInactivosMapeaTodos() {
        Ejercicio desactivado = new Ejercicio(2, "Saltos", "PLIO");
        desactivado.setActivo(false);
        when(ejercicioRepository.findAll()).thenReturn(List.of(new Ejercicio(1, "Sentadilla", "P"), desactivado));

        assertThat(service.listar(true)).containsExactly(
                new EjercicioResponse(1, "Sentadilla", "P", true, null),
                new EjercicioResponse(2, "Saltos", "PLIO", false, null));
    }

    @Test
    void obtenerDevuelveElEjercicio() {
        when(ejercicioRepository.findById(5)).thenReturn(Optional.of(new Ejercicio(5, "Peso muerto", "P")));

        assertThat(service.obtener(5)).isEqualTo(new EjercicioResponse(5, "Peso muerto", "P", true, null));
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
        EjercicioResponse respuesta = service.crear(entrenador, new CrearEjercicioRequest("  Sentadilla  ", " P "));

        ArgumentCaptor<Ejercicio> guardado = ArgumentCaptor.forClass(Ejercicio.class);
        verify(ejercicioRepository).save(guardado.capture());
        assertThat(guardado.getValue().getNombre()).isEqualTo("Sentadilla");
        assertThat(guardado.getValue().getTipo()).isEqualTo("P");
        assertThat(respuesta.nombre()).isEqualTo("Sentadilla");
        assertThat(respuesta.tipo()).isEqualTo("P");
        assertThat(respuesta.activo()).isTrue();
        assertThat(respuesta.creadoPorId()).isEqualTo(1);
    }

    @Test
    void elAdminTambienCreaYQuedaComoCreador() {
        assertThat(service.crear(admin, new CrearEjercicioRequest("Remo", "P")).creadoPorId()).isEqualTo(99);
    }

    @Test
    void crearSinNombreLanzaDatosInvalidos() {
        assertThatThrownBy(() -> service.crear(entrenador, new CrearEjercicioRequest(null, "P")))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.crear(entrenador, new CrearEjercicioRequest("   ", "P")))
                .isInstanceOf(DatosInvalidosException.class);
        verify(ejercicioRepository, never()).save(any());
    }

    @Test
    void crearSinTipoLanzaDatosInvalidos() {
        assertThatThrownBy(() -> service.crear(entrenador, new CrearEjercicioRequest("Sentadilla", null)))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.crear(entrenador, new CrearEjercicioRequest("Sentadilla", " ")))
                .isInstanceOf(DatosInvalidosException.class);
        verify(ejercicioRepository, never()).save(any());
    }

    @Test
    void crearConNombreRepetidoLanzaConflicto() {
        when(ejercicioRepository.existsByNombreIgnoreCase("Sentadilla")).thenReturn(true);

        assertThatThrownBy(() -> service.crear(entrenador, new CrearEjercicioRequest(" Sentadilla ", "P")))
                .isInstanceOf(ConflictoException.class);
        verify(ejercicioRepository, never()).save(any());
    }

    @Test
    void crearComoJugadorLanzaAccesoDenegado() {
        assertThatThrownBy(() -> service.crear(jugador, new CrearEjercicioRequest("Sentadilla", "P")))
                .isInstanceOf(AccesoDenegadoException.class);
        verify(ejercicioRepository, never()).save(any());
    }

    // ---------- editar ----------

    @Test
    void elCreadorEditaNombreYTipoSinEspacios() {
        Ejercicio ejercicio = guardado(1);

        EjercicioResponse respuesta = service.editar(entrenador, 5, new CrearEjercicioRequest(" Remo bajo ", " PLIO "));

        assertThat(ejercicio.getNombre()).isEqualTo("Remo bajo");
        assertThat(ejercicio.getTipo()).isEqualTo("PLIO");
        assertThat(respuesta.nombre()).isEqualTo("Remo bajo");
        verify(ejercicioRepository).existsByNombreIgnoreCaseAndIdNot("Remo bajo", 5);
    }

    @Test
    void elAdminEditaUnoAjenoOSinCreador() {
        guardado(1);
        assertThat(service.editar(admin, 5, new CrearEjercicioRequest("Remo A", "P")).nombre()).isEqualTo("Remo A");
        guardado(null);
        assertThat(service.editar(admin, 5, new CrearEjercicioRequest("Remo B", "P")).nombre()).isEqualTo("Remo B");
    }

    @Test
    void otroEntrenadorUnJugadorOUnEntrenadorSobreUnoSinCreadorNoEditan() {
        Ejercicio ejercicio = guardado(1);
        for (UsuarioAutenticado usuario : List.of(otroEntrenador, jugador)) {
            assertThatThrownBy(() -> service.editar(usuario, 5, new CrearEjercicioRequest("Otro", "P")))
                    .isInstanceOf(AccesoDenegadoException.class);
        }
        assertThat(ejercicio.getNombre()).isEqualTo("Remo");

        guardado(null);
        assertThatThrownBy(() -> service.editar(entrenador, 5, new CrearEjercicioRequest("Otro", "P")))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void editarConNombreDeOtroDatosInvalidosOInexistenteFalla() {
        Ejercicio ejercicio = guardado(1);
        when(ejercicioRepository.existsByNombreIgnoreCaseAndIdNot("Sentadilla", 5)).thenReturn(true);

        assertThatThrownBy(() -> service.editar(entrenador, 5, new CrearEjercicioRequest("Sentadilla", "P")))
                .isInstanceOf(ConflictoException.class);
        assertThatThrownBy(() -> service.editar(entrenador, 5, new CrearEjercicioRequest(" ", "P")))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> service.editar(entrenador, 6, new CrearEjercicioRequest("Remo", "P")))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThat(ejercicio.getNombre()).isEqualTo("Remo");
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
}
