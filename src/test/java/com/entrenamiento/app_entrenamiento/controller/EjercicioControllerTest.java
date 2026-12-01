package com.entrenamiento.app_entrenamiento.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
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

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManager;

// Catálogo de ejercicios (sección 5, decisiones 18, 19, 20, 21, 50, 80 y 81).
class EjercicioControllerTest extends ApiTest {

    @Autowired
    EjercicioRepository ejercicios;

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    EntityManager em;

    @Autowired
    Clock clock;

    private Usuario admin() {
        return usuarios.save(new Usuario("Admin", "admin-ejercicios@test", "x", Rol.ADMIN, true));
    }

    // Lo crea por la API, así queda con su creador. Devuelve el id.
    private int crearComo(Usuario usuario, String nombre) throws Exception {
        String json = mvc.perform(post("/api/ejercicios").with(conCredenciales(usuario))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nuevoEjercicio(nombre, "P")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    private MockHttpServletRequestBuilder editar(int id, String nombre, String tipo) {
        return put("/api/ejercicios/{id}", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(nuevoEjercicio(nombre, tipo));
    }

    // Escribe en la base y comprueba los UNIQUE diferidos (el test nunca
    // confirma su transacción); lo que se lee después sale de la base.
    private void bajarALaBase() {
        em.flush();
        em.createNativeQuery("SET CONSTRAINTS ALL IMMEDIATE").executeUpdate();
        em.createNativeQuery("SET CONSTRAINTS ALL DEFERRED").executeUpdate();
        em.clear();
    }

    private static String nuevoEjercicio(String nombre, String tipo) {
        return """
                {"nombre":"%s","tipo":"%s"}
                """.formatted(nombre, tipo);
    }

    private static String nuevoEjercicioConVideo(String nombre, String tipo, String video) {
        return video == null
                ? """
                        {"nombre":"%s","tipo":"%s","video":null}
                        """.formatted(nombre, tipo)
                : """
                        {"nombre":"%s","tipo":"%s","video":"%s"}
                        """.formatted(nombre, tipo, video);
    }

    private Ejercicio ejercicioConFotoYVideo() {
        Ejercicio ejercicio = datos.ejercicio("P");
        ejercicio.setFoto("foto.jpg");
        ejercicio.setVideo("https://www.youtube.com/watch?v=dQw4w9WgXcQ");
        return ejercicios.save(ejercicio);
    }

    // ---------- GET /api/ejercicios ----------

    @Test
    void listarSinCredencialesDa401() throws Exception {
        mvc.perform(get("/api/ejercicios"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listarComoJugadorDevuelveElCatalogoSinFotoYConVideo() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());
        Ejercicio ejercicio = ejercicioConFotoYVideo();

        mvc.perform(get("/api/ejercicios").with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(ejercicio.getId())))
                .andExpect(jsonPath("$[*].nombre", hasItem(ejercicio.getNombre())))
                .andExpect(jsonPath("$[*].video", hasItem("https://www.youtube.com/watch?v=dQw4w9WgXcQ")))
                .andExpect(jsonPath("$[*].foto").doesNotExist());
    }

    // ---------- GET /api/ejercicios/{id} ----------

    @Test
    void obtenerDevuelveElEjercicioSinFotoYConVideo() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());
        Ejercicio ejercicio = ejercicioConFotoYVideo();

        mvc.perform(get("/api/ejercicios/{id}", ejercicio.getId()).with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ejercicio.getId()))
                .andExpect(jsonPath("$.nombre").value(ejercicio.getNombre()))
                .andExpect(jsonPath("$.tipo").value("P"))
                .andExpect(jsonPath("$.video").value("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
                .andExpect(jsonPath("$.foto").doesNotExist());
    }

    @Test
    void obtenerInexistenteDa404() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());

        mvc.perform(get("/api/ejercicios/{id}", Integer.MAX_VALUE).with(conCredenciales(jugador)))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404));
    }

    // ---------- POST /api/ejercicios ----------

    @Test
    void crearComoEntrenadorDa201() throws Exception {
        Usuario entrenador = datos.entrenador();

        mvc.perform(post("/api/ejercicios").with(conCredenciales(entrenador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(nuevoEjercicio("  Sentadilla búlgara T5  ", " P ")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.nombre").value("Sentadilla búlgara T5"))
                .andExpect(jsonPath("$.tipo").value("P"))
                .andExpect(jsonPath("$.activo").value(true))
                .andExpect(jsonPath("$.creadoPorId").value(entrenador.getId()));

        assertThat(ejercicios.existsByNombreIgnoreCase("Sentadilla búlgara T5")).isTrue();
    }

    @Test
    void crearComoAdminDa201ConElAdminComoCreador() throws Exception {
        Usuario admin = admin();

        mvc.perform(post("/api/ejercicios").with(conCredenciales(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(nuevoEjercicio("Remo del admin T35", "P")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.creadoPorId").value(admin.getId()));
    }

    @Test
    void crearConDatosInvalidosDa400() throws Exception {
        Usuario entrenador = datos.entrenador();

        mvc.perform(post("/api/ejercicios").with(conCredenciales(entrenador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(nuevoEjercicio("Sentadilla", "  ")))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Completa el nombre y el tipo del ejercicio."));

        mvc.perform(post("/api/ejercicios").with(conCredenciales(entrenador))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void crearConNombreRepetidoDa409SinDistinguirMayusculas() throws Exception {
        Usuario entrenador = datos.entrenador();
        Ejercicio existente = datos.ejercicio("WU");

        mvc.perform(post("/api/ejercicios").with(conCredenciales(entrenador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(nuevoEjercicio(existente.getNombre().toUpperCase(), "P")))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void crearComoJugadorDa403() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());

        mvc.perform(post("/api/ejercicios").with(conCredenciales(jugador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(nuevoEjercicio("Ejercicio de jugador T5", "P")))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        assertThat(ejercicios.existsByNombreIgnoreCase("Ejercicio de jugador T5")).isFalse();
    }

    // ---------- Catálogo activo ----------

    @Test
    void elListadoMuestraSoloLosActivosSalvoConIncluirInactivos() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());
        Ejercicio activo = datos.ejercicio("P");
        Ejercicio desactivado = datos.ejercicio("P");
        mvc.perform(post("/api/ejercicios/{id}/desactivar", desactivado.getId()).with(conCredenciales(admin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));

        mvc.perform(get("/api/ejercicios").with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(activo.getId())))
                .andExpect(jsonPath("$[*].id", not(hasItem(desactivado.getId()))));
        mvc.perform(get("/api/ejercicios").param("incluirInactivos", "true").with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(activo.getId())))
                .andExpect(jsonPath("$[*].id", hasItem(desactivado.getId())));
        mvc.perform(get("/api/ejercicios/{id}", desactivado.getId()).with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false))
                .andExpect(jsonPath("$.creadoPorId").value(nullValue()));
    }

    // ---------- PUT /api/ejercicios/{id} ----------

    @Test
    void elCreadorEditaNombreYTipo() throws Exception {
        Usuario entrenador = datos.entrenador();
        int id = crearComo(entrenador, "Remo T35");

        mvc.perform(editar(id, "  Remo con barra T35 ", " PLIO ").with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.nombre").value("Remo con barra T35"))
                .andExpect(jsonPath("$.tipo").value("PLIO"))
                .andExpect(jsonPath("$.creadoPorId").value(entrenador.getId()));
        // Su propio nombre, con otras mayúsculas, no choca.
        mvc.perform(editar(id, "REMO CON BARRA T35", "P").with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("REMO CON BARRA T35"));

        bajarALaBase();
        Ejercicio leido = ejercicios.findById(id).orElseThrow();
        assertThat(leido.getNombre()).isEqualTo("REMO CON BARRA T35");
        assertThat(leido.getTipo()).isEqualTo("P");
    }

    @Test
    void elAdminEditaCualquieraTambienUnoInicialODesactivado() throws Exception {
        Usuario admin = admin();
        int deEntrenador = crearComo(datos.entrenador(), "Remo T35");
        Ejercicio inicial = datos.ejercicio("P");
        mvc.perform(post("/api/ejercicios/{id}/desactivar", inicial.getId()).with(conCredenciales(admin)))
                .andExpect(status().isOk());

        mvc.perform(editar(deEntrenador, "Remo editado T35", "P").with(conCredenciales(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Remo editado T35"));
        mvc.perform(editar(inicial.getId(), "Inicial editado T35", "WU").with(conCredenciales(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Inicial editado T35"))
                .andExpect(jsonPath("$.activo").value(false));
    }

    @Test
    void otroEntrenadorUnJugadorOUnEntrenadorSobreUnInicialReciben403SinCambios() throws Exception {
        Usuario creador = datos.entrenador();
        Usuario otro = datos.entrenador();
        Usuario jugador = datos.jugadorDe(creador);
        int id = crearComo(creador, "Remo T35");
        Ejercicio inicial = datos.ejercicio("P");

        for (Usuario usuario : List.of(otro, jugador)) {
            mvc.perform(editar(id, "Cambiado T35", "P").with(conCredenciales(usuario)))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        }
        mvc.perform(editar(inicial.getId(), "Cambiado T35", "P").with(conCredenciales(creador)))
                .andExpect(status().isForbidden());

        bajarALaBase();
        assertThat(ejercicios.findById(id).orElseThrow().getNombre()).isEqualTo("Remo T35");
        assertThat(ejercicios.findById(inicial.getId()).orElseThrow().getNombre()).isEqualTo(inicial.getNombre());
    }

    @Test
    void editarConDatosInvalidosNombreAjenoOInexistenteDa400409Y404() throws Exception {
        Usuario entrenador = datos.entrenador();
        int id = crearComo(entrenador, "Remo T35");
        Ejercicio otro = datos.ejercicio("WU");

        mvc.perform(editar(id, "Remo T35", " ").with(conCredenciales(entrenador)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Completa el nombre y el tipo del ejercicio."));
        mvc.perform(editar(id, otro.getNombre().toLowerCase(), "P").with(conCredenciales(entrenador)))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        mvc.perform(editar(Integer.MAX_VALUE, "Nada T35", "P").with(conCredenciales(entrenador)))
                .andExpect(status().isNotFound());

        bajarALaBase();
        assertThat(ejercicios.findById(id).orElseThrow().getNombre()).isEqualTo("Remo T35");
    }

    // ---------- Videos de YouTube (T87, decisión 129) ----------

    @Test
    void crearEditarYBorrarVideoDeYoutubeYRechazarInvalidosOAjeno() throws Exception {
        Usuario creador = datos.entrenador();
        Usuario otro = datos.entrenador();
        Usuario jugador = datos.jugadorDe(creador);

        String creadoJson = mvc.perform(post("/api/ejercicios").with(conCredenciales(creador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nuevoEjercicioConVideo("Arranque video T87", "P",
                                "https://youtu.be/dQw4w9WgXcQ?t=15&end=45")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.video").value("https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=15&end=45"))
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(creadoJson, "$.id");

        mvc.perform(put("/api/ejercicios/{id}", id).with(conCredenciales(creador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nuevoEjercicioConVideo("Arranque video T87", "P",
                                "https://www.youtube.com/shorts/AbCdEf_12-3?start=10")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.video").value("https://www.youtube.com/watch?v=AbCdEf_12-3&start=10"));

        for (Usuario usuario : List.of(otro, jugador)) {
            mvc.perform(put("/api/ejercicios/{id}", id).with(conCredenciales(usuario))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(nuevoEjercicioConVideo("Arranque video T87", "P",
                                    "https://www.youtube.com/watch?v=dQw4w9WgXcQ")))
                    .andExpect(status().isForbidden());
        }

        mvc.perform(put("/api/ejercicios/{id}", id).with(conCredenciales(creador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nuevoEjercicioConVideo("Arranque video T87", "P", "https://vimeo.com/123")))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        mvc.perform(post("/api/ejercicios").with(conCredenciales(creador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nuevoEjercicioConVideo("Otro video T87", "P",
                                "https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=30&end=20")))
                .andExpect(status().isBadRequest());

        mvc.perform(put("/api/ejercicios/{id}", id).with(conCredenciales(creador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nuevoEjercicioConVideo("Arranque video T87", "P", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.video").value(nullValue()));

        bajarALaBase();
        assertThat(ejercicios.findById(id).orElseThrow().getVideo()).isNull();
    }

    // ---------- DELETE /api/ejercicios/{id} ----------

    @Test
    void elCreadorOElAdminBorranUnEjercicioSinUso() throws Exception {
        Usuario entrenador = datos.entrenador();
        int propio = crearComo(entrenador, "Remo T35");
        Ejercicio inicial = datos.ejercicio("P");

        mvc.perform(delete("/api/ejercicios/{id}", propio).with(conCredenciales(entrenador)))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/ejercicios/{id}", inicial.getId()).with(conCredenciales(admin())))
                .andExpect(status().isNoContent());

        bajarALaBase();
        assertThat(ejercicios.existsById(propio)).isFalse();
        assertThat(ejercicios.existsById(inicial.getId())).isFalse();
        mvc.perform(get("/api/ejercicios/{id}", propio).with(conCredenciales(entrenador)))
                .andExpect(status().isNotFound());
    }

    @Test
    void otroEntrenadorUnJugadorOUnInexistenteDan403Y404SinBorrar() throws Exception {
        Usuario creador = datos.entrenador();
        int id = crearComo(creador, "Remo T35");
        Ejercicio inicial = datos.ejercicio("P");

        for (Usuario usuario : List.of(datos.entrenador(), datos.jugadorDe(creador))) {
            mvc.perform(delete("/api/ejercicios/{id}", id).with(conCredenciales(usuario)))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(delete("/api/ejercicios/{id}", inicial.getId()).with(conCredenciales(creador)))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/ejercicios/{id}", Integer.MAX_VALUE).with(conCredenciales(creador)))
                .andExpect(status().isNotFound());

        bajarALaBase();
        assertThat(ejercicios.existsById(id)).isTrue();
        assertThat(ejercicios.existsById(inicial.getId())).isTrue();
    }

    // Usado (decisión 80): en una plantilla (como ejercicio o base), en un plan
    // asignado, en un resultado o en un RM. No se borra (409); se desactiva y
    // la plantilla lo sigue mostrando.
    @Test
    void unEjercicioUsadoNoSeBorraYSeDesactiva() throws Exception {
        Usuario admin = admin();
        Usuario entrenador = datos.entrenador();
        Usuario jugador = datos.jugadorDe(entrenador);
        Ejercicio delDia = datos.ejercicio("P");
        Ejercicio base = datos.ejercicio("P");
        Ejercicio enElPlan = datos.ejercicio("P");
        Ejercicio enUnResultado = datos.ejercicio("P");
        Ejercicio enUnRM = datos.ejercicio("P");

        // Plantilla con delDia y una serie en % de base.
        int plantilla = plantilla(entrenador, """
                {"ejercicioId": %d, "series": [
                  {"tipoCarga": "PORCENTAJE_RM", "porcentaje": 70, "repeticiones": 5, "ejercicioBaseId": %d}]}
                """.formatted(delDia.getId(), base.getId()));
        // enElPlan queda solo en un plan: se asigna y se borra la plantilla.
        int otraPlantilla = plantilla(entrenador, "{\"ejercicioId\": " + enElPlan.getId() + ", \"series\": []}");
        asignar(entrenador, otraPlantilla, jugador);
        mvc.perform(delete("/api/plantillas/{id}", otraPlantilla).with(conCredenciales(entrenador)))
                .andExpect(status().isNoContent());
        // enUnResultado queda solo en un resultado: se registra y se quita del plan.
        int conResultado = plantilla(entrenador, "{\"ejercicioId\": " + enUnResultado.getId() + ", \"series\": "
                + "[{\"tipoCarga\": \"KILOS_FIJOS\", \"kilos\": 50, \"repeticiones\": 5}]}");
        int plan = asignar(entrenador, conResultado, jugador);
        mvc.perform(delete("/api/plantillas/{id}", conResultado).with(conCredenciales(entrenador)))
                .andExpect(status().isNoContent());
        String rutaPlan = "/api/jugadores/" + jugador.getId() + "/planes/" + plan;
        String json = mvc.perform(get(rutaPlan).with(conCredenciales(jugador)))
                .andReturn().getResponse().getContentAsString();
        int ejercicioDelPlan = JsonPath.read(json, "$.semanas[0].dias[0].ejercicios[0].id");
        int serie = JsonPath.read(json, "$.semanas[0].dias[0].ejercicios[0].series[0].id");
        mvc.perform(post(rutaPlan + "/series/" + serie + "/resultado").with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": 50, \"repeticiones\": 5}"))
                .andExpect(status().isCreated());
        bajarALaBase();
        mvc.perform(delete(rutaPlan + "/ejercicios/" + ejercicioDelPlan).with(conCredenciales(entrenador)))
                .andExpect(status().isOk());
        mvc.perform(post("/api/jugadores/" + jugador.getId() + "/rm").with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ejercicioId\": " + enUnRM.getId() + ", \"peso\": 100}"))
                .andExpect(status().isCreated());
        bajarALaBase();

        for (Ejercicio usado : List.of(delDia, base, enElPlan, enUnResultado, enUnRM)) {
            mvc.perform(delete("/api/ejercicios/{id}", usado.getId()).with(conCredenciales(admin)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail")
                            .value("El ejercicio está en uso: no se puede borrar, solo desactivar."));
            mvc.perform(post("/api/ejercicios/{id}/desactivar", usado.getId()).with(conCredenciales(admin)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.activo").value(false));
        }
        bajarALaBase();

        assertThat(ejercicios.findAllById(List.of(delDia.getId(), base.getId(), enElPlan.getId(),
                enUnResultado.getId(), enUnRM.getId()))).hasSize(5).noneMatch(Ejercicio::isActivo);
        mvc.perform(get("/api/plantillas/{id}", plantilla).with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].ejercicioId").value(delDia.getId()))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series[0].ejercicioBaseId")
                        .value(base.getId()));
        mvc.perform(get("/api/jugadores/" + jugador.getId() + "/progreso/ejercicios/" + enUnResultado.getId())
                        .with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cantidadSeries").value(1));
    }

    // Plantilla de una semana con el día 1 y ese ejercicio. Devuelve su id.
    private int plantilla(Usuario entrenador, String ejercicio) throws Exception {
        String json = mvc.perform(post("/api/plantillas").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"T35\", \"semanas\": [{\"dias\": [{\"numero\": 1, \"ejercicios\": ["
                                + ejercicio + "]}]}]}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    // Asigna la plantilla al jugador desde hoy. Devuelve el id del plan.
    private int asignar(Usuario entrenador, int plantilla, Usuario jugador) throws Exception {
        String json = mvc.perform(post("/api/plantillas/{id}/asignaciones", plantilla)
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jugadorIds\": [" + jugador.getId() + "], \"fechaInicio\": \""
                                + LocalDate.now(clock) + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        bajarALaBase();
        return JsonPath.read(json, "$[0].id");
    }

    // ---------- POST /api/ejercicios/{id}/desactivar y /reactivar ----------

    @Test
    void elAdminDesactivaYReactivaYRepetirNoCambiaNada() throws Exception {
        Usuario admin = admin();
        int id = crearComo(datos.entrenador(), "Remo T35");

        for (int vez = 0; vez < 2; vez++) {
            mvc.perform(post("/api/ejercicios/{id}/desactivar", id).with(conCredenciales(admin)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(id))
                    .andExpect(jsonPath("$.activo").value(false));
        }
        for (int vez = 0; vez < 2; vez++) {
            mvc.perform(post("/api/ejercicios/{id}/reactivar", id).with(conCredenciales(admin)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.activo").value(true));
        }
    }

    @Test
    void elCreadorOtroEntrenadorYUnJugadorReciben403AlDesactivarOReactivar() throws Exception {
        Usuario creador = datos.entrenador();
        int id = crearComo(creador, "Remo T35");

        for (Usuario usuario : List.of(creador, datos.entrenador(), datos.jugadorDe(creador))) {
            for (String accion : List.of("desactivar", "reactivar")) {
                mvc.perform(post("/api/ejercicios/{id}/" + accion, id).with(conCredenciales(usuario)))
                        .andExpect(status().isForbidden())
                        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
            }
        }
        bajarALaBase();
        assertThat(ejercicios.findById(id).orElseThrow().isActivo()).isTrue();
    }

    @Test
    void desactivarOReactivarUnInexistenteDa404() throws Exception {
        Usuario admin = admin();
        for (String accion : List.of("desactivar", "reactivar")) {
            mvc.perform(post("/api/ejercicios/{id}/" + accion, Integer.MAX_VALUE).with(conCredenciales(admin)))
                    .andExpect(status().isNotFound());
        }
    }

    // ---------- POST /api/ejercicios/{id}/unificar ----------

    private MockHttpServletRequestBuilder unificar(int duplicado, String cuerpo) {
        return post("/api/ejercicios/{id}/unificar", duplicado)
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo);
    }

    private MockHttpServletRequestBuilder unificar(int duplicado, int queda) {
        return unificar(duplicado, "{\"ejercicioId\": " + queda + "}");
    }

    // Decisión 81: plantillas, planes, resultados y RM del duplicado pasan al
    // que queda, con peso, repeticiones y fechas sin cambios. Los kilos del
    // plan salen del RM vigente del historial junto (decisión 28) y el progreso
    // del que queda incluye el resultado del duplicado.
    @Test
    void elAdminUnificaYTodoPasaAlQueQueda() throws Exception {
        Usuario admin = admin();
        Usuario entrenador = datos.entrenador();
        Usuario jugador = datos.jugadorDe(entrenador);
        int duplicado = crearComo(entrenador, "Sentadilla duplicada T36");
        Ejercicio queda = datos.ejercicio("P");
        LocalDate hoy = LocalDate.now(clock);

        int plantilla = plantilla(entrenador, """
                {"ejercicioId": %d, "series": [
                  {"tipoCarga": "PORCENTAJE_RM", "porcentaje": 50, "repeticiones": 5, "ejercicioBaseId": %d},
                  {"tipoCarga": "KILOS_FIJOS", "kilos": 60, "repeticiones": 5}]}
                """.formatted(duplicado, duplicado));
        int plan = asignar(entrenador, plantilla, jugador);
        String rutaPlan = "/api/jugadores/" + jugador.getId() + "/planes/" + plan;
        String json = mvc.perform(get(rutaPlan).with(conCredenciales(jugador)))
                .andReturn().getResponse().getContentAsString();
        int serieFija = JsonPath.read(json, "$.semanas[0].dias[0].ejercicios[0].series[1].id");
        mvc.perform(post(rutaPlan + "/series/" + serieFija + "/resultado").with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": 62.5, \"repeticiones\": 4}"))
                .andExpect(status().isCreated());
        // RM en los dos: el del duplicado es el más reciente.
        String rutaRM = "/api/jugadores/" + jugador.getId() + "/rm";
        mvc.perform(post(rutaRM).with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ejercicioId\": " + duplicado + ", \"peso\": 100, \"fecha\": \"" + hoy + "\"}"))
                .andExpect(status().isCreated());
        mvc.perform(post(rutaRM).with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ejercicioId\": " + queda.getId() + ", \"peso\": 80, \"fecha\": \""
                                + hoy.minusDays(1) + "\"}"))
                .andExpect(status().isCreated());
        bajarALaBase();

        mvc.perform(unificar(duplicado, queda.getId()).with(conCredenciales(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ejercicio.id").value(queda.getId()))
                .andExpect(jsonPath("$.ejercicio.nombre").value(queda.getNombre()))
                .andExpect(jsonPath("$.ejercicio.activo").value(true))
                .andExpect(jsonPath("$.ejercicio.creadoPorId").value(nullValue()))
                .andExpect(jsonPath("$.ejerciciosPlantilla").value(1))
                .andExpect(jsonPath("$.seriesPlantilla").value(1))
                .andExpect(jsonPath("$.ejerciciosPlan").value(1))
                .andExpect(jsonPath("$.seriesPlan").value(1))
                .andExpect(jsonPath("$.resultados").value(1))
                .andExpect(jsonPath("$.rm").value(1));
        bajarALaBase();

        // El duplicado queda desactivado, con su nombre y su creador.
        mvc.perform(get("/api/ejercicios/{id}", duplicado).with(conCredenciales(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Sentadilla duplicada T36"))
                .andExpect(jsonPath("$.activo").value(false))
                .andExpect(jsonPath("$.creadoPorId").value(entrenador.getId()));
        assertThat(ejercicios.estaUsado(duplicado)).isFalse();
        mvc.perform(get("/api/plantillas/{id}", plantilla).with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].ejercicioId").value(queda.getId()))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series[0].ejercicioBaseId")
                        .value(queda.getId()));
        String ejercicioDelPlan = "$.semanas[0].dias[0].ejercicios[0]";
        mvc.perform(get(rutaPlan).with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath(ejercicioDelPlan + ".ejercicioId").value(queda.getId()))
                .andExpect(jsonPath(ejercicioDelPlan + ".series[0].ejercicioBaseId").value(queda.getId()))
                .andExpect(jsonPath(ejercicioDelPlan + ".series[0].kilos").value(50.0))
                .andExpect(jsonPath(ejercicioDelPlan + ".series[1].kilos").value(60.0))
                .andExpect(jsonPath(ejercicioDelPlan + ".series[1].resultado.peso").value(62.5))
                .andExpect(jsonPath(ejercicioDelPlan + ".series[1].resultado.repeticiones").value(4))
                .andExpect(jsonPath(ejercicioDelPlan + ".series[1].resultado.fecha").value(hoy.toString()));
        mvc.perform(get("/api/jugadores/" + jugador.getId() + "/progreso/ejercicios/" + queda.getId())
                        .with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cantidadSeries").value(1))
                .andExpect(jsonPath("$.pesoMaximo").value(62.5));
        String rms = mvc.perform(get(rutaRM).with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String delQueQueda = "$[?(@.ejercicioId == " + queda.getId() + ")]";
        assertThat(JsonPath.<List<Object>>read(rms, delQueQueda + ".vigente.peso")).containsExactly(100.0);
        assertThat(JsonPath.<List<Object>>read(rms, delQueQueda + ".historial[*].peso")).containsExactly(100.0, 80.0);
        assertThat(JsonPath.<List<Object>>read(rms, delQueQueda + ".historial[*].fecha"))
                .containsExactly(hoy.toString(), hoy.minusDays(1).toString());
        assertThat(JsonPath.<List<Object>>read(rms, "$[?(@.ejercicioId == " + duplicado + ")]")).isEmpty();
    }

    // Un duplicado sin uso y ya desactivado también se unifica: sigue
    // desactivado y no cambia ninguna fila.
    @Test
    void unDuplicadoYaDesactivadoSeUnificaSinFilas() throws Exception {
        Usuario admin = admin();
        Ejercicio duplicado = datos.ejercicio("P");
        Ejercicio queda = datos.ejercicio("P");
        mvc.perform(post("/api/ejercicios/{id}/desactivar", duplicado.getId()).with(conCredenciales(admin)))
                .andExpect(status().isOk());

        mvc.perform(unificar(duplicado.getId(), queda.getId()).with(conCredenciales(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ejercicio.id").value(queda.getId()))
                .andExpect(jsonPath("$.ejerciciosPlantilla").value(0))
                .andExpect(jsonPath("$.rm").value(0));

        bajarALaBase();
        assertThat(ejercicios.findById(duplicado.getId()).orElseThrow().isActivo()).isFalse();
        assertThat(ejercicios.findById(queda.getId()).orElseThrow().isActivo()).isTrue();
    }

    @Test
    void soloElAdminUnificaYLosDemasReciben403SinCambios() throws Exception {
        Usuario creador = datos.entrenador();
        Usuario jugador = datos.jugadorDe(creador);
        int duplicado = crearComo(creador, "Remo duplicado T36");
        Ejercicio queda = datos.ejercicio("P");
        mvc.perform(post("/api/jugadores/" + jugador.getId() + "/rm").with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ejercicioId\": " + duplicado + ", \"peso\": 100}"))
                .andExpect(status().isCreated());

        for (Usuario usuario : List.of(creador, datos.entrenador(), jugador)) {
            mvc.perform(unificar(duplicado, queda.getId()).with(conCredenciales(usuario)))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        }

        bajarALaBase();
        assertThat(ejercicios.findById(duplicado).orElseThrow().isActivo()).isTrue();
        mvc.perform(get("/api/jugadores/" + jugador.getId() + "/rm").with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].ejercicioId", hasItem(duplicado)))
                .andExpect(jsonPath("$[*].ejercicioId", not(hasItem(queda.getId()))));
    }

    @Test
    void unificarConDatosInvalidosInexistenteOElQueQuedaDesactivadoDa400404Y409() throws Exception {
        Usuario admin = admin();
        Ejercicio duplicado = datos.ejercicio("P");
        Ejercicio queda = datos.ejercicio("P");
        mvc.perform(post("/api/ejercicios/{id}/desactivar", queda.getId()).with(conCredenciales(admin)))
                .andExpect(status().isOk());

        mvc.perform(unificar(duplicado.getId(), "{}").with(conCredenciales(admin)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Indica el ejercicio que queda."));
        mvc.perform(unificar(duplicado.getId(), duplicado.getId()).with(conCredenciales(admin)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Un ejercicio no se unifica consigo mismo."));
        mvc.perform(unificar(Integer.MAX_VALUE, duplicado.getId()).with(conCredenciales(admin)))
                .andExpect(status().isNotFound());
        mvc.perform(unificar(duplicado.getId(), Integer.MAX_VALUE).with(conCredenciales(admin)))
                .andExpect(status().isNotFound());
        mvc.perform(unificar(duplicado.getId(), queda.getId()).with(conCredenciales(admin)))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("El ejercicio que queda está desactivado."));

        bajarALaBase();
        assertThat(ejercicios.findById(duplicado.getId()).orElseThrow().isActivo()).isTrue();
    }

    // ---------- Duplicados (T82) ----------

    // El catálogo inicial puede traerlo ya; si no, lo guarda.
    private Ejercicio existente(String nombre) {
        return ejercicios.findAll().stream()
                .filter(e -> e.getNombre().equals(nombre))
                .findFirst()
                .orElseGet(() -> ejercicios.save(new Ejercicio(nombre, "P")));
    }

    @Test
    void elMismoNombreEscritoDeOtraFormaDa409AlCrearYAlEditarConElNombreDelQueExiste() throws Exception {
        Usuario entrenador = datos.entrenador();
        existente("ARRANQUE DE FUERZA");
        int id = crearComo(entrenador, "Remo T82");

        mvc.perform(post("/api/ejercicios").with(conCredenciales(entrenador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(nuevoEjercicio("ARRANQUE DE FZA", "P")))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Ya existe un ejercicio con ese nombre: ARRANQUE DE FUERZA."));
        mvc.perform(editar(id, "Arranque de fza", "P").with(conCredenciales(entrenador)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ya existe un ejercicio con ese nombre: ARRANQUE DE FUERZA."));

        bajarALaBase();
        assertThat(ejercicios.findById(id).orElseThrow().getNombre()).isEqualTo("Remo T82");
    }

    @Test
    void loQueSoloSePareceSeAvisaEnSimilaresYNoBloquea() throws Exception {
        Usuario entrenador = datos.entrenador();
        Ejercicio arranque = existente("ARRANQUE DE FUERZA");

        mvc.perform(get("/api/ejercicios/similares").param("nombre", "ATRANQUE DE FZA")
                        .with(conCredenciales(datos.jugadorDe(entrenador))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(arranque.getId()))
                .andExpect(jsonPath("$[0].nombre").value("ARRANQUE DE FUERZA"))
                .andExpect(jsonPath("$[0].tipo").value(arranque.getTipo()))
                .andExpect(jsonPath("$[0].puntaje").value(org.hamcrest.Matchers.both(
                        org.hamcrest.Matchers.greaterThanOrEqualTo(90)).and(org.hamcrest.Matchers.lessThan(100))))
                .andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.lessThanOrEqualTo(5)));
        mvc.perform(get("/api/ejercicios/similares").with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        crearComo(entrenador, "ATRANQUE DE FUERZA");
    }

    @Test
    void elAdminVeLosPosiblesDuplicadosActivosYLosDemasReciben403() throws Exception {
        Usuario admin = admin();
        // Dos que ya coincidían antes de la regla: se guardan sin pasar por la API.
        Ejercicio remo = ejercicios.save(new Ejercicio("Remo con barra T82", "P"));
        Ejercicio remos = ejercicios.save(new Ejercicio("REMOS C/BARRA T82", "P"));
        Ejercicio desactivado = ejercicios.save(new Ejercicio("Remo c barra T82", "P"));
        desactivado.setActivo(false);
        bajarALaBase();

        String json = mvc.perform(get("/api/ejercicios/duplicados").with(conCredenciales(admin)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        int grupos = JsonPath.read(json, "$.length()");
        int i = 0;
        while (!JsonPath.<List<Integer>>read(json, "$[" + i + "].ejercicios[*].id").contains(remo.getId())) {
            i++;
            assertThat(i).as("grupo con el remo").isLessThan(grupos);
        }
        assertThat(JsonPath.<List<Integer>>read(json, "$[" + i + "].ejercicios[*].id"))
                .containsExactlyInAnyOrder(remo.getId(), remos.getId());
        assertThat(JsonPath.<Integer>read(json, "$[" + i + "].puntaje")).isEqualTo(100);

        Usuario entrenador = datos.entrenador();
        for (Usuario usuario : List.of(entrenador, datos.jugadorDe(entrenador))) {
            mvc.perform(get("/api/ejercicios/duplicados").with(conCredenciales(usuario)))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        }
    }

    @Test
    void lasOperacionesNuevasSinTokenDan401() throws Exception {
        mvc.perform(get("/api/ejercicios/similares").param("nombre", "Remo")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/ejercicios/duplicados")).andExpect(status().isUnauthorized());
        mvc.perform(editar(1, "X", "P")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/ejercicios/1")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/ejercicios/1/desactivar")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/ejercicios/1/reactivar")).andExpect(status().isUnauthorized());
        mvc.perform(unificar(1, 2)).andExpect(status().isUnauthorized());
    }

    // ---------- RM base y RM estimado (T96, decisión 137) ----------

    @Test
    void rmBaseYEstimadoSeCreanEditanValidanYBloqueanBorrado() throws Exception {
        Usuario admin = admin();
        Usuario entrenador = datos.entrenador();
        int arranque = crearComo(entrenador, "Arranque T96");
        int sentadilla = crearComo(entrenador, "Sentadilla T96");

        String creado = mvc.perform(post("/api/ejercicios").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "Tirón T96", "tipo": "P", "rmBaseId": %d,
                                 "rmEstimadoDeId": %d, "rmEstimadoPorcentaje": 80}
                                """.formatted(arranque, sentadilla)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rmBaseId").value(arranque))
                .andExpect(jsonPath("$.rmBaseNombre").value("Arranque T96"))
                .andExpect(jsonPath("$.rmEstimadoDeId").value(sentadilla))
                .andExpect(jsonPath("$.rmEstimadoDeNombre").value("Sentadilla T96"))
                .andExpect(jsonPath("$.rmEstimadoPorcentaje").value(80.0))
                .andReturn().getResponse().getContentAsString();
        int tiron = JsonPath.read(creado, "$.id");
        bajarALaBase();

        // Auto-referencia, par incompleto y porcentaje fuera de (0, 200] -> 400
        mvc.perform(put("/api/ejercicios/{id}", tiron).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Tirón T96\", \"tipo\": \"P\", \"rmBaseId\": " + tiron + "}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/ejercicios").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Malo 1\", \"tipo\": \"P\", \"rmEstimadoDeId\": " + sentadilla + "}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/ejercicios").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Malo 2\", \"tipo\": \"P\", \"rmEstimadoDeId\": "
                                + sentadilla + ", \"rmEstimadoPorcentaje\": 201}"))
                .andExpect(status().isBadRequest());

        // Referenciado inexistente -> 404
        mvc.perform(post("/api/ejercicios").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Malo 3\", \"tipo\": \"P\", \"rmBaseId\": 999999}"))
                .andExpect(status().isNotFound());

        // Referenciado usado en rm_base_id o rm_estimado_de_id no se puede borrar -> 409
        mvc.perform(delete("/api/ejercicios/{id}", arranque).with(conCredenciales(entrenador)))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/ejercicios/{id}", sentadilla).with(conCredenciales(entrenador)))
                .andExpect(status().isConflict());

        // Desactivar arranque -> 409 al crear otro apuntando a él, pero PUT de tiron conservando el mismo pasa.
        mvc.perform(post("/api/ejercicios/{id}/desactivar", arranque).with(conCredenciales(admin)))
                .andExpect(status().isOk());
        mvc.perform(post("/api/ejercicios").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Otro T96\", \"tipo\": \"P\", \"rmBaseId\": " + arranque + "}"))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/ejercicios/{id}", tiron).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "Tirón T96", "tipo": "P", "rmBaseId": %d,
                                 "rmEstimadoDeId": %d, "rmEstimadoPorcentaje": 85}
                                """.formatted(arranque, sentadilla)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rmBaseId").value(arranque))
                .andExpect(jsonPath("$.rmEstimadoPorcentaje").value(85.0));

        // Editar sin los campos los borra.
        mvc.perform(put("/api/ejercicios/{id}", tiron).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Tirón T96\", \"tipo\": \"P\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rmBaseId").value(nullValue()))
                .andExpect(jsonPath("$.rmEstimadoDeId").value(nullValue()))
                .andExpect(jsonPath("$.rmEstimadoPorcentaje").value(nullValue()));
    }

    @Test
    void unificarPasaRmBaseYEstimadoDeYEvitaAutoReferenciaSiQuedaApuntabaAlDuplicado() throws Exception {
        Usuario admin = admin();
        Usuario entrenador = datos.entrenador();
        int duplicado = crearComo(entrenador, "Arranque dup T96");
        int queda = crearComo(entrenador, "Arranque queda T96");
        int conBase = crearComo(entrenador, "Tirón T96 unif");
        int conEstimado = crearComo(entrenador, "Colgado T96 unif");

        mvc.perform(put("/api/ejercicios/{id}", queda).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "Arranque queda T96", "tipo": "P", "rmBaseId": %d,
                                 "rmEstimadoDeId": %d, "rmEstimadoPorcentaje": 75}
                                """.formatted(duplicado, duplicado)))
                .andExpect(status().isOk());
        mvc.perform(put("/api/ejercicios/{id}", conBase).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Tirón T96 unif\", \"tipo\": \"P\", \"rmBaseId\": " + duplicado + "}"))
                .andExpect(status().isOk());
        mvc.perform(put("/api/ejercicios/{id}", conEstimado).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "Colgado T96 unif", "tipo": "P",
                                 "rmEstimadoDeId": %d, "rmEstimadoPorcentaje": 80}
                                """.formatted(duplicado)))
                .andExpect(status().isOk());
        bajarALaBase();

        mvc.perform(unificar(duplicado, queda).with(conCredenciales(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ejercicio.rmBaseId").value(nullValue()))
                .andExpect(jsonPath("$.ejercicio.rmEstimadoDeId").value(nullValue()))
                .andExpect(jsonPath("$.ejercicio.rmEstimadoPorcentaje").value(nullValue()));

        bajarALaBase();
        Ejercicio quedaActual = ejercicios.findById(queda).orElseThrow();
        assertThat(quedaActual.getRmBase()).isNull();
        assertThat(quedaActual.getRmEstimadoDe()).isNull();
        assertThat(quedaActual.getRmEstimadoPorcentaje()).isNull();
        assertThat(ejercicios.findById(conBase).orElseThrow().getRmBase().getId()).isEqualTo(queda);
        Ejercicio colgadoActual = ejercicios.findById(conEstimado).orElseThrow();
        assertThat(colgadoActual.getRmEstimadoDe().getId()).isEqualTo(queda);
        assertThat(colgadoActual.getRmEstimadoPorcentaje()).isEqualTo(80.0);
    }
}
