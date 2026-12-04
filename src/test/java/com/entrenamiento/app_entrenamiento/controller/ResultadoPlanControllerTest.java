package com.entrenamiento.app_entrenamiento.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.EventoAuditoria;
import com.entrenamiento.app_entrenamiento.model.RegistroRM;
import com.entrenamiento.app_entrenamiento.model.ResultadoSeriePlan;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.EventoAuditoriaRepository;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSeriePlanRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManager;

// Resultados sobre el plan asignado (T30, decisión 75): los escribe solo el
// propio jugador, en un día de hoy o pasado, una vez por serie; los edita y
// borra hasta 7 días después de la carga. Una serie de 1 repetición que supera
// el RM lo sube y queda en la auditoría (68). Un día con resultados ya no lo
// mueve el jugador (74).
class ResultadoPlanControllerTest extends ApiTest {

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    RegistroRMRepository registrosRM;

    @Autowired
    ResultadoSeriePlanRepository resultados;

    @Autowired
    EventoAuditoriaRepository eventos;

    @Autowired
    EntityManager em;

    @Autowired
    Clock clock;

    private Usuario entrenador;
    private Usuario jugador;
    private Usuario otroJugador;
    private Usuario admin;
    private Ejercicio sentadilla;

    private LocalDate hoy;
    private int plantilla;
    private int plan;
    // Series del día pasado (8 repeticiones y 1), del día de hoy (1) y del
    // día futuro (1); el día de hoy.
    private int pasada8;
    private int pasada1;
    private int deHoy;
    private int futura;
    private int diaDeHoy;

    @BeforeEach
    void preparar() throws Exception {
        entrenador = datos.entrenador();
        jugador = datos.jugadorDe(entrenador);
        otroJugador = datos.jugadorDe(entrenador);
        admin = usuarios.save(new Usuario("Admin", "admin-resultados@test", "x", Rol.ADMIN, true));
        sentadilla = datos.ejercicio("P");
        hoy = LocalDate.now(clock);

        plantilla = JsonPath.read(crearPlantilla(), "$.id");
        plan = asignar(jugador);
        String json = leer(admin, "/planes/" + plan).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        pasada8 = JsonPath.read(json, "$.semanas[0].dias[0].ejercicios[0].series[0].id");
        pasada1 = JsonPath.read(json, "$.semanas[0].dias[0].ejercicios[0].series[1].id");
        deHoy = JsonPath.read(json, "$.semanas[1].dias[0].ejercicios[0].series[0].id");
        futura = JsonPath.read(json, "$.semanas[2].dias[0].ejercicios[0].series[0].id");
        diaDeHoy = JsonPath.read(json, "$.semanas[1].dias[0].id");
    }

