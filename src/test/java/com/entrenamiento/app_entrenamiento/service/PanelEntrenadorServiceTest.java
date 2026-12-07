package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.entrenamiento.app_entrenamiento.dto.PanelEntrenadorResponse;
import com.entrenamiento.app_entrenamiento.model.ComentarioDia;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSemana;
import com.entrenamiento.app_entrenamiento.model.RegistroRM;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.SensacionDia;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.model.ZonaDolor;
import com.entrenamiento.app_entrenamiento.repository.ComentarioDiaRepository;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository.ResumenDiaSemana;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.SensacionDiaRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;

// Panel del entrenador "Hoy / esta semana" (T83, decisión 125), sin base.
@ExtendWith(MockitoExtension.class)
class PanelEntrenadorServiceTest {

    // Miércoles 2 de diciembre de 2026 a las 09:00 en Buenos Aires.
    // Semana ISO: lunes 30/11 a domingo 6/12.
    private static final Clock RELOJ = Clock.fixed(
            Instant.parse("2026-12-02T12:00:00Z"), ZoneId.of("America/Argentina/Buenos_Aires"));
    private static final LocalDate LUNES = LocalDate.of(2026, 11, 30);
    private static final LocalDate HOY = LocalDate.of(2026, 12, 2);
    private static final LocalDate DOMINGO = LocalDate.of(2026, 12, 6);

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private PlanAsignadoRepository planes;

    @Mock
    private RegistroRMRepository registrosRM;

    @Mock
    private ComentarioDiaRepository comentarios;

    @Mock
    private SensacionDiaRepository sensaciones;

    private PanelEntrenadorService service;
    private final UsuarioAutenticado entrenador = new UsuarioAutenticado(1, Rol.ENTRENADOR);

    @BeforeEach
    void preparar() {
        service = new PanelEntrenadorService(usuarios, planes, registrosRM, comentarios, sensaciones, RELOJ);
    }

