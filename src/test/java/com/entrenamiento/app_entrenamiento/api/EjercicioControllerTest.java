package com.entrenamiento.app_entrenamiento.api;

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

// Catálogo de ejercicios (sección 5, decisiones 18, 20, 21, 50 y 80).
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

    private Ejercicio ejercicioConFotoYVideo() {
        Ejercicio ejercicio = datos.ejercicio("P");
        ejercicio.setFoto("foto.jpg");
        ejercicio.setVideo("https://video.test");
        return ejercicios.save(ejercicio);
    }

    // ---------- GET /api/ejercicios ----------

    @Test
    void listarSinCredencialesDa401() throws Exception {
        mvc.perform(get("/api/ejercicios"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listarComoJugadorDevuelveElCatalogoSinFotoNiVideo() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());
        Ejercicio ejercicio = ejercicioConFotoYVideo();

        mvc.perform(get("/api/ejercicios").with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(ejercicio.getId())))
                .andExpect(jsonPath("$[*].nombre", hasItem(ejercicio.getNombre())))
                .andExpect(jsonPath("$[*].foto").doesNotExist())
                .andExpect(jsonPath("$[*].video").doesNotExist());
    }

    // ---------- GET /api/ejercicios/{id} ----------

    @Test
    void obtenerDevuelveElEjercicioSinFotoNiVideo() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());
        Ejercicio ejercicio = ejercicioConFotoYVideo();

        mvc.perform(get("/api/ejercicios/{id}", ejercicio.getId()).with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ejercicio.getId()))
                .andExpect(jsonPath("$.nombre").value(ejercicio.getNombre()))
                .andExpect(jsonPath("$.tipo").value("P"))
                .andExpect(jsonPath("$.foto").doesNotExist())
                .andExpect(jsonPath("$.video").doesNotExist());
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

    @Test
    void lasOperacionesNuevasSinTokenDan401() throws Exception {
        mvc.perform(editar(1, "X", "P")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/ejercicios/1")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/ejercicios/1/desactivar")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/ejercicios/1/reactivar")).andExpect(status().isUnauthorized());
    }
}