    // Tres semanas desde hace 7 días: el día 1 de cada una es pasado, hoy y
    // futuro.
    private String crearPlantilla() throws Exception {
        String serie = "{\"tipoCarga\": \"KILOS_FIJOS\", \"kilos\": 100, \"repeticiones\": %d}";
        String dia = "{\"dias\": [{\"numero\": 1, \"ejercicios\": [{\"ejercicioId\": " + sentadilla.getId()
                + ", \"series\": [%s]}]}]}";
        String cuerpo = "{\"nombre\": \"Fuerza\", \"semanas\": ["
                + dia.formatted(serie.formatted(8) + ", " + serie.formatted(1)) + ", "
                + dia.formatted(serie.formatted(1)) + ", "
                + dia.formatted(serie.formatted(1)) + "]}";
        return mvc.perform(post("/api/plantillas").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    private int asignar(Usuario delJugador) throws Exception {
        String respuesta = mvc.perform(post("/api/plantillas/" + plantilla + "/asignaciones")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jugadorIds\": [" + delJugador.getId() + "], \"fechaInicio\": \""
                                + hoy.minusDays(7) + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        bajarALaBase();
        return JsonPath.read(respuesta, "$[0].id");
    }

    private ResultActions leer(Usuario usuario, String ruta) throws Exception {
        return mvc.perform(get("/api/jugadores/" + jugador.getId() + ruta).with(conCredenciales(usuario)));
    }

    private String ruta(int jugadorId, int planId, int serieId) {
        return "/api/jugadores/" + jugadorId + "/planes/" + planId + "/series/" + serieId + "/resultado";
    }

    private String ruta(int serieId) {
        return ruta(jugador.getId(), plan, serieId);
    }

    private static String cuerpo(double peso, int repeticiones) {
        return "{\"peso\": " + peso + ", \"repeticiones\": " + repeticiones + "}";
    }

    private static MockHttpServletRequestBuilder conCuerpo(MockHttpServletRequestBuilder pedido, String cuerpo) {
        return pedido.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
    }

    private ResultActions como(Usuario usuario, MockHttpServletRequestBuilder pedido) throws Exception {
        return mvc.perform(pedido.with(conCredenciales(usuario)));
    }

    private ResultActions registrar(int serieId, double peso, int repeticiones) throws Exception {
        return como(jugador, conCuerpo(post(ruta(serieId)), cuerpo(peso, repeticiones)));
    }

    // Escribe en la base, comprueba los UNIQUE diferidos (el test nunca
    // confirma su transacción), los vuelve a diferir y descarta lo que hay en
    // memoria: lo que se lee después sale de la base.
    private void bajarALaBase() {
        em.flush();
        em.createNativeQuery("SET CONSTRAINTS ALL IMMEDIATE").executeUpdate();
        em.createNativeQuery("SET CONSTRAINTS ALL DEFERRED").executeUpdate();
        em.clear();
    }

    private ResultadoSeriePlan desdeLaBase(int serieId) {
        bajarALaBase();
        return resultados.findBySerieId(serieId).orElseThrow();
    }

    private List<RegistroRM> rmDelJugador() {
        bajarALaBase();
        return registrosRM.findByJugadorIdAndEjercicioId(jugador.getId(), sentadilla.getId());
    }

    private List<EventoAuditoria> altasRM() {
        return eventos.findAllByOrderByFechaDescIdDesc().stream()
                .filter(evento -> evento.getTipo() == TipoEventoAuditoria.ALTA_RM)
                .filter(evento -> evento.getAfectado().getId() == jugador.getId())
                .toList();
    }

    // Alta

    @Test
    void elJugadorRegistraUnaSerieDeHoyYLaLecturaLaMarcaHecha() throws Exception {
        como(jugador, conCuerpo(post(ruta(deHoy)), "{\"peso\": 80, \"repeticiones\": 5, "
                + "\"duracionSegundos\": 40, \"alturaSaltoCm\": 35.5}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.serieId").value(deHoy))
                .andExpect(jsonPath("$.ejercicioId").value(sentadilla.getId()))
                .andExpect(jsonPath("$.fecha").value(hoy.toString()))
                .andExpect(jsonPath("$.rmActualizado").value(false));

        ResultadoSeriePlan guardado = desdeLaBase(deHoy);
        assertThat(guardado.getJugador().getId()).isEqualTo(jugador.getId());
        assertThat(guardado.getEjercicio().getId()).isEqualTo(sentadilla.getId());
        assertThat(guardado.getFecha()).isEqualTo(hoy);
        assertThat(guardado.getPeso()).isEqualTo(80.0);
        assertThat(guardado.getRepeticiones()).isEqualTo(5);
        assertThat(guardado.getDuracionSegundos()).isEqualTo(40);
        assertThat(guardado.getAlturaSaltoCm()).isEqualTo(35.5);
        assertThat(guardado.getRegistradoEn()).isNotNull();
        String serie = "$.semanas[1].dias[0].ejercicios[0].series[0]";
        for (Usuario lector : List.of(jugador, entrenador, admin)) {
            leer(lector, "/plan")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath(serie + ".hecha").value(true))
                    .andExpect(jsonPath(serie + ".resultado.peso").value(80.0))
                    .andExpect(jsonPath(serie + ".resultado.repeticiones").value(5))
                    .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series[0].hecha").value(false))
                    .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series[0].resultado").value(nullValue()));
        }
    }

    @Test
    void enUnDiaPasadoLaFechaEsLaDelDia() throws Exception {
        registrar(pasada8, 80, 8)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fecha").value(hoy.minusDays(7).toString()));

        assertThat(desdeLaBase(pasada8).getFecha()).isEqualTo(hoy.minusDays(7));
    }

    @Test
    void unDiaFuturoODatosInvalidosDan400SinGuardar() throws Exception {
        registrar(futura, 80, 1)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        for (String invalido : List.of("{\"peso\": -1, \"repeticiones\": 5}", "{\"peso\": 80}",
                "{\"repeticiones\": 5}", "{\"peso\": 80, \"repeticiones\": 5, \"duracionSegundos\": -3}")) {
            como(jugador, conCuerpo(post(ruta(deHoy)), invalido)).andExpect(status().isBadRequest());
        }

        bajarALaBase();
        assertThat(resultados.findBySerieId(futura)).isEmpty();
        assertThat(resultados.findBySerieId(deHoy)).isEmpty();
    }

    @Test
    void laMismaSerieDosVecesDa409() throws Exception {
        registrar(deHoy, 80, 5).andExpect(status().isCreated());
        bajarALaBase();

        registrar(deHoy, 90, 5)
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

        assertThat(desdeLaBase(deHoy).getPeso()).isEqualTo(80.0);
    }

    // RM automático (decisión 68)

    @Test
    void unaRepeticionQueSuperaElRmLoSubeYQuedaEnLaAuditoria() throws Exception {
        RegistroRM previo = new RegistroRM(sentadilla, 100, hoy.minusDays(30));
        previo.setJugador(jugador);
        registrosRM.save(previo);

        registrar(pasada8, 150, 8).andExpect(jsonPath("$.rmActualizado").value(false));
        registrar(pasada1, 100, 1).andExpect(jsonPath("$.rmActualizado").value(false));
        assertThat(rmDelJugador()).hasSize(1);
        assertThat(altasRM()).isEmpty();

        registrar(deHoy, 110, 1)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rmActualizado").value(true));

        assertThat(rmDelJugador()).extracting(RegistroRM::getPeso).containsExactlyInAnyOrder(100.0, 110.0);
        assertThat(rmDelJugador()).filteredOn(rm -> rm.getPeso() == 110.0)
                .extracting(RegistroRM::getFecha).containsExactly(hoy);
        assertThat(altasRM()).hasSize(1);
        assertThat(altasRM().get(0).getActor().getId()).isEqualTo(jugador.getId());
        assertThat(altasRM().get(0).getDetalle()).contains("110.0 kg (resultado)");
    }

    @Test
    void unaSerieAlMaximoRegistraResultadoYSubeElRmConUnaRepeticion() throws Exception {
        String agregada = como(entrenador, conCuerpo(
                post("/api/jugadores/" + jugador.getId() + "/planes/" + plan + "/ejercicios/"
                        + JsonPath.read(leer(admin, "/planes/" + plan).andReturn().getResponse().getContentAsString(),
                                "$.semanas[1].dias[0].ejercicios[0].id")
                        + "/series"),
                "{\"tipoCarga\": \"KILOS_FIJOS\", \"kilos\": 100, \"alMaximo\": true}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int serieAlMaximoId = JsonPath.read(agregada, "$.semanas[1].dias[0].ejercicios[0].series[1].id");

        registrar(serieAlMaximoId, 115, 1)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.repeticiones").value(1))
                .andExpect(jsonPath("$.rmActualizado").value(true));

        leer(jugador, "/plan")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[1].dias[0].ejercicios[0].series[1].alMaximo").value(true))
                .andExpect(jsonPath("$.semanas[1].dias[0].ejercicios[0].series[1].hecha").value(true))
                .andExpect(jsonPath("$.semanas[1].dias[0].ejercicios[0].series[1].resultado.repeticiones").value(1));
    }

    // Edición y borrado

    @Test
    void elJugadorEditaYBorraDentroDeLos7DiasYElRmQueSubioSeQueda() throws Exception {
        registrar(deHoy, 110, 1).andExpect(jsonPath("$.rmActualizado").value(true));
        bajarALaBase();

        como(jugador, conCuerpo(put(ruta(deHoy)), "{\"peso\": 105, \"repeticiones\": 2, \"alturaSaltoCm\": 30}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.peso").value(105.0))
                .andExpect(jsonPath("$.rmActualizado").value(false));
        ResultadoSeriePlan editado = desdeLaBase(deHoy);
        assertThat(editado.getPeso()).isEqualTo(105.0);
        assertThat(editado.getRepeticiones()).isEqualTo(2);
        assertThat(editado.getAlturaSaltoCm()).isEqualTo(30.0);

        como(jugador, delete(ruta(deHoy))).andExpect(status().isNoContent());

        bajarALaBase();
        assertThat(resultados.findBySerieId(deHoy)).isEmpty();
        assertThat(rmDelJugador()).extracting(RegistroRM::getPeso).containsExactly(110.0);
        leer(jugador, "/plan").andExpect(jsonPath("$.semanas[1].dias[0].ejercicios[0].series[0].hecha").value(false));
    }

    @Test
    void despuesDe7DiasEditarYBorrarDan400() throws Exception {
        registrar(pasada8, 80, 8).andExpect(status().isCreated());
        bajarALaBase();
        em.createNativeQuery("UPDATE resultado_serie_plan SET registrado_en = now() - interval '9 days' "
                + "WHERE serie_id = " + pasada8).executeUpdate();

        como(jugador, conCuerpo(put(ruta(pasada8)), cuerpo(90, 8)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        como(jugador, delete(ruta(pasada8))).andExpect(status().isBadRequest());

        assertThat(desdeLaBase(pasada8).getPeso()).isEqualTo(80.0);
    }

    @Test
    void editarOBorrarUnaSerieSinResultadoDa404() throws Exception {
        como(jugador, conCuerpo(put(ruta(deHoy)), cuerpo(90, 5))).andExpect(status().isNotFound());
        como(jugador, delete(ruta(deHoy))).andExpect(status().isNotFound());
    }

    // Acceso, estado y errores

    @Test
    void elEntrenadorElAdminYOtroJugadorReciben403SinCambios() throws Exception {
        registrar(pasada8, 80, 8).andExpect(status().isCreated());
        bajarALaBase();

        for (Usuario usuario : List.of(entrenador, admin, otroJugador)) {
            como(usuario, conCuerpo(post(ruta(deHoy)), cuerpo(80, 5)))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
            como(usuario, conCuerpo(put(ruta(pasada8)), cuerpo(90, 8))).andExpect(status().isForbidden());
            como(usuario, delete(ruta(pasada8))).andExpect(status().isForbidden());
        }

        bajarALaBase();
        assertThat(resultados.findBySerieId(deHoy)).isEmpty();
        assertThat(desdeLaBase(pasada8).getPeso()).isEqualTo(80.0);
    }

    @Test
    void unPlanInactivoDa409() throws Exception {
        registrar(pasada8, 80, 8).andExpect(status().isCreated());
        asignar(jugador);

        como(jugador, conCuerpo(post(ruta(deHoy)), cuerpo(80, 5))).andExpect(status().isConflict());
        como(jugador, conCuerpo(put(ruta(pasada8)), cuerpo(90, 8))).andExpect(status().isConflict());
        como(jugador, delete(ruta(pasada8))).andExpect(status().isConflict());
    }

    // Un jugador desactivado está en modo lectura (decisiones 14 y 82): sus
    // resultados se leen, pero registrar, editar y borrar dan 409 sin cambios.
    // Reactivado, vuelve a escribir y conserva lo que tenía.
    @Test
    void unJugadorDesactivadoDa409SinCambiosHastaReactivarlo() throws Exception {
        registrar(pasada8, 80, 8).andExpect(status().isCreated());
        bajarALaBase();
        como(entrenador, post("/api/jugadores/" + jugador.getId() + "/desactivar")).andExpect(status().isOk());

        como(jugador, conCuerpo(post(ruta(deHoy)), cuerpo(80, 5)))
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        como(jugador, conCuerpo(put(ruta(pasada8)), cuerpo(90, 8))).andExpect(status().isConflict());
        como(jugador, delete(ruta(pasada8))).andExpect(status().isConflict());
        leer(entrenador, "/plan").andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series[0].hecha").value(true));

        bajarALaBase();
        assertThat(resultados.findBySerieId(deHoy)).isEmpty();
        assertThat(desdeLaBase(pasada8).getPeso()).isEqualTo(80.0);

        como(entrenador, post("/api/jugadores/" + jugador.getId() + "/reactivar")).andExpect(status().isOk());
        registrar(deHoy, 80, 5).andExpect(status().isCreated());
        como(jugador, conCuerpo(put(ruta(pasada8)), cuerpo(90, 8))).andExpect(status().isOk());
    }

    @Test
    void unaSerieDeOtroPlanUnPlanAjenoOInexistenteDan404() throws Exception {
        int otroPlan = asignar(otroJugador);
        int serieAjena = JsonPath.read(mvc.perform(get("/api/jugadores/" + otroJugador.getId() + "/planes/" + otroPlan)
                        .with(conCredenciales(admin)))
                .andReturn().getResponse().getContentAsString(), "$.semanas[1].dias[0].ejercicios[0].series[0].id");

        for (String ruta : List.of(
                ruta(serieAjena),
                ruta(999999),
                ruta(jugador.getId(), 999999, deHoy),
                ruta(jugador.getId(), otroPlan, serieAjena),
                ruta(999999, plan, deHoy))) {
            como(jugador, conCuerpo(post(ruta), cuerpo(80, 5)))
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        }
        bajarALaBase();
        assertThat(resultados.findBySerieId(serieAjena)).isEmpty();
    }

    @Test
    void sinCredencialesDa401() throws Exception {
        mvc.perform(conCuerpo(post(ruta(deHoy)), cuerpo(80, 5))).andExpect(status().isUnauthorized());
        mvc.perform(conCuerpo(put(ruta(deHoy)), cuerpo(80, 5))).andExpect(status().isUnauthorized());
        mvc.perform(delete(ruta(deHoy))).andExpect(status().isUnauthorized());
    }

    // Con el plan

    @Test
    void unDiaConResultadosYaNoLoMueveElJugador() throws Exception {
        registrar(deHoy, 80, 5).andExpect(status().isCreated());
        bajarALaBase();
        String mover = "/api/jugadores/" + jugador.getId() + "/planes/" + plan + "/dias/" + diaDeHoy + "/mover";

        como(jugador, conCuerpo(post(mover), "{\"fecha\": \"" + hoy.plusDays(1) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

        leer(jugador, "/plan").andExpect(jsonPath("$.semanas[1].dias[0].fechaActual").value(hoy.toString()));
    }

    @Test
    void siElEntrenadorQuitaLaSerieElResultadoQuedaSinSerie() throws Exception {
        registrar(deHoy, 80, 5).andExpect(status().isCreated());
        int id = desdeLaBase(deHoy).getId();
        em.clear();

        como(entrenador, delete("/api/jugadores/" + jugador.getId() + "/planes/" + plan + "/series/" + deHoy))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[1].dias[0].ejercicios[0].series").isEmpty());

        bajarALaBase();
        ResultadoSeriePlan conservado = resultados.findById(id).orElseThrow();
        assertThat(conservado.getSerie()).isNull();
        assertThat(conservado.getJugador().getId()).isEqualTo(jugador.getId());
        assertThat(conservado.getPeso()).isEqualTo(80.0);
    }

    // RPE opcional (T86, decisión 128)

    @Test
    void rpeConFuncionActivaSeGuardaLeeEditaYValidaRango() throws Exception {
        como(entrenador, conCuerpo(patch("/api/jugadores/" + jugador.getId() + "/funciones"), "{\"rpe\": true}"))
                .andExpect(status().isOk());

        como(jugador, conCuerpo(post(ruta(deHoy)), "{\"peso\": 80, \"repeticiones\": 5, \"rpe\": 8}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rpe").value(8));

        leer(jugador, "/plan")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[1].dias[0].ejercicios[0].series[0].resultado.rpe").value(8));

        como(jugador, conCuerpo(put(ruta(deHoy)), "{\"peso\": 85, \"repeticiones\": 5, \"rpe\": 9}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rpe").value(9));

        for (int invalido : List.of(0, 11)) {
            como(jugador, conCuerpo(put(ruta(deHoy)), "{\"peso\": 85, \"repeticiones\": 5, \"rpe\": " + invalido + "}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        }

        assertThat(desdeLaBase(deHoy).getRpe()).isEqualTo(9);
    }

    @Test
    void rpeConFuncionApagadaDa409YEditarSinRpeConservaElPrevio() throws Exception {
        como(jugador, conCuerpo(post(ruta(deHoy)), "{\"peso\": 80, \"repeticiones\": 5, \"rpe\": 7}"))
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

        como(entrenador, conCuerpo(patch("/api/jugadores/" + jugador.getId() + "/funciones"), "{\"rpe\": true}"))
                .andExpect(status().isOk());
        como(jugador, conCuerpo(post(ruta(deHoy)), "{\"peso\": 80, \"repeticiones\": 5, \"rpe\": 7}"))
                .andExpect(status().isCreated());

        como(entrenador, conCuerpo(patch("/api/jugadores/" + jugador.getId() + "/funciones"), "{\"rpe\": false}"))
                .andExpect(status().isOk());

        como(jugador, conCuerpo(put(ruta(deHoy)), "{\"peso\": 85, \"repeticiones\": 5, \"rpe\": 9}"))
                .andExpect(status().isConflict());

        como(jugador, conCuerpo(put(ruta(deHoy)), "{\"peso\": 85, \"repeticiones\": 5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rpe").value(7));

        leer(entrenador, "/plan")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[1].dias[0].ejercicios[0].series[0].resultado.rpe").value(7));
        assertThat(desdeLaBase(deHoy).getRpe()).isEqualTo(7);
    }

    @Test
    void unaRepeticionEnVarianteConRmBaseNoCreaNiSubeRm() throws Exception {
        Ejercicio variante = new Ejercicio("Variante T155 " + deHoy, "P");
        variante.setRmBase(sentadilla);
        em.persist(variante);
        em.flush();

        String cuerpoPlantilla = "{\"nombre\": \"Variante\", \"semanas\": [{\"dias\": [{\"numero\": 1, "
                + "\"ejercicios\": [{\"ejercicioId\": " + variante.getId()
                + ", \"series\": [{\"tipoCarga\": \"KILOS_FIJOS\", \"kilos\": 90, \"repeticiones\": 1}]}]}]}]}";
        int plantillaVariante = JsonPath.read(mvc.perform(post("/api/plantillas").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpoPlantilla))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");
        int planVariante = JsonPath.read(mvc.perform(post("/api/plantillas/" + plantillaVariante + "/asignaciones")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jugadorIds\": [" + jugador.getId() + "], \"fechaInicio\": \"" + hoy + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$[0].id");
        int serieVariante = JsonPath.read(
                leer(admin, "/planes/" + planVariante).andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString(),
                "$.semanas[0].dias[0].ejercicios[0].series[0].id");

        como(jugador, conCuerpo(post(ruta(jugador.getId(), planVariante, serieVariante)), cuerpo(150, 1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rmActualizado").value(false));

        bajarALaBase();
        assertThat(registrosRM.findByJugadorIdAndEjercicioId(jugador.getId(), variante.getId())).isEmpty();
        assertThat(registrosRM.findByJugadorIdAndEjercicioId(jugador.getId(), sentadilla.getId())).isEmpty();
        assertThat(altasRM()).isEmpty();
    }
}
