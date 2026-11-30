package com.entrenamiento.app_entrenamiento.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

import com.entrenamiento.app_entrenamiento.model.ComentarioDia;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.ComentarioDiaRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManager;

// Comentario por día del plan asignado (T32, decisión 36): lo escribe solo el
// propio jugador, en un día de hoy o pasado, uno por día; lo edita (queda la
// fecha de edición) y lo borra sin plazo. Lo leen con el plan el jugador, su
// entrenador y el ADMIN.
class ComentarioDiaControllerTest extends ApiTest {

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    ComentarioDiaRepository comentarios;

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
    // El día 1 de cada semana: pasado, de hoy y futuro.
    private int diaPasado;
    private int diaDeHoy;
    private int diaFuturo;

    @BeforeEach
    void preparar() throws Exception {
        entrenador = datos.entrenador();
        jugador = datos.jugadorDe(entrenador);
        otroJugador = datos.jugadorDe(entrenador);
        admin = usuarios.save(new Usuario("Admin", "admin-comentarios@test", "x", Rol.ADMIN, true));
        sentadilla = datos.ejercicio("P");
        hoy = LocalDate.now(clock);

        plantilla = JsonPath.read(crearPlantilla(), "$.id");
        plan = asignar(jugador);
        String json = leer(admin, "/planes/" + plan).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        diaPasado = JsonPath.read(json, "$.semanas[0].dias[0].id");
        diaDeHoy = JsonPath.read(json, "$.semanas[1].dias[0].id");
        diaFuturo = JsonPath.read(json, "$.semanas[2].dias[0].id");
    }

