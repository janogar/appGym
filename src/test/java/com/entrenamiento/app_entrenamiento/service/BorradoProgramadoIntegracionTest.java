package com.entrenamiento.app_entrenamiento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;

import com.entrenamiento.app_entrenamiento.model.CodigoInvitacion;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.EventoAuditoria;
import com.entrenamiento.app_entrenamiento.model.RefreshToken;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.AvisoRepository;
import com.entrenamiento.app_entrenamiento.repository.CodigoInvitacionRepository;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.EventoAuditoriaRepository;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository;
import com.entrenamiento.app_entrenamiento.repository.PlantillaRepository;
import com.entrenamiento.app_entrenamiento.repository.RefreshTokenRepository;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoCircuitoRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSeriePlanRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManager;

// Borrado programado y retención (decisión 84) contra PostgreSQL, con un Clock
// fijo: un jugador y un entrenador desactivados hace más de un año se borran
// con sus datos; uno de menos de un año, uno sin fecha y un entrenador con
// jugadores no se tocan; la auditoría queda anonimizada y se purgan los
// eventos de más de 2 años.
class BorradoProgramadoIntegracionTest extends ApiTest {

    private static final java.util.concurrent.atomic.AtomicInteger SECUENCIA =
            new java.util.concurrent.atomic.AtomicInteger();

    @Autowired UsuarioRepository usuarios;
    @Autowired PlanAsignadoRepository planes;
    @Autowired ResultadoSeriePlanRepository resultados;
    @Autowired ResultadoCircuitoRepository resultadosCircuito;
    @Autowired RegistroRMRepository registrosRM;
    @Autowired RefreshTokenRepository refreshTokens;
    @Autowired CodigoInvitacionRepository codigos;
    @Autowired PlantillaRepository plantillas;
    @Autowired EjercicioRepository ejercicios;
    @Autowired EventoAuditoriaRepository eventos;
    @Autowired AvisoRepository avisos;
    @Autowired AuditoriaService auditoriaService;
    @Autowired ClipTecnicaService clipTecnicaService;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;
    @Autowired Clock relojDeLaApp;

    private Instant ahora;
    private BorradoProgramadoService service;

    private Usuario admin;
    private Usuario entrenadorBorrado;
    private Usuario entrenadorActivo;
    private Usuario jugadorBorrado;
    private Usuario jugadorReasignado;

    @BeforeEach
    void preparar() {
        ahora = Instant.now();
        service = new BorradoProgramadoService(usuarios, planes, resultados, resultadosCircuito, registrosRM,
                refreshTokens, codigos, plantillas, eventos, avisos, auditoriaService, clipTecnicaService,
                transactionManager, Clock.fixed(ahora, ZoneId.of("America/Argentina/Buenos_Aires")));
        admin = usuarios.save(new Usuario("Admin", "admin-borrado@test", "x", Rol.ADMIN, true));
        entrenadorBorrado = datos.entrenador();
        entrenadorBorrado.setApellido("Pérez");
        usuarios.save(entrenadorBorrado);
        entrenadorActivo = datos.entrenador();
        jugadorBorrado = datos.jugadorDe(entrenadorActivo);
        jugadorReasignado = datos.jugadorDe(entrenadorBorrado);
    }

    private Instant haceDias(int dias) {
        return ahora.minus(Duration.ofDays(dias));
    }

    private void desactivar(Usuario usuario, Instant fecha) {
        usuario.desactivar(fecha);
        usuarios.save(usuario);
    }

    // Escribe en la base y comprueba los UNIQUE diferidos; lo que se lee
    // después sale de la base.
    private void bajarALaBase() {
        em.flush();
        em.createNativeQuery("SET CONSTRAINTS ALL IMMEDIATE").executeUpdate();
        em.createNativeQuery("SET CONSTRAINTS ALL DEFERRED").executeUpdate();
        em.clear();
    }

    private int contar(String sql, Object... argumentos) {
        return jdbc.queryForObject(sql, Integer.class, argumentos);
    }

    private int aviso(Usuario destinatario, Usuario jugador, Instant creadoEn) {
        return jdbc.queryForObject("INSERT INTO aviso (destinatario_id, jugador_id, tipo, creado_en) "
                + "VALUES (?, ?, 'RM_NUEVO', ?) RETURNING id", Integer.class,
                destinatario.getId(), jugador.getId(), java.sql.Timestamp.from(creadoEn));
    }

