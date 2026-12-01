package com.entrenamiento.app_entrenamiento.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.PlantillaRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManager;

// Plantillas (sección 5, decisión 26): las crea y lee su entrenador; el ADMIN
// las lee; otro entrenador y un jugador reciben 403.
class PlantillaControllerTest extends ApiTest {

    private static final String RUTA = "/api/plantillas";

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    PlantillaRepository plantillas;

    @Autowired
    EjercicioRepository ejercicios;

    @Autowired
    EntityManager em;

    private Usuario entrenador;
    private Usuario otroEntrenador;
    private Usuario jugador;
    private Usuario admin;
    private Ejercicio sentadilla;
    private Ejercicio prensa;

    @BeforeEach
    void preparar() {
        entrenador = datos.entrenador();
        otroEntrenador = datos.entrenador();
        jugador = datos.jugadorDe(entrenador);
        admin = usuarios.save(new Usuario("Admin", "admin-plantillas@test", "x", Rol.ADMIN, true));
        sentadilla = datos.ejercicio("P");
        sentadilla.setVideo("https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=10");
        ejercicios.save(sentadilla);
        prensa = datos.ejercicio("P");
    }

    // Una semana con el día 1 (sentadilla con una serie de cada tipo y prensa
    // sin series) y el día 3 vacío; una segunda semana vacía.
    private String plantillaCompleta() {
        return """
                {"nombre": " Pretemporada ", "semanas": [
                  {"dias": [
                    {"numero": 1, "nombre": "Fuerza", "ejercicios": [
                      {"ejercicioId": %d, "observacion": "Bajar lento", "series": [
                        {"tipoCarga": "PORCENTAJE_RM", "porcentaje": 75, "repeticiones": 8},
                        {"tipoCarga": "PORCENTAJE_RM", "porcentaje": 80, "repeticiones": 6, "ejercicioBaseId": %d},
                        {"tipoCarga": "KILOS_FIJOS", "kilos": 40, "repeticiones": 5, "repeticionesParte2": 3},
                        {"tipoCarga": "SIN_CARGA", "segundos": 30}
                      ]},
                      {"ejercicioId": %d, "series": []}
                    ]},
                    {"numero": 3, "ejercicios": []}
                  ]},
                  {"dias": []}
                ]}
                """.formatted(sentadilla.getId(), prensa.getId(), prensa.getId());
    }

    // Una semana con el día 1 y la sentadilla con esa serie.
    private String conSerie(String serie) {
        return """
                {"nombre": "P", "semanas": [{"dias": [{"numero": 1, "ejercicios": [
                  {"ejercicioId": %d, "series": [%s]}]}]}]}
                """.formatted(sentadilla.getId(), serie);
    }

