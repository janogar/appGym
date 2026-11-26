package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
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
import org.springframework.test.util.ReflectionTestUtils;

import com.entrenamiento.app_entrenamiento.dto.CodigoInvitacionResponse;
import com.entrenamiento.app_entrenamiento.dto.CodigoInvitacionResponse.Estado;
import com.entrenamiento.app_entrenamiento.model.CodigoInvitacion;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.CodigoInvitacionRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CodigoInvitacionServiceTest {

    private static final int ENTRENADOR_ID = 1;
    private static final int CODIGO_ID = 7;

    @Mock
    private CodigoInvitacionRepository codigos;

    @Mock
    private UsuarioRepository usuarios;

    @InjectMocks
    private CodigoInvitacionService service;

    private final UsuarioAutenticado entrenador = new UsuarioAutenticado(ENTRENADOR_ID, Rol.ENTRENADOR);
    private Usuario entrenadorEntidad;

    @BeforeEach
    void preparar() {
        entrenadorEntidad = new Usuario("Entrenador", "e@test", "hash", Rol.ENTRENADOR, true);
        ReflectionTestUtils.setField(entrenadorEntidad, "id", ENTRENADOR_ID);
        when(usuarios.getReferenceById(ENTRENADOR_ID)).thenReturn(entrenadorEntidad);
        when(codigos.save(any(CodigoInvitacion.class))).thenAnswer(i -> i.getArgument(0));
    }

    // Código creado hace un minuto que vence dentro de `vigencia` desde ahora.
    private CodigoInvitacion codigo(String texto, Duration vigencia) {
        Instant ahora = Instant.now();
        CodigoInvitacion c = new CodigoInvitacion(texto, entrenadorEntidad, ahora.minusSeconds(60), ahora.plus(vigencia));
        ReflectionTestUtils.setField(c, "id", CODIGO_ID);
        return c;
    }

    private CodigoInvitacion pendiente() {
        return codigo("ABCDEFGH23", Duration.ofDays(1));
    }

    private CodigoInvitacion vencido() {
        return codigo("ABCDEFGH23", Duration.ofSeconds(-1));
    }

    private CodigoInvitacion usado() {
        CodigoInvitacion c = pendiente();
        ReflectionTestUtils.setField(c, "usadoEn", Instant.now());
        return c;
    }

    private CodigoInvitacion revocado() {
        CodigoInvitacion c = pendiente();
        c.revocar(Instant.now().minusSeconds(10));
        return c;
    }

    // ---------- generar ----------

    @Test
    void generarExigeRolEntrenador() {
        for (Rol rol : List.of(Rol.JUGADOR, Rol.ADMIN)) {
            assertThatThrownBy(() -> service.generar(new UsuarioAutenticado(ENTRENADOR_ID, rol)))
                    .isInstanceOf(AccesoDenegadoException.class);
        }
        verify(codigos, never()).save(any());
    }

    @Test
    void generarCreaUnCodigoDeDiezCaracteresQueVenceALosSieteDias() {
        CodigoInvitacionResponse r = service.generar(entrenador);

        ArgumentCaptor<CodigoInvitacion> guardado = ArgumentCaptor.forClass(CodigoInvitacion.class);
        verify(codigos).save(guardado.capture());
        CodigoInvitacion c = guardado.getValue();
        assertThat(c.getCodigo()).hasSize(10);
        assertThat(c.getCodigo().chars()).allMatch(ch -> CodigoInvitacionService.ALFABETO.indexOf(ch) >= 0);
        assertThat(c.getEntrenador()).isSameAs(entrenadorEntidad);
        assertThat(Duration.between(c.getCreadoEn(), c.getVenceEn())).isEqualTo(Duration.ofDays(7));
        assertThat(r.codigo()).isEqualTo(c.getCodigo());
        assertThat(r.estado()).isEqualTo(Estado.PENDIENTE);
        assertThat(r.usadoEn()).isNull();
        assertThat(r.usadoPorId()).isNull();
        assertThat(r.revocadoEn()).isNull();
    }

    @Test
    void generarReintentaSiElCodigoYaExiste() {
        when(codigos.existsByCodigo(anyString())).thenReturn(true, true, false);

        service.generar(entrenador);

        verify(codigos, times(3)).existsByCodigo(anyString());
        verify(codigos).save(any());
    }

    // ---------- listar ----------

    @Test
    void listarExigeRolEntrenador() {
        assertThatThrownBy(() -> service.listar(new UsuarioAutenticado(2, Rol.JUGADOR)))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void listarDevuelveLosDelEntrenadorConSuEstado() {
        when(codigos.findByEntrenadorIdOrderByCreadoEnDescIdDesc(ENTRENADOR_ID))
                .thenReturn(List.of(pendiente(), usado(), vencido(), revocado()));

        List<CodigoInvitacionResponse> r = service.listar(entrenador);

        assertThat(r).extracting(CodigoInvitacionResponse::estado)
                .containsExactly(Estado.PENDIENTE, Estado.USADO, Estado.VENCIDO, Estado.REVOCADO);
    }

    // ---------- revocar ----------

    @Test
    void revocarExigeRolEntrenador() {
        assertThatThrownBy(() -> service.revocar(new UsuarioAutenticado(2, Rol.JUGADOR), CODIGO_ID))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void revocarUnoAjenoOInexistenteDa404() {
        when(codigos.findByIdAndEntrenadorId(CODIGO_ID, ENTRENADOR_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.revocar(entrenador, CODIGO_ID))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void revocarUnoPendienteLoRevoca() {
        CodigoInvitacion c = pendiente();
        when(codigos.findByIdAndEntrenadorId(CODIGO_ID, ENTRENADOR_ID)).thenReturn(Optional.of(c));

        CodigoInvitacionResponse r = service.revocar(entrenador, CODIGO_ID);

        assertThat(c.isRevocado()).isTrue();
        assertThat(r.estado()).isEqualTo(Estado.REVOCADO);
        assertThat(r.revocadoEn()).isNotNull();
    }

    @Test
    void revocarUnoUsadoDa409() {
        CodigoInvitacion c = usado();
        when(codigos.findByIdAndEntrenadorId(CODIGO_ID, ENTRENADOR_ID)).thenReturn(Optional.of(c));

        assertThatThrownBy(() -> service.revocar(entrenador, CODIGO_ID))
                .isInstanceOf(ConflictoException.class);
        assertThat(c.isRevocado()).isFalse();
    }

    @Test
    void revocarUnoYaRevocadoOVencidoLoDejaComoEsta() {
        CodigoInvitacion yaRevocado = revocado();
        Instant revocadoEn = yaRevocado.getRevocadoEn();
        when(codigos.findByIdAndEntrenadorId(CODIGO_ID, ENTRENADOR_ID)).thenReturn(Optional.of(yaRevocado));
        assertThat(service.revocar(entrenador, CODIGO_ID).revocadoEn()).isEqualTo(revocadoEn);

        CodigoInvitacion c = vencido();
        when(codigos.findByIdAndEntrenadorId(CODIGO_ID, ENTRENADOR_ID)).thenReturn(Optional.of(c));
        CodigoInvitacionResponse r = service.revocar(entrenador, CODIGO_ID);
        assertThat(c.isRevocado()).isFalse();
        assertThat(r.estado()).isEqualTo(Estado.VENCIDO);
    }

    // ---------- vigente y marcarUsado ----------

    @Test
    void vigenteNormalizaElTextoYDevuelveElCodigo() {
        CodigoInvitacion c = pendiente();
        when(codigos.findByCodigo("ABCDEFGH23")).thenReturn(Optional.of(c));

        assertThat(service.vigente("  abcdefgh23 ")).isSameAs(c);
    }

    @Test
    void vigenteRechazaInexistenteVencidoUsadoYRevocadoConElMismoMensaje() {
        when(codigos.findByCodigo("ABCDEFGH23")).thenReturn(
                Optional.empty(), Optional.of(vencido()), Optional.of(usado()), Optional.of(revocado()));

        for (int i = 0; i < 4; i++) {
            assertThatThrownBy(() -> service.vigente("ABCDEFGH23"))
                    .isInstanceOf(DatosInvalidosException.class)
                    .hasMessage("El código de invitación no es válido.");
        }
    }

    @Test
    void marcarUsadoPasaElJugadorAlRepositorio() {
        Usuario jugador = new Usuario("Ana", "a@b.com", "hash", Rol.JUGADOR, true);
        when(codigos.marcarUsadoSiVigente(eq(CODIGO_ID), eq(jugador), any())).thenReturn(1);

        service.marcarUsado(pendiente(), jugador);

        verify(codigos).marcarUsadoSiVigente(eq(CODIGO_ID), eq(jugador), any());
    }

    @Test
    void marcarUsadoSinFilasActualizadasDa400() {
        when(codigos.marcarUsadoSiVigente(eq(CODIGO_ID), any(), any())).thenReturn(0);

        assertThatThrownBy(() -> service.marcarUsado(pendiente(), new Usuario()))
                .isInstanceOf(DatosInvalidosException.class)
                .hasMessage("El código de invitación no es válido.");
    }
}