    // Tres semanas desde hace 7 días: el día 1 de cada una es pasado, hoy y
    // futuro.
    private String crearPlantilla() throws Exception {
        String dia = "{\"dias\": [{\"numero\": 1, \"ejercicios\": [{\"ejercicioId\": " + sentadilla.getId()
                + ", \"series\": [{\"tipoCarga\": \"SIN_CARGA\", \"repeticiones\": 5}]}]}]}";
        String cuerpo = "{\"nombre\": \"Fuerza\", \"semanas\": [" + dia + ", " + dia + ", " + dia + "]}";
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

    private String ruta(int jugadorId, int planId, int diaId) {
        return "/api/jugadores/" + jugadorId + "/planes/" + planId + "/dias/" + diaId + "/comentario";
    }

    private String ruta(int diaId) {
        return ruta(jugador.getId(), plan, diaId);
    }

    private static String cuerpo(String texto) {
        return "{\"texto\": \"" + texto + "\"}";
    }

    private static MockHttpServletRequestBuilder conCuerpo(MockHttpServletRequestBuilder pedido, String cuerpo) {
        return pedido.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
    }

    private ResultActions como(Usuario usuario, MockHttpServletRequestBuilder pedido) throws Exception {
        return mvc.perform(pedido.with(conCredenciales(usuario)));
    }

    private ResultActions comentar(int diaId, String texto) throws Exception {
        return como(jugador, conCuerpo(post(ruta(diaId)), cuerpo(texto)));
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

    private ComentarioDia desdeLaBase(int diaId) {
        bajarALaBase();
        return comentarios.findByDiaId(diaId).orElseThrow();
    }

    // Alta y lectura

    @Test
    void elJugadorComentaUnDiaDeHoyYLoLeenSuEntrenadorYElAdmin() throws Exception {
        comentar(diaDeHoy, "Me costó la última serie")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.diaId").value(diaDeHoy))
                .andExpect(jsonPath("$.texto").value("Me costó la última serie"))
                .andExpect(jsonPath("$.creadoEn").isNotEmpty())
                .andExpect(jsonPath("$.editadoEn").value(nullValue()));

        ComentarioDia guardado = desdeLaBase(diaDeHoy);
        assertThat(guardado.getTexto()).isEqualTo("Me costó la última serie");
        assertThat(guardado.getCreadoEn()).isNotNull();
        assertThat(guardado.getEditadoEn()).isNull();
        assertThat(guardado.getLeidoEn()).isNull();
        for (Usuario lector : List.of(jugador, entrenador, admin)) {
            leer(lector, "/plan")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.semanas[1].dias[0].comentario.id").value(guardado.getId()))
                    .andExpect(jsonPath("$.semanas[1].dias[0].comentario.texto").value("Me costó la última serie"))
                    .andExpect(jsonPath("$.semanas[1].dias[0].comentario.editadoEn").value(nullValue()))
                    .andExpect(jsonPath("$.semanas[0].dias[0].comentario").value(nullValue()));
        }
    }

    @Test
    void tambienUnDiaPasado() throws Exception {
        comentar(diaPasado, "Bien").andExpect(status().isCreated());

        assertThat(desdeLaBase(diaPasado).getTexto()).isEqualTo("Bien");
    }

    @Test
    void unDiaFuturoODatosInvalidosDan400SinGuardar() throws Exception {
        comentar(diaFuturo, "Bien")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        for (String invalido : List.of("{}", cuerpo(""), cuerpo("   "), cuerpo("x".repeat(1001)))) {
            como(jugador, conCuerpo(post(ruta(diaDeHoy)), invalido)).andExpect(status().isBadRequest());
        }

        bajarALaBase();
        assertThat(comentarios.findByDiaId(diaFuturo)).isEmpty();
        assertThat(comentarios.findByDiaId(diaDeHoy)).isEmpty();
    }

    @Test
    void elMismoDiaDosVecesDa409() throws Exception {
        comentar(diaDeHoy, "Bien").andExpect(status().isCreated());
        bajarALaBase();

        comentar(diaDeHoy, "Otro")
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

        assertThat(desdeLaBase(diaDeHoy).getTexto()).isEqualTo("Bien");
        assertThat(comentarios.findAll()).hasSize(1);
    }

    // Edición y borrado

    @Test
    void elJugadorEditaQuedaLaFechaDeEdicionYLoBorra() throws Exception {
        comentar(diaPasado, "Bien").andExpect(status().isCreated());
        ComentarioDia creado = desdeLaBase(diaPasado);

        como(jugador, conCuerpo(put(ruta(diaPasado)), cuerpo("Mejor de lo que pensaba")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(creado.getId()))
                .andExpect(jsonPath("$.texto").value("Mejor de lo que pensaba"))
                .andExpect(jsonPath("$.editadoEn").isNotEmpty());
        ComentarioDia editado = desdeLaBase(diaPasado);
        assertThat(editado.getTexto()).isEqualTo("Mejor de lo que pensaba");
        assertThat(editado.getCreadoEn()).isEqualTo(creado.getCreadoEn());
        assertThat(editado.getEditadoEn()).isNotNull();
        leer(entrenador, "/plan")
                .andExpect(jsonPath("$.semanas[0].dias[0].comentario.texto").value("Mejor de lo que pensaba"))
                .andExpect(jsonPath("$.semanas[0].dias[0].comentario.editadoEn").isNotEmpty());

        como(jugador, delete(ruta(diaPasado))).andExpect(status().isNoContent());

        bajarALaBase();
        assertThat(comentarios.findByDiaId(diaPasado)).isEmpty();
        leer(jugador, "/plan").andExpect(jsonPath("$.semanas[0].dias[0].comentario").value(nullValue()));
    }

    @Test
    void editarOBorrarUnDiaSinComentarioDa404() throws Exception {
        como(jugador, conCuerpo(put(ruta(diaDeHoy)), cuerpo("Bien"))).andExpect(status().isNotFound());
        como(jugador, delete(ruta(diaDeHoy))).andExpect(status().isNotFound());
    }

    // Acceso, estado y errores

    @Test
    void elEntrenadorElAdminYOtroJugadorReciben403SinCambios() throws Exception {
        comentar(diaPasado, "Bien").andExpect(status().isCreated());
        bajarALaBase();

        for (Usuario usuario : List.of(entrenador, admin, otroJugador)) {
            como(usuario, conCuerpo(post(ruta(diaDeHoy)), cuerpo("Bien")))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
            como(usuario, conCuerpo(put(ruta(diaPasado)), cuerpo("Otro"))).andExpect(status().isForbidden());
            como(usuario, delete(ruta(diaPasado))).andExpect(status().isForbidden());
        }

        bajarALaBase();
        assertThat(comentarios.findByDiaId(diaDeHoy)).isEmpty();
        assertThat(desdeLaBase(diaPasado).getTexto()).isEqualTo("Bien");
    }

    @Test
    void unPlanInactivoDa409() throws Exception {
        comentar(diaPasado, "Bien").andExpect(status().isCreated());
        asignar(jugador);

        como(jugador, conCuerpo(post(ruta(diaDeHoy)), cuerpo("Bien"))).andExpect(status().isConflict());
        como(jugador, conCuerpo(put(ruta(diaPasado)), cuerpo("Otro"))).andExpect(status().isConflict());
        como(jugador, delete(ruta(diaPasado))).andExpect(status().isConflict());
        leer(entrenador, "/planes/" + plan)
                .andExpect(jsonPath("$.activo").value(false))
                .andExpect(jsonPath("$.semanas[0].dias[0].comentario.texto").value("Bien"));
    }

    // Un jugador desactivado está en modo lectura (decisiones 14 y 82): su
    // entrenador lee los comentarios, pero comentar, editar y borrar dan 409
    // sin cambios. Reactivado, vuelve a escribir.
    @Test
    void unJugadorDesactivadoDa409SinCambiosHastaReactivarlo() throws Exception {
        comentar(diaPasado, "Bien").andExpect(status().isCreated());
        bajarALaBase();
        como(entrenador, post("/api/jugadores/" + jugador.getId() + "/desactivar")).andExpect(status().isOk());

        como(jugador, conCuerpo(post(ruta(diaDeHoy)), cuerpo("Bien")))
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        como(jugador, conCuerpo(put(ruta(diaPasado)), cuerpo("Otro"))).andExpect(status().isConflict());
        como(jugador, delete(ruta(diaPasado))).andExpect(status().isConflict());
        leer(entrenador, "/plan")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].comentario.texto").value("Bien"));

        bajarALaBase();
        assertThat(comentarios.findByDiaId(diaDeHoy)).isEmpty();
        assertThat(desdeLaBase(diaPasado).getTexto()).isEqualTo("Bien");

        como(entrenador, post("/api/jugadores/" + jugador.getId() + "/reactivar")).andExpect(status().isOk());
        comentar(diaDeHoy, "Volví").andExpect(status().isCreated());
    }

    @Test
    void unDiaDeOtroPlanUnPlanAjenoOInexistenteDan404() throws Exception {
        int otroPlan = asignar(otroJugador);
        int diaAjeno = JsonPath.read(mvc.perform(get("/api/jugadores/" + otroJugador.getId() + "/planes/" + otroPlan)
                        .with(conCredenciales(admin)))
                .andReturn().getResponse().getContentAsString(), "$.semanas[1].dias[0].id");

        for (String ruta : List.of(
                ruta(diaAjeno),
                ruta(999999),
                ruta(jugador.getId(), 999999, diaDeHoy),
                ruta(jugador.getId(), otroPlan, diaAjeno),
                ruta(999999, plan, diaDeHoy))) {
            como(jugador, conCuerpo(post(ruta), cuerpo("Bien")))
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        }
        bajarALaBase();
        assertThat(comentarios.findByDiaId(diaAjeno)).isEmpty();
    }

    @Test
    void sinCredencialesDa401() throws Exception {
        mvc.perform(conCuerpo(post(ruta(diaDeHoy)), cuerpo("Bien"))).andExpect(status().isUnauthorized());
        mvc.perform(conCuerpo(put(ruta(diaDeHoy)), cuerpo("Bien"))).andExpect(status().isUnauthorized());
        mvc.perform(delete(ruta(diaDeHoy))).andExpect(status().isUnauthorized());
    }

    // Con el plan

    @Test
    void siElEntrenadorQuitaElDiaElComentarioSeBorra() throws Exception {
        comentar(diaDeHoy, "Bien").andExpect(status().isCreated());
        int id = desdeLaBase(diaDeHoy).getId();
        em.clear();

        como(entrenador, delete("/api/jugadores/" + jugador.getId() + "/planes/" + plan + "/dias/" + diaDeHoy))
                .andExpect(status().isOk());

        bajarALaBase();
        assertThat(comentarios.findById(id)).isEmpty();
    }

    // Marcar leído (T83, decisión 125)

    @Test
    void elEntrenadorMarcaLeidoIdempotenteYEditarLoVuelveASinLeer() throws Exception {
        comentar(diaPasado, "Cargado").andExpect(status().isCreated());
        bajarALaBase();

        String primero = como(entrenador, post(ruta(diaPasado) + "/leido"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leidoEn").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        String leidoEn = JsonPath.read(primero, "$.leidoEn");
        assertThat(desdeLaBase(diaPasado).getLeidoEn()).isNotNull();

        como(entrenador, post(ruta(diaPasado) + "/leido"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leidoEn").value(leidoEn));

        como(jugador, conCuerpo(put(ruta(diaPasado)), cuerpo("Actualizado")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leidoEn").value(nullValue()));
        assertThat(desdeLaBase(diaPasado).getLeidoEn()).isNull();
    }

    @Test
    void marcarLeidoRechazaAQuienNoEsSuEntrenadorYRespetaEstadoY404() throws Exception {
        comentar(diaPasado, "Bien").andExpect(status().isCreated());
        bajarALaBase();

        Usuario otroEntrenador = datos.entrenador();
        for (Usuario sinPermiso : List.of(otroEntrenador, jugador, otroJugador, admin)) {
            como(sinPermiso, post(ruta(diaPasado) + "/leido"))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        }
        assertThat(desdeLaBase(diaPasado).getLeidoEn()).isNull();

        mvc.perform(post(ruta(diaPasado) + "/leido")).andExpect(status().isUnauthorized());

        como(entrenador, post(ruta(diaDeHoy) + "/leido")).andExpect(status().isNotFound());
        como(entrenador, post(ruta(999999) + "/leido")).andExpect(status().isNotFound());
        como(entrenador, post(ruta(999999, plan, diaPasado) + "/leido")).andExpect(status().isNotFound());

        como(entrenador, post("/api/jugadores/" + jugador.getId() + "/desactivar")).andExpect(status().isOk());
        como(entrenador, post(ruta(diaPasado) + "/leido")).andExpect(status().isConflict());
        assertThat(desdeLaBase(diaPasado).getLeidoEn()).isNull();

        como(entrenador, post("/api/jugadores/" + jugador.getId() + "/reactivar")).andExpect(status().isOk());
        asignar(jugador);
        como(entrenador, post(ruta(diaPasado) + "/leido"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leidoEn").isNotEmpty());
    }
}