    @Test
    void rechazaJugadorYAdminSinConsultarRepositorios() {
        assertThatThrownBy(() -> service.panel(new UsuarioAutenticado(10, Rol.JUGADOR)))
                .isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> service.panel(new UsuarioAutenticado(2, Rol.ADMIN)))
                .isInstanceOf(AccesoDenegadoException.class);
        verifyNoInteractions(usuarios, planes, registrosRM, comentarios, sensaciones);
    }

    @Test
    void sinJugadoresActivosNoConsultaLosDemasRepositorios() {
        when(usuarios.findByRolAndEntrenadorIdAndActivoTrueOrderByNombreAscApellidoAscIdAsc(Rol.JUGADOR, 1))
                .thenReturn(List.of());

        PanelEntrenadorResponse respuesta = service.panel(entrenador);

        assertThat(respuesta.hoy()).isEqualTo(HOY);
        assertThat(respuesta.inicioSemana()).isEqualTo(LUNES);
        assertThat(respuesta.finSemana()).isEqualTo(DOMINGO);
        assertThat(respuesta.jugadores()).isEmpty();
        verifyNoInteractions(planes, registrosRM, comentarios, sensaciones);
    }

    @Test
    void calculaHoySemanaUmbralDelSetentaPorCientoRmYComentarios() {
        Usuario ana = jugador(10, "Ana", "Pérez");
        Usuario bruno = jugador(11, "Bruno", null);
        Usuario carla = jugador(12, "Carla", "López");

        when(usuarios.findByRolAndEntrenadorIdAndActivoTrueOrderByNombreAscApellidoAscIdAsc(Rol.JUGADOR, 1))
                .thenReturn(List.of(ana, bruno, carla));

        PlanAsignado planAna = plan(100, ana, "Fuerza");
        PlanAsignado planBruno = plan(101, bruno, "Hipertrofia");
        when(planes.findActivosPorJugadores(List.of(10, 11, 12))).thenReturn(List.of(planAna, planBruno));

        // Ana: lunes 4/5 y hoy 3/5 -> 7/10 = 70.0 % exacto (NO bajo), entrenó hoy.
        // Bruno: lunes 2/5 y hoy 0/1 -> 2/6 = 33.33 % (bajo), tiene día hoy y NO entrenó.
        // Carla: sin plan activo -> 0/0 = null (NO bajo).
        when(planes.resumenDiasSemana(List.of(10, 11, 12), LUNES, HOY)).thenReturn(List.of(
                new ResumenDiaSemana(10, 1001, LUNES, 5, 4),
                new ResumenDiaSemana(10, 1002, HOY, 5, 3),
                new ResumenDiaSemana(11, 1003, LUNES, 5, 2),
                new ResumenDiaSemana(11, 1004, HOY, 1, 0)));

        Ejercicio sentadilla = new Ejercicio("Sentadilla", "P");
        ReflectionTestUtils.setField(sentadilla, "id", 50);
        RegistroRM rm = new RegistroRM(sentadilla, 120.0, HOY);
        ReflectionTestUtils.setField(rm, "id", 300);
        rm.setJugador(carla);
        when(registrosRM.findDeJugadoresEnRango(List.of(10, 11, 12), LUNES, HOY)).thenReturn(List.of(rm));

        PlanAsignadoDia diaAna = planAna.agregarSemana(1).agregarDia(1, "Pierna", LUNES);
        ReflectionTestUtils.setField(diaAna, "id", 1001);
        ComentarioDia comentarioAna = new ComentarioDia(diaAna, "Todo bien", Instant.parse("2026-11-30T20:00:00Z"));
        ReflectionTestUtils.setField(comentarioAna, "id", 500);
        when(comentarios.findSinLeerDeJugadores(List.of(10, 11, 12))).thenReturn(List.of(comentarioAna));

        PanelEntrenadorResponse respuesta = service.panel(entrenador);

        assertThat(respuesta.jugadores()).hasSize(3);

        PanelEntrenadorResponse.Jugador rAna = respuesta.jugadores().get(0);
        assertThat(rAna.id()).isEqualTo(10);
        assertThat(rAna.planActivoId()).isEqualTo(100);
        assertThat(rAna.tieneDiaHoy()).isTrue();
        assertThat(rAna.entrenoHoy()).isTrue();
        assertThat(rAna.diasPlanificadosSemana()).isEqualTo(2);
        assertThat(rAna.diasEntrenadosSemana()).isEqualTo(2);
        assertThat(rAna.seriesPlanificadasSemana()).isEqualTo(10);
        assertThat(rAna.seriesHechasSemana()).isEqualTo(7);
        assertThat(rAna.cumplimientoSemana()).isEqualTo(70.0);
        assertThat(rAna.cumplimientoBajo()).isFalse();
        assertThat(rAna.comentariosSinLeer()).hasSize(1);
        assertThat(rAna.comentariosSinLeer().get(0).nombreDia()).isEqualTo("Pierna");

        PanelEntrenadorResponse.Jugador rBruno = respuesta.jugadores().get(1);
        assertThat(rBruno.tieneDiaHoy()).isTrue();
        assertThat(rBruno.entrenoHoy()).isFalse();
        assertThat(rBruno.diasPlanificadosSemana()).isEqualTo(2);
        assertThat(rBruno.diasEntrenadosSemana()).isEqualTo(1);
        assertThat(rBruno.cumplimientoBajo()).isTrue();

        PanelEntrenadorResponse.Jugador rCarla = respuesta.jugadores().get(2);
        assertThat(rCarla.planActivoId()).isNull();
        assertThat(rCarla.tieneDiaHoy()).isFalse();
        assertThat(rCarla.entrenoHoy()).isFalse();
        assertThat(rCarla.cumplimientoSemana()).isNull();
        assertThat(rCarla.cumplimientoBajo()).isFalse();
        assertThat(rCarla.rmNuevos()).hasSize(1);
        assertThat(rCarla.rmNuevos().get(0).peso()).isEqualTo(120.0);
    }

    @Test
    void mapeaLosDiasConDolorAltoDeLaSemanaPorJugador() {
        Usuario ana = jugador(10, "Ana", "Pérez");
        Usuario bruno = jugador(11, "Bruno", null);
        when(usuarios.findByRolAndEntrenadorIdAndActivoTrueOrderByNombreAscApellidoAscIdAsc(Rol.JUGADOR, 1))
                .thenReturn(List.of(ana, bruno));

        PlanAsignado planAna = plan(100, ana, "Fuerza");
        PlanAsignadoDia dia = planAna.agregarSemana(1).agregarDia(1, "Pierna", HOY);
        ReflectionTestUtils.setField(dia, "id", 1002);
        SensacionDia sensacion = new SensacionDia(
                dia, 3, 8, 4, List.of(ZonaDolor.RODILLA, ZonaDolor.ESPALDA_ALTA), Instant.parse("2026-12-02T20:00:00Z"));
        ReflectionTestUtils.setField(sensacion, "id", 77);
        when(sensaciones.findDolorAltoSinLeerDeJugadores(List.of(10, 11), LUNES, DOMINGO))
                .thenReturn(List.of(sensacion));

        PanelEntrenadorResponse respuesta = service.panel(entrenador);

        PanelEntrenadorResponse.Jugador rAna = respuesta.jugadores().get(0);
        assertThat(rAna.dolorAlto()).hasSize(1);
        PanelEntrenadorResponse.DolorAlto dolor = rAna.dolorAlto().get(0);
        assertThat(dolor.id()).isEqualTo(77);
        assertThat(dolor.planId()).isEqualTo(100);
        assertThat(dolor.diaId()).isEqualTo(1002);
        assertThat(dolor.fechaDia()).isEqualTo(HOY);
        assertThat(dolor.nombreDia()).isEqualTo("Pierna");
        assertThat(dolor.dolor()).isEqualTo(4);
        assertThat(dolor.zonas()).containsExactly(ZonaDolor.ESPALDA_ALTA, ZonaDolor.RODILLA);
        assertThat(respuesta.jugadores().get(1).dolorAlto()).isEmpty();
    }

    private static Usuario jugador(int id, String nombre, String apellido) {
        Usuario u = new Usuario(nombre, nombre.toLowerCase() + "@test", "hash", Rol.JUGADOR, true);
        u.setApellido(apellido);
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    private static PlanAsignado plan(int id, Usuario jugador, String nombre) {
        PlanAsignado p = new PlanAsignado();
        ReflectionTestUtils.setField(p, "id", id);
        ReflectionTestUtils.setField(p, "jugador", jugador);
        ReflectionTestUtils.setField(p, "nombre", nombre);
        ReflectionTestUtils.setField(p, "activo", true);
        return p;
    }
}