    private int crear(Usuario dueno, String cuerpo) throws Exception {
        String respuesta = mvc.perform(post(RUTA).with(conCredenciales(dueno))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(respuesta, "$.id");
    }

    @Test
    void elEntrenadorCreaUnaPlantillaCompletaYLaLee() throws Exception {
        mvc.perform(post(RUTA).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content(plantillaCompleta()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Pretemporada"))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series", hasSize(4)));

        int id = plantillas.findByEntrenadorIdOrderByCreadaEnDescIdDesc(entrenador.getId()).get(0).getId();
        // Se lee desde la base, no desde el contexto de persistencia.
        em.flush();
        em.clear();

        String serie = "$.semanas[0].dias[0].ejercicios[0].series";
        mvc.perform(get(RUTA + "/" + id).with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.nombre").value("Pretemporada"))
                .andExpect(jsonPath("$.entrenadorId").value(entrenador.getId()))
                .andExpect(jsonPath("$.creadaEn").exists())
                .andExpect(jsonPath("$.semanas[*].numero", contains(1, 2)))
                .andExpect(jsonPath("$.semanas[0].dias[*].numero", contains(1, 3)))
                .andExpect(jsonPath("$.semanas[0].dias[0].nombre").value("Fuerza"))
                .andExpect(jsonPath("$.semanas[0].dias[1].nombre", nullValue()))
                .andExpect(jsonPath("$.semanas[1].dias", hasSize(0)))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].orden", contains(1, 2)))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].ejercicioId").value(sentadilla.getId()))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].ejercicioNombre").value(sentadilla.getNombre()))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].ejercicioVideo")
                        .value("https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=10"))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].observacion").value("Bajar lento"))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[1].ejercicioVideo", nullValue()))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[1].series", hasSize(0)))
                .andExpect(jsonPath(serie + "[*].orden", contains(1, 2, 3, 4)))
                .andExpect(jsonPath(serie + "[*].tipoCarga",
                        contains("PORCENTAJE_RM", "PORCENTAJE_RM", "KILOS_FIJOS", "SIN_CARGA")))
                .andExpect(jsonPath(serie + "[0].porcentaje").value(75.0))
                .andExpect(jsonPath(serie + "[0].repeticiones").value(8))
                .andExpect(jsonPath(serie + "[0].kilos", nullValue()))
                .andExpect(jsonPath(serie + "[0].ejercicioBaseId").value(sentadilla.getId()))
                .andExpect(jsonPath(serie + "[1].ejercicioBaseId").value(prensa.getId()))
                .andExpect(jsonPath(serie + "[1].ejercicioBaseNombre").value(prensa.getNombre()))
                .andExpect(jsonPath(serie + "[2].kilos").value(40.0))
                .andExpect(jsonPath(serie + "[2].repeticionesParte2").value(3))
                .andExpect(jsonPath(serie + "[2].porcentaje", nullValue()))
                .andExpect(jsonPath(serie + "[2].ejercicioBaseId", nullValue()))
                .andExpect(jsonPath(serie + "[3].segundos").value(30))
                .andExpect(jsonPath(serie + "[3].repeticiones", nullValue()))
                .andExpect(jsonPath(serie + "[3].kilos", nullValue()))
                .andExpect(jsonPath(serie + "[*].alMaximo", contains(false, false, false, false)));
    }

    @Test
    void creaYValidaSeriesAlMaximoEnPlantilla() throws Exception {
        String cuerpo = """
                {"nombre": "Calidad", "semanas": [{"dias": [{"numero": 1, "ejercicios": [
                  {"ejercicioId": %d, "series": [
                    {"tipoCarga": "PORCENTAJE_RM", "porcentaje": 70, "alMaximo": true},
                    {"tipoCarga": "KILOS_FIJOS", "kilos": 50, "alMaximo": true},
                    {"tipoCarga": "SIN_CARGA", "alMaximo": true}
                  ]}
                ]}]}]}
                """.formatted(sentadilla.getId());

        String respuesta = mvc.perform(post(RUTA).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int creadaId = JsonPath.read(respuesta, "$.id");
        em.flush();
        em.clear();

        String series = "$.semanas[0].dias[0].ejercicios[0].series";
        mvc.perform(get(RUTA + "/" + creadaId).with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath(series + "[*].alMaximo", contains(true, true, true)))
                .andExpect(jsonPath(series + "[*].repeticiones", contains(nullValue(), nullValue(), nullValue())))
                .andExpect(jsonPath(series + "[*].segundos", contains(nullValue(), nullValue(), nullValue())))
                .andExpect(jsonPath(series + "[0].porcentaje").value(70.0))
                .andExpect(jsonPath(series + "[1].kilos").value(50.0));

        for (String invalida : List.of(
                conSerie("{\"tipoCarga\": \"SIN_CARGA\", \"alMaximo\": true, \"repeticiones\": 5}"),
                conSerie("{\"tipoCarga\": \"SIN_CARGA\", \"alMaximo\": true, \"segundos\": 30}"),
                conSerie("{\"tipoCarga\": \"SIN_CARGA\", \"alMaximo\": true, \"repeticionesParte2\": 3}"),
                conSerie("{\"tipoCarga\": \"SIN_CARGA\", \"alMaximo\": false}"))) {
            mvc.perform(post(RUTA).with(conCredenciales(entrenador))
                            .contentType(MediaType.APPLICATION_JSON).content(invalida))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        }
    }

    @Test
    void elEntrenadorListaSoloLasSuyasDeLaMasNuevaALaMasVieja() throws Exception {
        int primera = crear(entrenador, conSerie(""));
        int segunda = crear(entrenador, plantillaCompleta());
        int ajena = crear(otroEntrenador, conSerie(""));

        mvc.perform(get(RUTA).with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains(segunda, primera)))
                .andExpect(jsonPath("$[0].nombre").value("Pretemporada"))
                .andExpect(jsonPath("$[0].cantidadSemanas").value(2))
                .andExpect(jsonPath("$[0].semanas").doesNotExist());
        mvc.perform(get(RUTA).with(conCredenciales(otroEntrenador)))
                .andExpect(jsonPath("$[*].id", contains(ajena)));
    }

    @Test
    void elAdminLeeCualquierPlantillaYLasListaTodas() throws Exception {
        int id = crear(entrenador, plantillaCompleta());
        int ajena = crear(otroEntrenador, conSerie(""));

        mvc.perform(get(RUTA + "/" + id).with(conCredenciales(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entrenadorId").value(entrenador.getId()))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series", hasSize(4)));
        String lista = mvc.perform(get(RUTA).with(conCredenciales(admin)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<List<Integer>>read(lista, "$[*].id"))
                .contains(id, ajena);
    }

    @Test
    void elAdminNoCreaPlantillas() throws Exception {
        long antes = plantillas.count();

        mvc.perform(post(RUTA).with(conCredenciales(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(plantillaCompleta()))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        assertThat(plantillas.count()).isEqualTo(antes);
    }

    @Test
    void otroEntrenadorRecibeUn403() throws Exception {
        int id = crear(entrenador, plantillaCompleta());

        mvc.perform(get(RUTA + "/" + id).with(conCredenciales(otroEntrenador)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void unJugadorRecibeUn403EnLasTresOperaciones() throws Exception {
        int id = crear(entrenador, plantillaCompleta());

        mvc.perform(get(RUTA + "/" + id).with(conCredenciales(jugador)))
                .andExpect(status().isForbidden());
        mvc.perform(get(RUTA).with(conCredenciales(jugador)))
                .andExpect(status().isForbidden());
        mvc.perform(post(RUTA).with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON).content(plantillaCompleta()))
                .andExpect(status().isForbidden());
    }

    @Test
    void unaPlantillaInexistenteDa404() throws Exception {
        mvc.perform(get(RUTA + "/999999").with(conCredenciales(entrenador)))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        mvc.perform(get(RUTA + "/999999").with(conCredenciales(admin)))
                .andExpect(status().isNotFound());
    }

    @Test
    void unEjercicioOUnaBaseInexistenteDa404SinCrear() throws Exception {
        long antes = plantillas.count();
        String sinEjercicio = """
                {"nombre": "P", "semanas": [{"dias": [{"numero": 1, "ejercicios": [
                  {"ejercicioId": 999999, "series": []}]}]}]}
                """;

        mvc.perform(post(RUTA).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content(sinEjercicio))
                .andExpect(status().isNotFound());
        mvc.perform(post(RUTA).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content(conSerie(
                                "{\"tipoCarga\": \"PORCENTAJE_RM\", \"porcentaje\": 75, \"repeticiones\": 8, "
                                        + "\"ejercicioBaseId\": 999999}")))
                .andExpect(status().isNotFound());
        assertThat(plantillas.count()).isEqualTo(antes);
    }

    // Un ejercicio desactivado no se agrega a una plantilla nueva (decisiones 21 y 80).
    @Test
    void unEjercicioOUnaBaseDesactivadoDa409SinCrear() throws Exception {
        long antes = plantillas.count();
        prensa.setActivo(false);
        ejercicios.saveAndFlush(prensa);
        String conPrensa = """
                {"nombre": "P", "semanas": [{"dias": [{"numero": 1, "ejercicios": [
                  {"ejercicioId": %d, "series": []}]}]}]}
                """.formatted(prensa.getId());

        mvc.perform(post(RUTA).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content(conPrensa))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El ejercicio " + prensa.getNombre() + " está desactivado."));
        mvc.perform(post(RUTA).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content(conSerie(
                                "{\"tipoCarga\": \"PORCENTAJE_RM\", \"porcentaje\": 75, \"repeticiones\": 8, "
                                        + "\"ejercicioBaseId\": " + prensa.getId() + "}")))
                .andExpect(status().isConflict());
        assertThat(plantillas.count()).isEqualTo(antes);
    }

    @Test
    void datosInvalidosDan400SinCrear() throws Exception {
        long antes = plantillas.count();
        String sinNombre = "{\"nombre\": \"  \", \"semanas\": []}";
        String sinSemanas = "{\"nombre\": \"P\"}";
        String dia8 = "{\"nombre\": \"P\", \"semanas\": [{\"dias\": [{\"numero\": 8, \"ejercicios\": []}]}]}";
        String diaRepetido = "{\"nombre\": \"P\", \"semanas\": [{\"dias\": ["
                + "{\"numero\": 2, \"ejercicios\": []}, {\"numero\": 2, \"ejercicios\": []}]}]}";
        List<String> cuerpos = List.of(
                sinNombre,
                sinSemanas,
                dia8,
                diaRepetido,
                conSerie("{\"repeticiones\": 8}"),
                conSerie("{\"tipoCarga\": \"OTRO\", \"repeticiones\": 8}"),
                conSerie("{\"tipoCarga\": \"PORCENTAJE_RM\", \"porcentaje\": 120, \"repeticiones\": 8}"),
                conSerie("{\"tipoCarga\": \"PORCENTAJE_RM\", \"porcentaje\": 0, \"repeticiones\": 8}"),
                conSerie("{\"tipoCarga\": \"PORCENTAJE_RM\", \"repeticiones\": 8}"),
                conSerie("{\"tipoCarga\": \"KILOS_FIJOS\", \"kilos\": -5, \"repeticiones\": 8}"),
                conSerie("{\"tipoCarga\": \"KILOS_FIJOS\", \"kilos\": 40, \"porcentaje\": 75, \"repeticiones\": 8}"),
                conSerie("{\"tipoCarga\": \"SIN_CARGA\", \"kilos\": 40, \"repeticiones\": 8}"),
                conSerie("{\"tipoCarga\": \"SIN_CARGA\"}"),
                conSerie("{\"tipoCarga\": \"SIN_CARGA\", \"repeticiones\": 8, \"segundos\": 30}"),
                conSerie("{\"tipoCarga\": \"SIN_CARGA\", \"repeticiones\": 0}"));

        for (String cuerpo : cuerpos) {
            mvc.perform(post(RUTA).with(conCredenciales(entrenador))
                            .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        }
        assertThat(plantillas.count()).isEqualTo(antes);
    }

    @Test
    void sinTokenDa401() throws Exception {
        mvc.perform(get(RUTA)).andExpect(status().isUnauthorized());
        mvc.perform(get(RUTA + "/1")).andExpect(status().isUnauthorized());
        mvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON).content(conSerie("")))
                .andExpect(status().isUnauthorized());
    }

    // ---------- Plantillas de un entrenador dado de baja (decisión 83) ----------

    private void cambiarEntrenador(Usuario dueno, String accion) throws Exception {
        mvc.perform(post("/api/entrenadores/" + dueno.getId() + "/" + accion).with(conCredenciales(admin)))
                .andExpect(status().isOk());
    }

    private ResultActions transferir(Usuario como, int id, String cuerpo)
            throws Exception {
        return mvc.perform(post(RUTA + "/" + id + "/transferir").with(conCredenciales(como))
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private static String destino(Usuario entrenador) {
        return "{\"entrenadorId\": " + entrenador.getId() + "}";
    }

    // dueno no tiene jugadores, así que se puede dar de baja.
    @Test
    void lasPlantillasDeUnEntrenadorDadoDeBajaQuedanInactivasYVuelvenAlReactivarlo() throws Exception {
        Usuario dueno = datos.entrenador();
        int id = crear(dueno, conSerie("{\"tipoCarga\": \"SIN_CARGA\", \"segundos\": 30}"));
        mvc.perform(get(RUTA + "/" + id).with(conCredenciales(admin))).andExpect(jsonPath("$.activa").value(true));

        cambiarEntrenador(dueno, "desactivar");
        mvc.perform(get(RUTA + "/" + id).with(conCredenciales(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activa").value(false));

        cambiarEntrenador(dueno, "reactivar");
        mvc.perform(get(RUTA + "/" + id).with(conCredenciales(admin))).andExpect(jsonPath("$.activa").value(true));
    }

    // El listado trae activa con el mismo cálculo que la lectura (decisión 109).
    @Test
    void elListadoMarcaInactivasLasPlantillasDeUnEntrenadorDadoDeBaja() throws Exception {
        Usuario dueno = datos.entrenador();
        int inactiva = crear(dueno, conSerie("{\"tipoCarga\": \"SIN_CARGA\", \"segundos\": 30}"));
        int activa = crear(entrenador, conSerie(""));
        cambiarEntrenador(dueno, "desactivar");

        String lista = mvc.perform(get(RUTA).with(conCredenciales(admin)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<List<Boolean>>read(lista, "$[?(@.id == " + inactiva + ")].activa")).containsExactly(false);
        assertThat(JsonPath.<List<Boolean>>read(lista, "$[?(@.id == " + activa + ")].activa")).containsExactly(true);
        mvc.perform(get(RUTA).with(conCredenciales(entrenador)))
                .andExpect(jsonPath("$[*].activa", contains(true)));
    }

    @Test
    void elAdminPasaUnaPlantillaInactivaAOtroEntrenadorQueLaUsaComoPropia() throws Exception {
        Usuario dueno = datos.entrenador();
        int id = crear(dueno, conSerie("{\"tipoCarga\": \"SIN_CARGA\", \"segundos\": 30}"));
        cambiarEntrenador(dueno, "desactivar");

        transferir(admin, id, destino(otroEntrenador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.entrenadorId").value(otroEntrenador.getId()))
                .andExpect(jsonPath("$.activa").value(true))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].ejercicioId").value(sentadilla.getId()));
        em.flush();
        em.clear();

        // El nuevo la lista, la lee, la edita y la asigna a su jugador.
        mvc.perform(get(RUTA).with(conCredenciales(otroEntrenador)))
                .andExpect(jsonPath("$[?(@.id == " + id + ")]").isNotEmpty());
        mvc.perform(get(RUTA + "/" + id).with(conCredenciales(otroEntrenador))).andExpect(status().isOk());
        mvc.perform(patch(RUTA + "/" + id)
                        .with(conCredenciales(otroEntrenador))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\": \"Heredada\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Heredada"));
        Usuario suJugador = datos.jugadorDe(otroEntrenador);
        mvc.perform(post(RUTA + "/" + id + "/asignaciones").with(conCredenciales(otroEntrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jugadorIds\": [" + suJugador.getId() + "], \"fechaInicio\": \"2026-11-02\"}"))
                .andExpect(status().isCreated());
        // El anterior, reactivado, ya no la ve.
        cambiarEntrenador(dueno, "reactivar");
        mvc.perform(get(RUTA + "/" + id).with(conCredenciales(dueno))).andExpect(status().isForbidden());
    }

    @Test
    void pasarUnaPlantillaNoCambiaLosPlanesYaAsignados() throws Exception {
        Usuario dueno = datos.entrenador();
        Usuario delDueno = datos.jugadorDe(dueno);
        int id = crear(dueno, conSerie("{\"tipoCarga\": \"SIN_CARGA\", \"segundos\": 30}"));
        String planes = mvc.perform(post(RUTA + "/" + id + "/asignaciones").with(conCredenciales(dueno))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jugadorIds\": [" + delDueno.getId() + "], \"fechaInicio\": \"2026-11-02\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int plan = JsonPath.read(planes, "$[0].id");
        mvc.perform(post("/api/jugadores/" + delDueno.getId() + "/desactivar").with(conCredenciales(dueno)))
                .andExpect(status().isOk());
        cambiarEntrenador(dueno, "desactivar");

        transferir(admin, id, destino(otroEntrenador)).andExpect(status().isOk());

        mvc.perform(get("/api/jugadores/" + delDueno.getId() + "/planes/" + plan).with(conCredenciales(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jugadorId").value(delDueno.getId()))
                .andExpect(jsonPath("$.plantillaId").value(id))
                .andExpect(jsonPath("$.nombre").value("P"));
    }

    @Test
    void pasarUnaPlantillaRechazadaNoCambiaNada() throws Exception {
        Usuario dueno = datos.entrenador();
        Usuario dadoDeBaja = datos.entrenador();
        int activa = crear(entrenador, conSerie("{\"tipoCarga\": \"SIN_CARGA\", \"segundos\": 30}"));
        int inactiva = crear(dueno, conSerie("{\"tipoCarga\": \"SIN_CARGA\", \"segundos\": 30}"));
        cambiarEntrenador(dueno, "desactivar");
        cambiarEntrenador(dadoDeBaja, "desactivar");

        // Otro rol: 403.
        for (Usuario como : new Usuario[] { entrenador, otroEntrenador, jugador }) {
            transferir(como, inactiva, destino(otroEntrenador))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        }
        // 400: sin entrenadorId o al mismo.
        transferir(admin, inactiva, "{}").andExpect(status().isBadRequest());
        transferir(admin, inactiva, destino(dueno)).andExpect(status().isBadRequest());
        // 404: plantilla o destino inexistente, o destino que no es entrenador.
        transferir(admin, 999_999, destino(otroEntrenador)).andExpect(status().isNotFound());
        transferir(admin, inactiva, "{\"entrenadorId\": 999999}").andExpect(status().isNotFound());
        transferir(admin, inactiva, destino(jugador)).andExpect(status().isNotFound());
        transferir(admin, inactiva, destino(admin)).andExpect(status().isNotFound());
        // 409: su entrenador sigue activo, o el destino está dado de baja.
        transferir(admin, activa, destino(otroEntrenador))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        transferir(admin, inactiva, destino(dadoDeBaja)).andExpect(status().isConflict());

        assertThat(plantillas.findById(activa).orElseThrow().getEntrenador().getId()).isEqualTo(entrenador.getId());
        assertThat(plantillas.findById(inactiva).orElseThrow().getEntrenador().getId()).isEqualTo(dueno.getId());
        mvc.perform(post(RUTA + "/1/transferir").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }
}