    private boolean existe(String tabla, int id) {
        return contar("SELECT count(*) FROM " + tabla + " WHERE id = ?", id) == 1;
    }

    // Plantilla de una semana con un día y un ejercicio de una serie,
    // asignada al jugador desde hoy. Devuelve el plan completo.
    private String asignarPlan(Usuario entrenador, Usuario jugador, Ejercicio ejercicio) throws Exception {
        String plantilla = mvc.perform(post("/api/plantillas").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Fuerza\", \"semanas\": [{\"dias\": [{\"numero\": 1, "
                                + "\"ejercicios\": [{\"ejercicioId\": " + ejercicio.getId()
                                + ", \"series\": [{\"tipoCarga\": \"KILOS_FIJOS\", \"kilos\": 100, "
                                + "\"repeticiones\": 5}]}]}]}]}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int plantillaId = JsonPath.read(plantilla, "$.id");
        String asignados = mvc.perform(post("/api/plantillas/" + plantillaId + "/asignaciones")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jugadorIds\": [" + jugador.getId() + "], \"fechaInicio\": \""
                                + LocalDate.now(relojDeLaApp) + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int planId = JsonPath.read(asignados, "$[0].id");
        return mvc.perform(get("/api/jugadores/" + jugador.getId() + "/planes/" + planId)
                        .with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private CodigoInvitacion codigo(Usuario entrenador, Usuario usadoPor) {
        CodigoInvitacion codigo = new CodigoInvitacion(
                "BP" + SECUENCIA.incrementAndGet() + "-" + (System.nanoTime() % 1000),
                entrenador, haceDias(500), haceDias(493));
        if (usadoPor != null) {
            ReflectionTestUtils.setField(codigo, "usadoPor", usadoPor);
            ReflectionTestUtils.setField(codigo, "usadoEn", haceDias(499));
        }
        return codigos.save(codigo);
    }

    private RefreshToken token(Usuario usuario) {
        return refreshTokens.save(new RefreshToken(usuario, "hash-borrado-" + SECUENCIA.incrementAndGet() + "-"
                + System.nanoTime(), ahora, ahora.plusSeconds(60)));
    }

    private EventoAuditoria evento(TipoEventoAuditoria tipo, Usuario actor, Usuario afectado, Instant fecha,
            String detalle) {
        return eventos.save(new EventoAuditoria(tipo, actor, afectado, fecha, detalle));
    }

    private Map<String, Object> filaEvento(int id) {
        return jdbc.queryForMap("SELECT tipo, actor_id, afectado_id, fecha, detalle FROM evento_auditoria WHERE id = ?",
                id);
    }

    @Test
    void borraLasCuentasDeHaceMasDeUnAnioConSusDatosYAnonimizaSuAuditoria() throws Exception {
        Ejercicio sentadilla = datos.ejercicio("P");

        // Jugador a borrar: plan con resultado y comentario, RM, código usado y token.
        String plan = asignarPlan(entrenadorActivo, jugadorBorrado, sentadilla);
        int planId = JsonPath.read(plan, "$.id");
        int plantillaDelJugador = JsonPath.read(plan, "$.plantillaId");
        int diaId = JsonPath.read(plan, "$.semanas[0].dias[0].id");
        int serieId = JsonPath.read(plan, "$.semanas[0].dias[0].ejercicios[0].series[0].id");
        String base = "/api/jugadores/" + jugadorBorrado.getId() + "/planes/" + planId;
        mvc.perform(post(base + "/series/" + serieId + "/resultado").with(conCredenciales(jugadorBorrado))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": 100, \"repeticiones\": 5}"))
                .andExpect(status().isCreated());
        String conCircuito = mvc.perform(post(base + "/dias/" + diaId + "/ejercicios")
                        .with(conCredenciales(entrenadorActivo))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ejercicioId\": " + sentadilla.getId()
                                + ", \"circuito\": true, \"vueltas\": 3, "
                                + "\"series\": [{\"tipoCarga\": \"SIN_CARGA\", \"segundos\": 30}]}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int circuitoId = JsonPath.read(conCircuito, "$.semanas[0].dias[0].ejercicios[1].id");
        String respCircuito = mvc.perform(post(base + "/ejercicios/" + circuitoId + "/circuito")
                        .with(conCredenciales(jugadorBorrado))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vueltasCompletadas\": 3, \"duracionSegundos\": 330, "
                                + "\"tiemposVueltas\": [100, 110, 120]}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int resultadoCircuitoId = JsonPath.read(respCircuito, "$.id");
        mvc.perform(post(base + "/dias/" + diaId + "/comentario").with(conCredenciales(jugadorBorrado))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"texto\": \"Bien\"}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/jugadores/" + jugadorBorrado.getId() + "/rm").with(conCredenciales(jugadorBorrado))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ejercicioId\": " + sentadilla.getId() + ", \"peso\": 120}"))
                .andExpect(status().isCreated());
        jugadorBorrado.setUsaPesoCorporal(true);
        usuarios.save(jugadorBorrado);
        mvc.perform(post("/api/jugadores/" + jugadorBorrado.getId() + "/peso-corporal")
                        .with(conCredenciales(jugadorBorrado))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": 79.5}"))
                .andExpect(status().isCreated());
        CodigoInvitacion codigoDelJugador = codigo(entrenadorActivo, jugadorBorrado);
        RefreshToken tokenDelJugador = token(jugadorBorrado);

        // Entrenador a borrar: plantilla asignada a un jugador que después se
        // reasigna, códigos usado y pendiente, token y un ejercicio propio.
        String planReasignado = asignarPlan(entrenadorBorrado, jugadorReasignado, sentadilla);
        int planReasignadoId = JsonPath.read(planReasignado, "$.id");
        int plantillaDelEntrenador = JsonPath.read(planReasignado, "$.plantillaId");
        CodigoInvitacion codigoUsado = codigo(entrenadorBorrado, jugadorReasignado);
        CodigoInvitacion codigoPendiente = codigo(entrenadorBorrado, null);
        RefreshToken tokenDelEntrenador = token(entrenadorBorrado);
        Ejercicio propio = ejercicios.save(new Ejercicio("Propio " + SECUENCIA.incrementAndGet() + "-" + System.nanoTime(), "P",
                entrenadorBorrado));
        jdbc.update("INSERT INTO vocabulario_entrenador (entrenador_id, texto, ejercicio_id, confirmaciones, actualizado_en) "
                + "VALUES (?, 'prop', ?, 2, now()), (?, 'sentadila', ?, 1, now())",
                entrenadorBorrado.getId(), propio.getId(), entrenadorActivo.getId(), sentadilla.getId());
        jugadorReasignado.setEntrenador(entrenadorActivo);
        usuarios.save(jugadorReasignado);

        // Eventos de las dos cuentas y la reasignación que nombra al entrenador.
        EventoAuditoria delJugador = evento(TipoEventoAuditoria.DESACTIVACION_JUGADOR, entrenadorActivo,
                jugadorBorrado, haceDias(400), null);
        EventoAuditoria delEntrenador = evento(TipoEventoAuditoria.DESACTIVACION_ENTRENADOR, admin,
                entrenadorBorrado, haceDias(400), null);
        EventoAuditoria comoActor = evento(TipoEventoAuditoria.BLOQUEO_MANUAL, entrenadorBorrado, jugadorReasignado,
                haceDias(500), "algo");
        EventoAuditoria reasignacion = evento(TipoEventoAuditoria.REASIGNACION_JUGADOR, admin, jugadorReasignado,
                haceDias(401), BajaEntrenadorService.detalle(entrenadorBorrado, entrenadorActivo));

        // Avisos: los del jugador (generados arriba para su entrenador) y los de un
        // entrenador que se va; los de otras cuentas quedan.
        int avisosDelJugador = contar("SELECT count(*) FROM aviso WHERE jugador_id = ?", jugadorBorrado.getId());
        assertThat(avisosDelJugador).isPositive();
        int avisoDelEntrenador = aviso(entrenadorBorrado, jugadorReasignado, haceDias(1));
        int avisoDelOtro = aviso(entrenadorActivo, jugadorReasignado, haceDias(1));

        desactivar(jugadorBorrado, haceDias(400));
        desactivar(entrenadorBorrado, haceDias(366));
        bajarALaBase();
        int comentarioId = contar("SELECT id FROM comentario_dia WHERE dia_id = ?", diaId);
        Instant antes = Instant.now();

        service.ejecutar();
        bajarALaBase();

        // Jugador: la cuenta y todo lo suyo.
        assertThat(existe("usuario", jugadorBorrado.getId())).isFalse();
        assertThat(existe("plan_asignado", planId)).isFalse();
        assertThat(contar("SELECT count(*) FROM plan_asignado_semana WHERE plan_id = ?", planId)).isZero();
        assertThat(existe("comentario_dia", comentarioId)).isFalse();
        assertThat(contar("SELECT count(*) FROM resultado_serie_plan WHERE jugador_id = ?", jugadorBorrado.getId()))
                .isZero();
        assertThat(contar("SELECT count(*) FROM resultado_circuito WHERE jugador_id = ?", jugadorBorrado.getId()))
                .isZero();
        assertThat(contar("SELECT count(*) FROM resultado_circuito_vuelta WHERE resultado_circuito_id = ?",
                resultadoCircuitoId)).isZero();
        assertThat(contar("SELECT count(*) FROM registrorm WHERE jugador_id = ?", jugadorBorrado.getId())).isZero();
        assertThat(contar("SELECT count(*) FROM registro_peso_corporal WHERE jugador_id = ?", jugadorBorrado.getId()))
                .isZero();
        assertThat(existe("codigo_invitacion", codigoDelJugador.getId())).isFalse();
        assertThat(existe("refresh_token", tokenDelJugador.getId())).isFalse();
        assertThat(existe("plantilla", plantillaDelJugador)).isTrue();
        assertThat(existe("ejercicio", sentadilla.getId())).isTrue();
        assertThat(contar("SELECT count(*) FROM aviso WHERE jugador_id = ?", jugadorBorrado.getId())).isZero();
        assertThat(existe("aviso", avisoDelEntrenador)).isFalse();
        assertThat(existe("aviso", avisoDelOtro)).isTrue();

        // Entrenador: la cuenta, plantillas, códigos y tokens; el plan que
        // salió de su plantilla queda sin ella y su ejercicio, en el catálogo.
        assertThat(existe("usuario", entrenadorBorrado.getId())).isFalse();
        assertThat(existe("plantilla", plantillaDelEntrenador)).isFalse();
        assertThat(contar("SELECT count(*) FROM plantilla_semana WHERE plantilla_id = ?", plantillaDelEntrenador))
                .isZero();
        assertThat(existe("codigo_invitacion", codigoUsado.getId())).isFalse();
        assertThat(existe("codigo_invitacion", codigoPendiente.getId())).isFalse();
        assertThat(existe("refresh_token", tokenDelEntrenador.getId())).isFalse();
        assertThat(jdbc.queryForObject("SELECT plantilla_id FROM plan_asignado WHERE id = ?", Integer.class,
                planReasignadoId)).isNull();
        assertThat(jdbc.queryForObject("SELECT creado_por_id FROM ejercicio WHERE id = ?", Integer.class,
                propio.getId())).isNull();
        assertThat(contar("SELECT count(*) FROM vocabulario_entrenador WHERE entrenador_id = ?",
                entrenadorBorrado.getId())).isZero();
        assertThat(contar("SELECT count(*) FROM vocabulario_entrenador WHERE entrenador_id = ?",
                entrenadorActivo.getId())).isEqualTo(1);
        assertThat(existe("usuario", jugadorReasignado.getId())).isTrue();

        // Auditoría anonimizada: sin actor ni afectado, con tipo, fecha y detalle.
        Map<String, Object> filaJugador = filaEvento(delJugador.getId());
        assertThat(filaJugador.get("tipo")).isEqualTo("DESACTIVACION_JUGADOR");
        assertThat(filaJugador.get("actor_id")).isEqualTo(entrenadorActivo.getId());
        assertThat(filaJugador.get("afectado_id")).isNull();
        Map<String, Object> filaEntrenador = filaEvento(delEntrenador.getId());
        assertThat(filaEntrenador.get("actor_id")).isEqualTo(admin.getId());
        assertThat(filaEntrenador.get("afectado_id")).isNull();
        Map<String, Object> filaActor = filaEvento(comoActor.getId());
        assertThat(filaActor.get("actor_id")).isNull();
        assertThat(filaActor.get("afectado_id")).isEqualTo(jugadorReasignado.getId());
        assertThat(filaActor.get("detalle")).isEqualTo("algo");
        Map<String, Object> filaReasignacion = filaEvento(reasignacion.getId());
        assertThat(filaReasignacion.get("detalle")).isEqualTo("De entrenador " + entrenadorBorrado.getId()
                + " a entrenador " + entrenadorActivo.getId());
        assertThat(filaReasignacion.get("actor_id")).isEqualTo(admin.getId());
        assertThat(filaReasignacion.get("afectado_id")).isEqualTo(jugadorReasignado.getId());

        // Un BORRADO_CUENTA por cuenta, del sistema y con el rol.
        List<Map<String, Object>> borrados = jdbc.queryForList("SELECT actor_id, afectado_id, detalle "
                + "FROM evento_auditoria WHERE tipo = 'BORRADO_CUENTA' AND fecha >= ? ORDER BY id",
                java.sql.Timestamp.from(antes));
        assertThat(borrados).extracting(fila -> fila.get("detalle")).containsExactly("Rol: ENTRENADOR", "Rol: JUGADOR");
        assertThat(borrados).allSatisfy(fila -> {
            assertThat(fila.get("actor_id")).isNull();
            assertThat(fila.get("afectado_id")).isNull();
        });
    }

    @Test
    void lasCuentasDeMenosDeUnAnioSinFechaOEntrenadoresConJugadoresNoSeTocan() {
        Usuario reciente = datos.jugadorDe(entrenadorActivo);
        desactivar(reciente, haceDias(364));
        RefreshToken tokenReciente = token(reciente);
        Usuario sinFecha = usuarios.save(new Usuario("Sin fecha", "sin-fecha-borrado@test", "x", Rol.JUGADOR, false));
        // Entrenador dado de baja hace más de un año con un jugador desactivado hace poco.
        desactivar(entrenadorBorrado, haceDias(400));
        desactivar(jugadorReasignado, haceDias(30));
        CodigoInvitacion codigoDelEntrenador = codigo(entrenadorBorrado, null);
        EventoAuditoria delEntrenador = evento(TipoEventoAuditoria.DESACTIVACION_ENTRENADOR, admin,
                entrenadorBorrado, haceDias(400), null);
        bajarALaBase();

        service.ejecutar();
        bajarALaBase();

        assertThat(existe("usuario", reciente.getId())).isTrue();
        assertThat(existe("refresh_token", tokenReciente.getId())).isTrue();
        assertThat(existe("usuario", sinFecha.getId())).isTrue();
        assertThat(existe("usuario", entrenadorBorrado.getId())).isTrue();
        assertThat(existe("usuario", jugadorReasignado.getId())).isTrue();
        assertThat(existe("codigo_invitacion", codigoDelEntrenador.getId())).isTrue();
        assertThat(filaEvento(delEntrenador.getId()).get("afectado_id")).isEqualTo(entrenadorBorrado.getId());
        assertThat(existe("usuario", admin.getId())).isTrue();
        assertThat(contar("SELECT count(*) FROM evento_auditoria WHERE tipo = 'BORRADO_CUENTA' AND fecha >= ?",
                java.sql.Timestamp.from(ahora))).isZero();
    }

    @Test
    void losAvisosDeMasDeNoventaDiasSeBorranYLosRecientesQuedan() {
        int viejo = aviso(entrenadorActivo, jugadorBorrado, haceDias(AvisoService.DIAS_DE_VIDA + 1));
        int reciente = aviso(entrenadorActivo, jugadorBorrado, haceDias(AvisoService.DIAS_DE_VIDA - 1));
        bajarALaBase();

        service.ejecutar();
        bajarALaBase();

        assertThat(existe("aviso", viejo)).isFalse();
        assertThat(existe("aviso", reciente)).isTrue();
        assertThat(existe("usuario", jugadorBorrado.getId())).isTrue();
    }

    @Test
    void losEventosDeMasDeDosAniosSeBorranYLosDemasQuedan() {
        ZonedDateTime enLaZona = ahora.atZone(ZoneId.of("America/Argentina/Buenos_Aires"));
        EventoAuditoria viejo = evento(TipoEventoAuditoria.LOGIN_FALLIDO, null, entrenadorActivo,
                enLaZona.minusYears(2).minusDays(1).toInstant(), null);
        EventoAuditoria casiViejo = evento(TipoEventoAuditoria.LOGIN_FALLIDO, null, entrenadorActivo,
                enLaZona.minusYears(2).plusDays(1).toInstant(), null);
        EventoAuditoria nuevo = evento(TipoEventoAuditoria.BLOQUEO_MANUAL, admin, entrenadorActivo, ahora, null);
        bajarALaBase();

        service.ejecutar();
        bajarALaBase();

        assertThat(existe("evento_auditoria", viejo.getId())).isFalse();
        assertThat(existe("evento_auditoria", casiViejo.getId())).isTrue();
        assertThat(existe("evento_auditoria", nuevo.getId())).isTrue();
        assertThat(existe("usuario", entrenadorActivo.getId())).isTrue();
    }
}
