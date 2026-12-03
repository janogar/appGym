package com.entrenamiento.app_entrenamiento.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.PlantillaRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManager;

// Edición de plantillas (T26): escribe solo su entrenador; otro entrenador, el
// ADMIN y un jugador reciben 403. Al quitar o mover, semanas, ejercicios y
// series quedan numerados sin huecos; los días conservan su número de 1 a 7.
class EdicionPlantillaControllerTest extends ApiTest {

    private static final String RUTA = "/api/plantillas";
    private static final String SIN_CARGA = "{\"tipoCarga\": \"SIN_CARGA\", \"segundos\": 30}";
    private static final String DOS_SIN_CARGA = varias(2, SIN_CARGA);

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    PlantillaRepository plantillas;

    @Autowired
    EntityManager em;

    private Usuario entrenador;
    private Usuario otroEntrenador;
    private Usuario jugador;
    private Usuario admin;
    private Ejercicio sentadilla;
    private Ejercicio prensa;

    // Ids de la plantilla de prueba.
    private int id;
    private List<Integer> semanas;
    private List<Integer> dias;
    private List<Integer> ejercicios;
    private List<Integer> series;

    @BeforeEach
    void preparar() throws Exception {
        entrenador = datos.entrenador();
        otroEntrenador = datos.entrenador();
        jugador = datos.jugadorDe(entrenador);
        admin = usuarios.save(new Usuario("Admin", "admin-edicion-plantillas@test", "x", Rol.ADMIN, true));
        sentadilla = datos.ejercicio("P");
        prensa = datos.ejercicio("P");

        String plantilla = crear(entrenador);
        id = JsonPath.read(plantilla, "$.id");
        semanas = JsonPath.read(plantilla, "$.semanas[*].id");
        dias = JsonPath.read(plantilla, "$.semanas[0].dias[*].id");
        ejercicios = JsonPath.read(plantilla, "$.semanas[0].dias[0].ejercicios[*].id");
        series = JsonPath.read(plantilla, "$.semanas[0].dias[0].ejercicios[0].series[*].id");
    }

    // Tres semanas; en la primera, los días 1 y 3; en el día 1, tres
    // ejercicios; en el primero, tres series.
    private String crear(Usuario dueno) throws Exception {
        String cuerpo = """
                {"nombre": "Pretemporada", "semanas": [
                  {"dias": [
                    {"numero": 1, "nombre": "Fuerza", "ejercicios": [
                      {"ejercicioId": %1$d, "observacion": "Bajar lento", "series": [
                        {"tipoCarga": "PORCENTAJE_RM", "porcentaje": 70, "repeticiones": 10},
                        {"tipoCarga": "PORCENTAJE_RM", "porcentaje": 75, "repeticiones": 8},
                        {"tipoCarga": "PORCENTAJE_RM", "porcentaje": 80, "repeticiones": 6}
                      ]},
                      {"ejercicioId": %2$d, "series": []},
                      {"ejercicioId": %1$d, "series": []}
                    ]},
                    {"numero": 3, "ejercicios": []}
                  ]},
                  {"dias": []},
                  {"dias": []}
                ]}
                """.formatted(sentadilla.getId(), prensa.getId());
        return mvc.perform(post(RUTA).with(conCredenciales(dueno))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    // El cuerpo de …/series/varias con la misma serie repetida.
    private static String varias(int cantidad, String serie) {
        return "{\"series\": [" + String.join(", ", Collections.nCopies(cantidad, serie)) + "]}";
    }

    private ResultActions enviar(MockHttpServletRequestBuilder request, Usuario usuario, String cuerpo)
            throws Exception {
        request.with(conCredenciales(usuario));
        if (cuerpo != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
        }
        return mvc.perform(request);
    }

    // Escribe en la base, comprueba ya los UNIQUE diferidos de V10 (el test
    // corre en una transacción que se revierte y nunca llega a confirmar),
    // los vuelve a diferir para lo que sigue y devuelve la plantilla leída
    // desde la base.
    private ResultActions leerDesdeLaBase() throws Exception {
        em.flush();
        em.createNativeQuery("SET CONSTRAINTS ALL IMMEDIATE").executeUpdate();
        em.createNativeQuery("SET CONSTRAINTS ALL DEFERRED").executeUpdate();
        em.clear();
        return mvc.perform(get(RUTA + "/" + id).with(conCredenciales(entrenador)))
                .andExpect(status().isOk());
    }

    // Un request que falla a mitad de camino puede dejar cambios en las
    // entidades en memoria; en la app su transacción se revierte entera. Acá
    // todos los requests comparten el contexto de persistencia del test, así
    // que se descarta como haría ese rollback.
    private void descartarRequestFallido() {
        em.clear();
    }

    // Las 21 operaciones de edición con un cuerpo válido.
    private record Operacion(MockHttpServletRequestBuilder request, String cuerpo) {
    }

    private List<Operacion> operaciones(int plantilla) {
        String base = RUTA + "/" + plantilla;
        int semana = semanas.get(0);
        int dia = dias.get(0);
        int ejercicio = ejercicios.get(0);
        int serie = series.get(0);
        return List.of(
                new Operacion(patch(base), "{\"nombre\": \"Otra\"}"),
                new Operacion(post(base + "/semanas"), "{\"dias\": []}"),
                new Operacion(delete(base + "/semanas/" + semana), null),
                new Operacion(post(base + "/semanas/" + semana + "/mover"), "{\"posicion\": 2}"),
                new Operacion(post(base + "/semanas/" + semana + "/dias"), "{\"numero\": 7, \"ejercicios\": []}"),
                new Operacion(delete(base + "/dias/" + dia), null),
                new Operacion(post(base + "/dias/" + dia + "/mover"), "{\"numero\": 6}"),
                new Operacion(patch(base + "/dias/" + dia), "{\"nombre\": \"Otro\"}"),
                new Operacion(post(base + "/dias/" + dia + "/ejercicios"),
                        "{\"ejercicioId\": " + prensa.getId() + ", \"series\": []}"),
                new Operacion(put(base + "/dias/" + dia + "/ejercicios"),
                        "{\"ejercicios\": [{\"ejercicioId\": " + prensa.getId() + ", \"series\": []}]}"),
                new Operacion(post(base + "/ejercicios/" + ejercicio + "/bloque"),
                        "{\"ejercicioId\": " + prensa.getId() + ", \"series\": []}"),
                new Operacion(delete(base + "/ejercicios/" + ejercicio), null),
                new Operacion(post(base + "/ejercicios/" + ejercicio + "/mover"), "{\"posicion\": 2}"),
                new Operacion(post(base + "/ejercicios/" + ejercicio + "/bloque/mover"), "{\"posicion\": 2}"),
                new Operacion(post(base + "/ejercicios/" + ejercicio + "/bloque/deshacer"), null),
                new Operacion(post(base + "/ejercicios/" + ejercicio + "/bloque/sacar"), null),
                new Operacion(patch(base + "/ejercicios/" + ejercicio + "/circuito/vueltas"), "{\"vueltas\": 4}"),
                new Operacion(post(base + "/ejercicios/" + ejercicio + "/circuito/deshacer"), null),
                new Operacion(post(base + "/ejercicios/" + ejercicios.get(1) + "/unir"), null),
                new Operacion(post(base + "/ejercicios/" + ejercicios.get(1) + "/separar"), null),
                new Operacion(post(base + "/ejercicios/" + ejercicios.get(1) + "/reemplazar"),
                        "{\"ejercicioId\": " + sentadilla.getId() + "}"),
                new Operacion(patch(base + "/ejercicios/" + ejercicio), "{\"observacion\": \"Otra\"}"),
                new Operacion(post(base + "/ejercicios/" + ejercicio + "/series"), SIN_CARGA),
                new Operacion(post(base + "/ejercicios/" + ejercicio + "/series/varias"), DOS_SIN_CARGA),
                new Operacion(delete(base + "/series/" + serie), null),
                new Operacion(post(base + "/series/" + serie + "/mover"), "{\"posicion\": 2}"),
                new Operacion(put(base + "/series/" + serie), SIN_CARGA),
                new Operacion(delete(base), null));
    }

    // Plantilla

    @Test
    void elEntrenadorBorraSuPlantillaSinDejarPartesHuerfanas() throws Exception {
        em.flush();
        long semanasAntes = filas("plantilla_semana");
        long diasAntes = filas("plantilla_dia");
        long ejerciciosAntes = filas("plantilla_ejercicio");
        long seriesAntes = filas("plantilla_serie");

        enviar(delete(RUTA + "/" + id), entrenador, null).andExpect(status().isNoContent());
        em.flush();
        em.clear();

        assertThat(plantillas.findById(id)).isEmpty();
        assertThat(filas("plantilla_semana")).isEqualTo(semanasAntes - 3);
        assertThat(filas("plantilla_dia")).isEqualTo(diasAntes - 2);
        assertThat(filas("plantilla_ejercicio")).isEqualTo(ejerciciosAntes - 3);
        assertThat(filas("plantilla_serie")).isEqualTo(seriesAntes - 3);
        assertThat(huerfanas()).isZero();
        mvc.perform(get(RUTA + "/" + id).with(conCredenciales(entrenador)))
                .andExpect(status().isNotFound());
    }

    @Test
    void elEntrenadorRenombraSuPlantilla() throws Exception {
        enviar(patch(RUTA + "/" + id), entrenador, "{\"nombre\": \" Temporada \"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Temporada"))
                .andExpect(jsonPath("$.semanas", hasSize(3)));
        leerDesdeLaBase().andExpect(jsonPath("$.nombre").value("Temporada"));

        enviar(patch(RUTA + "/" + id), entrenador, "{\"nombre\": \"  \"}")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    // Semanas

    @Test
    void agregarUnaSemanaLaPoneAlFinalConSusPartes() throws Exception {
        String semana = """
                {"dias": [
                  {"numero": 5, "ejercicios": []},
                  {"numero": 2, "nombre": " Pierna ", "ejercicios": [
                    {"ejercicioId": %d, "series": [%s]}]}
                ]}
                """.formatted(prensa.getId(), SIN_CARGA);

        enviar(post(RUTA + "/" + id + "/semanas"), entrenador, semana)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.semanas[3].id").isNumber())
                .andExpect(jsonPath("$.semanas[3].dias[0].ejercicios[0].series[0].id").isNumber());
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[*].numero", contains(1, 2, 3, 4)))
                .andExpect(jsonPath("$.semanas[3].dias[*].numero", contains(2, 5)))
                .andExpect(jsonPath("$.semanas[3].dias[0].nombre").value("Pierna"))
                .andExpect(jsonPath("$.semanas[3].dias[0].ejercicios[0].ejercicioId").value(prensa.getId()))
                .andExpect(jsonPath("$.semanas[3].dias[0].ejercicios[0].series[0].segundos").value(30));
    }

    @Test
    void quitarUnaSemanaRenumeraLasDemas() throws Exception {
        enviar(delete(RUTA + "/" + id + "/semanas/" + semanas.get(1)), entrenador, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[*].numero", contains(1, 2)));
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[*].id", contains(semanas.get(0), semanas.get(2))))
                .andExpect(jsonPath("$.semanas[*].numero", contains(1, 2)));

        // Quitar la primera, con sus días, ejercicios y series.
        enviar(delete(RUTA + "/" + id + "/semanas/" + semanas.get(0)), entrenador, null)
                .andExpect(status().isOk());
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[*].id", contains(semanas.get(2))))
                .andExpect(jsonPath("$.semanas[*].numero", contains(1)));
        assertThat(huerfanas()).isZero();
    }

    @Test
    void moverUnaSemanaRenumeraSinHuecos() throws Exception {
        enviar(post(RUTA + "/" + id + "/semanas/" + semanas.get(2) + "/mover"), entrenador, "{\"posicion\": 1}")
                .andExpect(status().isOk());
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[*].id", contains(semanas.get(2), semanas.get(0), semanas.get(1))))
                .andExpect(jsonPath("$.semanas[*].numero", contains(1, 2, 3)));

        enviar(post(RUTA + "/" + id + "/semanas/" + semanas.get(2) + "/mover"), entrenador, "{\"posicion\": 3}")
                .andExpect(status().isOk());
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[*].id", contains(semanas.get(0), semanas.get(1), semanas.get(2))))
                .andExpect(jsonPath("$.semanas[*].numero", contains(1, 2, 3)));
    }

    // Días

    @Test
    void agregarUnDiaLoPoneSegunSuNumero() throws Exception {
        String dia = """
                {"numero": 2, "nombre": "Potencia", "ejercicios": [
                  {"ejercicioId": %d, "series": [{"tipoCarga": "KILOS_FIJOS", "kilos": 40, "repeticiones": 5}]}]}
                """.formatted(sentadilla.getId());

        enviar(post(RUTA + "/" + id + "/semanas/" + semanas.get(0) + "/dias"), entrenador, dia)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.semanas[0].dias[1].id").isNumber());
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[*].numero", contains(1, 2, 3)))
                .andExpect(jsonPath("$.semanas[0].dias[1].nombre").value("Potencia"))
                .andExpect(jsonPath("$.semanas[0].dias[1].ejercicios[0].series[0].kilos").value(40.0));
    }

    @Test
    void quitarUnDiaNoCambiaElNumeroDeLosDemas() throws Exception {
        enviar(delete(RUTA + "/" + id + "/dias/" + dias.get(0)), entrenador, null)
                .andExpect(status().isOk());
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[*].id", contains(dias.get(1))))
                .andExpect(jsonPath("$.semanas[0].dias[*].numero", contains(3)));
        assertThat(huerfanas()).isZero();
    }

    @Test
    void moverUnDiaCambiaSuNumero() throws Exception {
        enviar(post(RUTA + "/" + id + "/dias/" + dias.get(0) + "/mover"), entrenador, "{\"numero\": 5}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[*].numero", contains(3, 5)));
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[*].id", contains(dias.get(1), dias.get(0))))
                .andExpect(jsonPath("$.semanas[0].dias[*].numero", contains(3, 5)))
                .andExpect(jsonPath("$.semanas[0].dias[1].ejercicios", hasSize(3)));

        // Al mismo número: sin cambios.
        enviar(post(RUTA + "/" + id + "/dias/" + dias.get(0) + "/mover"), entrenador, "{\"numero\": 5}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[*].numero", contains(3, 5)));
    }

    @Test
    void renombrarUnDiaOBorrarleElNombre() throws Exception {
        enviar(patch(RUTA + "/" + id + "/dias/" + dias.get(1)), entrenador, "{\"nombre\": \" Pierna \"}")
                .andExpect(status().isOk());
        leerDesdeLaBase().andExpect(jsonPath("$.semanas[0].dias[1].nombre").value("Pierna"));

        enviar(patch(RUTA + "/" + id + "/dias/" + dias.get(0)), entrenador, "{\"nombre\": \"\"}")
                .andExpect(status().isOk());
        leerDesdeLaBase().andExpect(jsonPath("$.semanas[0].dias[0].nombre", nullValue()));
    }

    // Ejercicios

    @Test
    void agregarUnEjercicioLoPoneAlFinalConSusSeries() throws Exception {
        String ejercicio = """
                {"ejercicioId": %d, "observacion": " Pausa ", "series": [
                  {"tipoCarga": "PORCENTAJE_RM", "porcentaje": 60, "repeticiones": 5},
                  %s]}
                """.formatted(prensa.getId(), SIN_CARGA);

        enviar(post(RUTA + "/" + id + "/dias/" + dias.get(0) + "/ejercicios"), entrenador, ejercicio)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[3].id").isNumber());
        String nuevo = "$.semanas[0].dias[0].ejercicios[3]";
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].orden", contains(1, 2, 3, 4)))
                .andExpect(jsonPath(nuevo + ".ejercicioId").value(prensa.getId()))
                .andExpect(jsonPath(nuevo + ".observacion").value("Pausa"))
                .andExpect(jsonPath(nuevo + ".series[*].orden", contains(1, 2)))
                .andExpect(jsonPath(nuevo + ".series[0].ejercicioBaseId").value(prensa.getId()));

        // En un día vacío, empieza en 1.
        enviar(post(RUTA + "/" + id + "/dias/" + dias.get(1) + "/ejercicios"), entrenador,
                "{\"ejercicioId\": " + sentadilla.getId() + ", \"series\": []}")
                .andExpect(status().isCreated());
        leerDesdeLaBase().andExpect(jsonPath("$.semanas[0].dias[1].ejercicios[*].orden", contains(1)));
    }

    @Test
    void quitarUnEjercicioRenumeraLosDemas() throws Exception {
        enviar(delete(RUTA + "/" + id + "/ejercicios/" + ejercicios.get(0)), entrenador, null)
                .andExpect(status().isOk());
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].id",
                        contains(ejercicios.get(1), ejercicios.get(2))))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].orden", contains(1, 2)));
        assertThat(huerfanas()).isZero();
    }

    @Test
    void moverUnEjercicioRenumeraSinHuecos() throws Exception {
        enviar(post(RUTA + "/" + id + "/ejercicios/" + ejercicios.get(0) + "/mover"), entrenador,
                "{\"posicion\": 3}")
                .andExpect(status().isOk());
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].id",
                        contains(ejercicios.get(1), ejercicios.get(2), ejercicios.get(0))))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].orden", contains(1, 2, 3)))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[2].series", hasSize(3)));
    }

    // Bloques (decisión 121)

    private ResultActions unir(int ejercicio) throws Exception {
        return enviar(post(RUTA + "/" + id + "/ejercicios/" + ejercicio + "/unir"), entrenador, null);
    }

    @Test
    void unirYSepararGuardanElBloqueYDevuelvenLaPlantilla() throws Exception {
        unir(ejercicios.get(1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].combinadoConAnterior",
                        contains(false, true, false)));
        unir(ejercicios.get(2)).andExpect(status().isOk());
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].combinadoConAnterior",
                        contains(false, true, true)));

        enviar(post(RUTA + "/" + id + "/ejercicios/" + ejercicios.get(1) + "/separar"), entrenador, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].combinadoConAnterior",
                        contains(false, false, true)));
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].combinadoConAnterior",
                        contains(false, false, true)));
    }

    @Test
    void reemplazarCambiaElEjercicioYConservaObservacionBloqueYSeries() throws Exception {
        unir(ejercicios.get(1)).andExpect(status().isOk());
        enviar(post(RUTA + "/" + id + "/ejercicios/" + ejercicios.get(0) + "/reemplazar"), entrenador,
                "{\"ejercicioId\": " + prensa.getId() + "}")
                .andExpect(status().isOk());
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].id", contains(ejercicios.toArray())))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].ejercicioId").value(prensa.getId()))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].observacion").value("Bajar lento"))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series[*].id", contains(series.toArray())))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series[*].ejercicioBaseId",
                        contains(prensa.getId(), prensa.getId(), prensa.getId())))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].combinadoConAnterior",
                        contains(false, true, false)));
    }

    @Test
    void moverYQuitarDentroDeUnBloqueSiguenLasReglas() throws Exception {
        // [e0, e1, e2] en un bloque -> mover e1 dentro del bloque [1..3] lo reordena sin sacarlo.
        unir(ejercicios.get(1)).andExpect(status().isOk());
        unir(ejercicios.get(2)).andExpect(status().isOk());

        enviar(post(RUTA + "/" + id + "/ejercicios/" + ejercicios.get(1) + "/mover"), entrenador,
                "{\"posicion\": 3}")
                .andExpect(status().isOk());
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].id",
                        contains(ejercicios.get(0), ejercicios.get(2), ejercicios.get(1))))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].combinadoConAnterior",
                        contains(false, true, true)));

        // Mover e2 fuera del bloque (lo sacamos del bloque primero para tener [e0, e2], [e1], y mover e0 afuera).
        enviar(post(RUTA + "/" + id + "/ejercicios/" + ejercicios.get(1) + "/bloque/sacar"), entrenador, null)
                .andExpect(status().isOk());
        // Ahora [e0, e2], [e1]. Mover e0 (borde superior) a 3 sale sin romper [e2].
        enviar(post(RUTA + "/" + id + "/ejercicios/" + ejercicios.get(0) + "/mover"), entrenador,
                "{\"posicion\": 3}")
                .andExpect(status().isOk());
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].id",
                        contains(ejercicios.get(2), ejercicios.get(1), ejercicios.get(0))))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].combinadoConAnterior",
                        contains(false, false, false)));

        // [e2], [e1, e0] -> al quitar el primero del 2.º bloque (e1), e0 queda suelto sin fusionarse con e2.
        unir(ejercicios.get(0)).andExpect(status().isOk());
        enviar(delete(RUTA + "/" + id + "/ejercicios/" + ejercicios.get(1)), entrenador, null)
                .andExpect(status().isOk());
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].id",
                        contains(ejercicios.get(2), ejercicios.get(0))))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].combinadoConAnterior",
                        contains(false, false)));
    }

    @Test
    void agregarAlBloqueEnMedioDelDiaMoverBloqueDeshacerYSacar() throws Exception {
        // [e0, e1], [e2] -> agregar al bloque desde e0 inserta después de e1, con e2 abajo suelto.
        unir(ejercicios.get(1)).andExpect(status().isOk());
        String resp = enviar(post(RUTA + "/" + id + "/ejercicios/" + ejercicios.get(0) + "/bloque"), entrenador,
                "{\"ejercicioId\": " + prensa.getId() + ", \"observacion\": \" Al bloque \", "
                        + "\"series\": [" + SIN_CARGA + "], \"combinadoConAnterior\": false}")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int nuevoId = JsonPath.read(resp, "$.semanas[0].dias[0].ejercicios[2].id");

        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].id",
                        contains(ejercicios.get(0), ejercicios.get(1), nuevoId, ejercicios.get(2))))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].orden", contains(1, 2, 3, 4)))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].combinadoConAnterior",
                        contains(false, true, true, false)))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[2].observacion").value("Al bloque"));

        // Mover bloque [e0, e1, nuevoId] a la posición 2 -> [e2], [e0, e1, nuevoId].
        enviar(post(RUTA + "/" + id + "/ejercicios/" + ejercicios.get(1) + "/bloque/mover"), entrenador,
                "{\"posicion\": 2}")
                .andExpect(status().isOk());
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].id",
                        contains(ejercicios.get(2), ejercicios.get(0), ejercicios.get(1), nuevoId)))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].combinadoConAnterior",
                        contains(false, false, true, true)));

        // Sacar del medio (e1) -> [e2], [e0, nuevoId], [e1].
        enviar(post(RUTA + "/" + id + "/ejercicios/" + ejercicios.get(1) + "/bloque/sacar"), entrenador, null)
                .andExpect(status().isOk());
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].id",
                        contains(ejercicios.get(2), ejercicios.get(0), nuevoId, ejercicios.get(1))))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].combinadoConAnterior",
                        contains(false, false, true, false)));

        // Agregar a e2 (suelto) forma bloque de 2; sacar inicio y sacar fin.
        String resp2 = enviar(post(RUTA + "/" + id + "/ejercicios/" + ejercicios.get(2) + "/bloque"), entrenador,
                "{\"ejercicioId\": " + sentadilla.getId() + ", \"series\": []}")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int otroNuevo = JsonPath.read(resp2, "$.semanas[0].dias[0].ejercicios[1].id");
        // [e2, otroNuevo], [e0, nuevoId], [e1] -> sacar inicio (e2) deja [e2], [otroNuevo].
        enviar(post(RUTA + "/" + id + "/ejercicios/" + ejercicios.get(2) + "/bloque/sacar"), entrenador, null)
                .andExpect(status().isOk());
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].combinadoConAnterior",
                        contains(false, false, false, true, false)));

        // Sacar fin (nuevoId) de [e0, nuevoId] y deshacer (idempotente).
        enviar(post(RUTA + "/" + id + "/ejercicios/" + nuevoId + "/bloque/sacar"), entrenador, null)
                .andExpect(status().isOk());
        enviar(post(RUTA + "/" + id + "/ejercicios/" + otroNuevo + "/bloque/deshacer"), entrenador, null)
                .andExpect(status().isOk());
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].combinadoConAnterior",
                        contains(false, false, false, false, false)));

        // Reemplazar con bloque de 3 y deshacerlo entero.
        unir(ejercicios.get(0)).andExpect(status().isOk());
        unir(nuevoId).andExpect(status().isOk());
        enviar(post(RUTA + "/" + id + "/ejercicios/" + nuevoId + "/bloque/deshacer"), entrenador, null)
                .andExpect(status().isOk());
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].combinadoConAnterior",
                        contains(false, false, false, false, false)));
    }

    @Test
    void agregarUnEjercicioCombinadoLoUneAlAnterior() throws Exception {
        enviar(post(RUTA + "/" + id + "/dias/" + dias.get(0) + "/ejercicios"), entrenador,
                "{\"ejercicioId\": " + prensa.getId() + ", \"series\": [], \"combinadoConAnterior\": true}")
                .andExpect(status().isCreated());
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].combinadoConAnterior",
                        contains(false, false, false, true)));
    }

    @Test
    void crearCircuitoCambiarVueltasDeshacerYTransferirCabezaEnPlantilla() throws Exception {
        String serie = "{\"tipoCarga\": \"KILOS_FIJOS\", \"kilos\": 40, \"repeticiones\": 6}";
        String base = RUTA + "/" + id;
        // Crear circuito con 4 vueltas y sumar un segundo ejercicio al circuito desde el día.
        String resp = enviar(post(base + "/dias/" + dias.get(0) + "/ejercicios"), entrenador,
                "{\"ejercicioId\": " + sentadilla.getId() + ", \"circuito\": true, \"vueltas\": 4, \"series\": ["
                        + serie + "]}")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int c1 = JsonPath.read(resp, "$.semanas[0].dias[0].ejercicios[3].id");

        String resp2 = enviar(post(base + "/dias/" + dias.get(0) + "/ejercicios"), entrenador,
                "{\"ejercicioId\": " + prensa.getId() + ", \"combinadoConAnterior\": true, \"series\": ["
                        + SIN_CARGA + "]}")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int c2 = JsonPath.read(resp2, "$.semanas[0].dias[0].ejercicios[4].id");

        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[3].circuito").value(true))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[3].vueltas").value(4))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[4].combinadoConAnterior").value(true))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[4].circuito").value(false))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[4].vueltas", nullValue()));

        // Cambiar vueltas desde el segundo ejercicio y pasarlas a libres (null).
        enviar(patch(base + "/ejercicios/" + c2 + "/circuito/vueltas"), entrenador, "{\"vueltas\": 6}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[3].vueltas").value(6));
        enviar(patch(base + "/ejercicios/" + c1 + "/circuito/vueltas"), entrenador, "{}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[3].circuito").value(true))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[3].vueltas", nullValue()));

        // Sacar la cabeza del circuito pasa el circuito al segundo ejercicio.
        enviar(patch(base + "/ejercicios/" + c1 + "/circuito/vueltas"), entrenador, "{\"vueltas\": 5}")
                .andExpect(status().isOk());
        enviar(post(base + "/ejercicios/" + c1 + "/bloque/sacar"), entrenador, null)
                .andExpect(status().isOk());
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[3].circuito").value(false))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[3].vueltas", nullValue()))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[4].circuito").value(true))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[4].vueltas").value(5))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[4].combinadoConAnterior").value(false));

        // Volver a unir c1 (ahora c1 es normal y c2 es circuito: mover c1 al bloque de c2 o agregar al circuito).
        enviar(post(base + "/ejercicios/" + c2 + "/bloque"), entrenador,
                "{\"ejercicioId\": " + sentadilla.getId() + ", \"series\": [" + SIN_CARGA + "]}")
                .andExpect(status().isCreated());

        // Deshacer circuito desde el segundo ejercicio deja ambos sueltos y sin marca; repetir es idempotente.
        enviar(post(base + "/ejercicios/" + c2 + "/circuito/deshacer"), entrenador, null)
                .andExpect(status().isOk());
        enviar(post(base + "/ejercicios/" + c2 + "/circuito/deshacer"), entrenador, null)
                .andExpect(status().isOk());
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[4].circuito").value(false))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[4].vueltas", nullValue()))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[5].combinadoConAnterior").value(false));
    }

    @Test
    void circuitoCopiaAlDuplicarSemanaYAlReemplazarDiaYValidaReglas400() throws Exception {
        String base = RUTA + "/" + id;
        // Duplicar semana (POST .../semanas) con circuito fijo y circuito libre.
        enviar(post(base + "/semanas"), entrenador, """
                {"dias": [
                  {"numero": 1, "ejercicios": [
                    {"ejercicioId": %1$d, "circuito": true, "vueltas": 5, "series": [%3$s]},
                    {"ejercicioId": %2$d, "combinadoConAnterior": true, "series": [%3$s]}
                  ]},
                  {"numero": 2, "ejercicios": [
                    {"ejercicioId": %1$d, "circuito": true, "series": [%3$s]}
                  ]}
                ]}
                """.formatted(sentadilla.getId(), prensa.getId(), SIN_CARGA))
                .andExpect(status().isCreated());
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[3].dias[0].ejercicios[0].circuito").value(true))
                .andExpect(jsonPath("$.semanas[3].dias[0].ejercicios[0].vueltas").value(5))
                .andExpect(jsonPath("$.semanas[3].dias[0].ejercicios[1].combinadoConAnterior").value(true))
                .andExpect(jsonPath("$.semanas[3].dias[0].ejercicios[1].circuito").value(false))
                .andExpect(jsonPath("$.semanas[3].dias[1].ejercicios[0].circuito").value(true))
                .andExpect(jsonPath("$.semanas[3].dias[1].ejercicios[0].vueltas", nullValue()));

        // Reemplazar día ("Importar escritura") con circuito.
        enviar(put(base + "/dias/" + dias.get(0) + "/ejercicios"), entrenador, """
                {"ejercicios": [
                  {"ejercicioId": %1$d, "circuito": true, "vueltas": 3, "series": [%3$s]},
                  {"ejercicioId": %2$d, "combinadoConAnterior": true, "series": [%3$s]}
                ]}
                """.formatted(sentadilla.getId(), prensa.getId(), SIN_CARGA))
                .andExpect(status().isOk());
        String diaJson = leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].circuito").value(true))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].vueltas").value(3))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[1].combinadoConAnterior").value(true))
                .andReturn().getResponse().getContentAsString();
        int cabezaId = JsonPath.read(diaJson, "$.semanas[0].dias[0].ejercicios[0].id");
        int segundoId = JsonPath.read(diaJson, "$.semanas[0].dias[0].ejercicios[1].id");

        // Errores 400: vueltas sin circuito, circuito combinado, vueltas 0, >1 serie al crear/agregar/reemplazar/unir.
        enviar(post(base + "/dias/" + dias.get(1) + "/ejercicios"), entrenador,
                "{\"ejercicioId\": " + sentadilla.getId() + ", \"vueltas\": 3, \"series\": [" + SIN_CARGA + "]}")
                .andExpect(status().isBadRequest());
        enviar(post(base + "/dias/" + dias.get(1) + "/ejercicios"), entrenador,
                "{\"ejercicioId\": " + sentadilla.getId() + ", \"circuito\": true, \"combinadoConAnterior\": true, "
                        + "\"series\": [" + SIN_CARGA + "]}")
                .andExpect(status().isBadRequest());
        enviar(post(base + "/dias/" + dias.get(1) + "/ejercicios"), entrenador,
                "{\"ejercicioId\": " + sentadilla.getId() + ", \"circuito\": true, \"vueltas\": 0, \"series\": ["
                        + SIN_CARGA + "]}")
                .andExpect(status().isBadRequest());
        enviar(post(base + "/dias/" + dias.get(1) + "/ejercicios"), entrenador,
                "{\"ejercicioId\": " + sentadilla.getId() + ", \"circuito\": true, \"vueltas\": 3, \"series\": ["
                        + SIN_CARGA + ", " + SIN_CARGA + "]}")
                .andExpect(status().isBadRequest());
        enviar(post(base + "/ejercicios/" + cabezaId + "/bloque"), entrenador,
                "{\"ejercicioId\": " + prensa.getId() + ", \"series\": [" + SIN_CARGA + ", " + SIN_CARGA + "]}")
                .andExpect(status().isBadRequest());
        enviar(post(base + "/ejercicios/" + segundoId + "/series"), entrenador, SIN_CARGA)
                .andExpect(status().isBadRequest());
        enviar(put(base + "/ejercicios/" + segundoId + "/series"), entrenador, DOS_SIN_CARGA)
                .andExpect(status().isBadRequest());
        enviar(patch(base + "/ejercicios/" + cabezaId + "/circuito/vueltas"), entrenador, "{\"vueltas\": 0}")
                .andExpect(status().isBadRequest());

        // Cambiar vueltas en un ejercicio que no pertenece a un circuito -> 400.
        enviar(post(base + "/dias/" + dias.get(1) + "/ejercicios"), entrenador,
                "{\"ejercicioId\": " + prensa.getId() + ", \"series\": [" + SIN_CARGA + "]}")
                .andExpect(status().isCreated());
        String dia2Json = leerDesdeLaBase().andReturn().getResponse().getContentAsString();
        int sueltoId = JsonPath.read(dia2Json, "$.semanas[0].dias[1].ejercicios[0].id");
        enviar(patch(base + "/ejercicios/" + sueltoId + "/circuito/vueltas"), entrenador, "{\"vueltas\": 3}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void cambiarOBorrarLaObservacionDeUnEjercicio() throws Exception {
        enviar(patch(RUTA + "/" + id + "/ejercicios/" + ejercicios.get(1)), entrenador,
                "{\"observacion\": \" Rodillas afuera \"}")
                .andExpect(status().isOk());
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[1].observacion").value("Rodillas afuera"));

        enviar(patch(RUTA + "/" + id + "/ejercicios/" + ejercicios.get(0)), entrenador, "{\"observacion\": null}")
                .andExpect(status().isOk());
        leerDesdeLaBase().andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].observacion", nullValue()));
    }

    // Series

    @Test
    void agregarUnaSerieLaPoneAlFinal() throws Exception {
        String serie = "{\"tipoCarga\": \"PORCENTAJE_RM\", \"porcentaje\": 85, \"repeticiones\": 3, "
                + "\"ejercicioBaseId\": " + prensa.getId() + "}";

        enviar(post(RUTA + "/" + id + "/ejercicios/" + ejercicios.get(0) + "/series"), entrenador, serie)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series[3].id").isNumber());
        String series = "$.semanas[0].dias[0].ejercicios[0].series";
        leerDesdeLaBase()
                .andExpect(jsonPath(series + "[*].orden", contains(1, 2, 3, 4)))
                .andExpect(jsonPath(series + "[3].porcentaje").value(85.0))
                .andExpect(jsonPath(series + "[3].ejercicioBaseId").value(prensa.getId()));
    }

    @Test
    void agregarVariasSeriesLasPoneAlFinal() throws Exception {
        String seis = "{\"tipoCarga\": \"PORCENTAJE_RM\", \"porcentaje\": 75, \"repeticiones\": 6}";

        enviar(post(RUTA + "/" + id + "/ejercicios/" + ejercicios.get(0) + "/series/varias"), entrenador,
                varias(3, seis))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series[5].id").isNumber());
        String series = "$.semanas[0].dias[0].ejercicios[0].series";
        leerDesdeLaBase()
                .andExpect(jsonPath(series + "[*].orden", contains(1, 2, 3, 4, 5, 6)))
                .andExpect(jsonPath(series + "[0:3].id", contains(this.series.toArray())))
                .andExpect(jsonPath(series + "[3:6].repeticiones", contains(6, 6, 6)))
                .andExpect(jsonPath(series + "[3:6].porcentaje", contains(75.0, 75.0, 75.0)))
                .andExpect(jsonPath(series + "[3:6].ejercicioBaseId",
                        contains(sentadilla.getId(), sentadilla.getId(), sentadilla.getId())));
    }

    @Test
    void reemplazarLasSeriesPoneSoloLasNuevasConLaObservacion() throws Exception {
        String cuatro = "{\"tipoCarga\": \"KILOS_FIJOS\", \"kilos\": 40, \"repeticiones\": 4}";

        enviar(put(RUTA + "/" + id + "/ejercicios/" + ejercicios.get(0) + "/series"), entrenador,
                "{\"series\": [" + cuatro + "], \"observacion\": \"pausa\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series[0].id").isNumber());
        String ejercicio = "$.semanas[0].dias[0].ejercicios[0]";
        leerDesdeLaBase()
                .andExpect(jsonPath(ejercicio + ".series[*].orden", contains(1)))
                .andExpect(jsonPath(ejercicio + ".series[0].kilos").value(40.0))
                .andExpect(jsonPath(ejercicio + ".series[0].repeticiones").value(4))
                .andExpect(jsonPath(ejercicio + ".observacion").value("pausa"));

        enviar(put(RUTA + "/" + id + "/ejercicios/" + ejercicios.get(0) + "/series"), entrenador,
                varias(2, SIN_CARGA))
                .andExpect(status().isOk());
        leerDesdeLaBase()
                .andExpect(jsonPath(ejercicio + ".series[*].orden", contains(1, 2)))
                .andExpect(jsonPath(ejercicio + ".observacion").value("pausa"));
    }

    @Test
    void reemplazarElDiaPoneSoloLosNuevosConBloquesYSeries() throws Exception {
        String cuerpo = """
                {"ejercicios": [
                  {"ejercicioId": %1$d, "observacion": "pausa", "series": [
                    {"tipoCarga": "PORCENTAJE_RM", "porcentaje": 50, "repeticiones": 4},
                    {"tipoCarga": "PORCENTAJE_RM", "porcentaje": 60, "repeticiones": 3}
                  ]},
                  {"ejercicioId": %2$d, "series": [{"tipoCarga": "KILOS_FIJOS", "kilos": 40, "repeticiones": 8}]},
                  {"ejercicioId": %1$d, "combinadoConAnterior": true, "series": [%3$s]}
                ]}
                """.formatted(sentadilla.getId(), prensa.getId(), SIN_CARGA);

        enviar(put(RUTA + "/" + id + "/dias/" + dias.get(0) + "/ejercicios"), entrenador, cuerpo)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].id").isNumber());
        String dia = "$.semanas[0].dias[0]";
        leerDesdeLaBase()
                .andExpect(jsonPath(dia + ".ejercicios[*].orden", contains(1, 2, 3)))
                .andExpect(jsonPath(dia + ".ejercicios[*].ejercicioId",
                        contains(sentadilla.getId(), prensa.getId(), sentadilla.getId())))
                .andExpect(jsonPath(dia + ".ejercicios[*].combinadoConAnterior", contains(false, false, true)))
                .andExpect(jsonPath(dia + ".ejercicios[0].observacion").value("pausa"))
                .andExpect(jsonPath(dia + ".ejercicios[0].series[*].porcentaje", contains(50.0, 60.0)))
                .andExpect(jsonPath(dia + ".ejercicios[1].series[0].kilos").value(40.0))
                .andExpect(jsonPath(dia + ".ejercicios[2].series[0].segundos").value(30))
                .andExpect(jsonPath(dia + ".ejercicios[*].id", not(hasItem(ejercicios.get(0)))));
    }

    @Test
    void quitarUnaSerieRenumeraLasDemas() throws Exception {
        enviar(delete(RUTA + "/" + id + "/series/" + series.get(1)), entrenador, null)
                .andExpect(status().isOk());
        String ruta = "$.semanas[0].dias[0].ejercicios[0].series";
        leerDesdeLaBase()
                .andExpect(jsonPath(ruta + "[*].id", contains(series.get(0), series.get(2))))
                .andExpect(jsonPath(ruta + "[*].orden", contains(1, 2)));
    }

    @Test
    void moverUnaSerieRenumeraSinHuecos() throws Exception {
        enviar(post(RUTA + "/" + id + "/series/" + series.get(2) + "/mover"), entrenador, "{\"posicion\": 1}")
                .andExpect(status().isOk());
        String ruta = "$.semanas[0].dias[0].ejercicios[0].series";
        leerDesdeLaBase()
                .andExpect(jsonPath(ruta + "[*].id", contains(series.get(2), series.get(0), series.get(1))))
                .andExpect(jsonPath(ruta + "[*].orden", contains(1, 2, 3)))
                .andExpect(jsonPath(ruta + "[*].porcentaje", contains(80.0, 70.0, 75.0)));
    }

    @Test
    void reemplazarUnaSerieConservaSuOrden() throws Exception {
        enviar(put(RUTA + "/" + id + "/series/" + series.get(1)), entrenador,
                "{\"tipoCarga\": \"KILOS_FIJOS\", \"kilos\": 50, \"repeticiones\": 5, \"repeticionesParte2\": 2}")
                .andExpect(status().isOk());
        String serie = "$.semanas[0].dias[0].ejercicios[0].series[1]";
        leerDesdeLaBase()
                .andExpect(jsonPath(serie + ".id").value(series.get(1)))
                .andExpect(jsonPath(serie + ".orden").value(2))
                .andExpect(jsonPath(serie + ".tipoCarga").value("KILOS_FIJOS"))
                .andExpect(jsonPath(serie + ".kilos").value(50.0))
                .andExpect(jsonPath(serie + ".repeticionesParte2").value(2))
                .andExpect(jsonPath(serie + ".porcentaje", nullValue()))
                .andExpect(jsonPath(serie + ".ejercicioBaseId", nullValue()));

        // En %, sin base: la del mismo ejercicio (decisión 27).
        enviar(put(RUTA + "/" + id + "/series/" + series.get(1)), entrenador,
                "{\"tipoCarga\": \"PORCENTAJE_RM\", \"porcentaje\": 90, \"segundos\": 20}")
                .andExpect(status().isOk());
        leerDesdeLaBase()
                .andExpect(jsonPath(serie + ".ejercicioBaseId").value(sentadilla.getId()))
                .andExpect(jsonPath(serie + ".segundos").value(20))
                .andExpect(jsonPath(serie + ".kilos", nullValue()));

        enviar(put(RUTA + "/" + id + "/series/" + series.get(1)), entrenador,
                "{\"tipoCarga\": \"PORCENTAJE_RM\", \"porcentaje\": 75, \"alMaximo\": true}")
                .andExpect(status().isOk());
        leerDesdeLaBase()
                .andExpect(jsonPath(serie + ".alMaximo").value(true))
                .andExpect(jsonPath(serie + ".repeticiones", nullValue()))
                .andExpect(jsonPath(serie + ".segundos", nullValue()))
                .andExpect(jsonPath(serie + ".porcentaje").value(75.0));
    }

    // Errores

    @Test
    void datosInvalidosDan400SinCambios() throws Exception {
        String base = RUTA + "/" + id;
        List<Operacion> invalidas = List.of(
                new Operacion(patch(base), "{}"),
                new Operacion(post(base + "/semanas"), "{}"),
                new Operacion(post(base + "/semanas"), "{\"dias\": [{\"numero\": 1, \"ejercicios\": []}, "
                        + "{\"numero\": 1, \"ejercicios\": []}]}"),
                new Operacion(post(base + "/semanas/" + semanas.get(0) + "/mover"), "{\"posicion\": 0}"),
                new Operacion(post(base + "/semanas/" + semanas.get(0) + "/mover"), "{\"posicion\": 4}"),
                new Operacion(post(base + "/semanas/" + semanas.get(0) + "/mover"), "{}"),
                new Operacion(post(base + "/semanas/" + semanas.get(0) + "/dias"), "{\"numero\": 3, \"ejercicios\": []}"),
                new Operacion(post(base + "/semanas/" + semanas.get(0) + "/dias"), "{\"numero\": 8, \"ejercicios\": []}"),
                new Operacion(post(base + "/dias/" + dias.get(0) + "/mover"), "{\"numero\": 3}"),
                new Operacion(post(base + "/dias/" + dias.get(0) + "/mover"), "{\"numero\": 0}"),
                new Operacion(post(base + "/dias/" + dias.get(0) + "/mover"), "{\"numero\": 8}"),
                new Operacion(post(base + "/dias/" + dias.get(0) + "/ejercicios"), "{\"series\": []}"),
                new Operacion(put(base + "/dias/" + dias.get(0) + "/ejercicios"), "{}"),
                new Operacion(put(base + "/dias/" + dias.get(0) + "/ejercicios"), "{\"ejercicios\": []}"),
                new Operacion(put(base + "/dias/" + dias.get(0) + "/ejercicios"),
                        "{\"ejercicios\": [{\"ejercicioId\": " + prensa.getId() + ", \"series\": ["
                                + "{\"tipoCarga\": \"KILOS_FIJOS\", \"repeticiones\": 5}]}]}"),
                new Operacion(post(base + "/ejercicios/" + ejercicios.get(0) + "/bloque"), "{\"series\": []}"),
                new Operacion(post(base + "/ejercicios/" + ejercicios.get(0) + "/mover"), "{\"posicion\": 4}"),
                new Operacion(post(base + "/ejercicios/" + ejercicios.get(0) + "/bloque/mover"), "{\"posicion\": 0}"),
                new Operacion(post(base + "/ejercicios/" + ejercicios.get(0) + "/bloque/mover"), "{\"posicion\": 4}"),
                new Operacion(post(base + "/ejercicios/" + ejercicios.get(0) + "/unir"), null),
                new Operacion(post(base + "/ejercicios/" + ejercicios.get(0) + "/reemplazar"), "{}"),
                new Operacion(post(base + "/ejercicios/" + ejercicios.get(0) + "/series"),
                        "{\"tipoCarga\": \"KILOS_FIJOS\", \"repeticiones\": 5}"),
                new Operacion(post(base + "/ejercicios/" + ejercicios.get(0) + "/series"),
                        "{\"tipoCarga\": \"SIN_CARGA\", \"repeticiones\": 5, \"segundos\": 30}"),
                new Operacion(post(base + "/ejercicios/" + ejercicios.get(0) + "/series/varias"), "{}"),
                new Operacion(post(base + "/ejercicios/" + ejercicios.get(0) + "/series/varias"), varias(0, SIN_CARGA)),
                new Operacion(post(base + "/ejercicios/" + ejercicios.get(0) + "/series/varias"), varias(21, SIN_CARGA)),
                new Operacion(post(base + "/ejercicios/" + ejercicios.get(0) + "/series/varias"),
                        "{\"series\": [" + SIN_CARGA + ", {\"tipoCarga\": \"KILOS_FIJOS\", \"repeticiones\": 5}]}"),
                new Operacion(post(base + "/ejercicios/" + ejercicios.get(0) + "/series/varias"),
                        "{\"series\": [" + SIN_CARGA + ", {\"tipoCarga\": \"PORCENTAJE_RM\", \"porcentaje\": 120, "
                                + "\"repeticiones\": 5}]}"),
                new Operacion(put(base + "/ejercicios/" + ejercicios.get(0) + "/series"), "{}"),
                new Operacion(put(base + "/ejercicios/" + ejercicios.get(0) + "/series"), varias(0, SIN_CARGA)),
                new Operacion(put(base + "/ejercicios/" + ejercicios.get(0) + "/series"), varias(21, SIN_CARGA)),
                new Operacion(post(base + "/series/" + series.get(0) + "/mover"), "{\"posicion\": 4}"),
                new Operacion(put(base + "/series/" + series.get(0)),
                        "{\"tipoCarga\": \"PORCENTAJE_RM\", \"porcentaje\": 120, \"repeticiones\": 5}"),
                new Operacion(put(base + "/series/" + series.get(0)),
                        "{\"tipoCarga\": \"SIN_CARGA\", \"kilos\": 40, \"repeticiones\": 5}"));

        for (Operacion operacion : invalidas) {
            enviar(operacion.request(), entrenador, operacion.cuerpo())
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
            descartarRequestFallido();
        }
        leerDesdeLaBase()
                .andExpect(jsonPath("$.nombre").value("Pretemporada"))
                .andExpect(jsonPath("$.semanas[*].id", contains(semanas.toArray())))
                .andExpect(jsonPath("$.semanas[0].dias[*].numero", contains(1, 3)))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].id", contains(ejercicios.toArray())))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series[*].id", contains(series.toArray())))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series[0].tipoCarga").value("PORCENTAJE_RM"))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].combinadoConAnterior",
                        contains(false, false, false)));
    }

    @Test
    void otroEntrenadorElAdminYUnJugadorRecibenUn403SinCambios() throws Exception {
        for (Usuario usuario : List.of(otroEntrenador, admin, jugador)) {
            for (Operacion operacion : operaciones(id)) {
                enviar(operacion.request(), usuario, operacion.cuerpo())
                        .andExpect(status().isForbidden())
                        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
            }
        }
        leerDesdeLaBase()
                .andExpect(jsonPath("$.nombre").value("Pretemporada"))
                .andExpect(jsonPath("$.semanas[*].id", contains(semanas.toArray())))
                .andExpect(jsonPath("$.semanas[0].dias[*].numero", contains(1, 3)))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].id", contains(ejercicios.toArray())))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series[*].id", contains(series.toArray())));
    }

    @Test
    void unaPlantillaInexistenteDa404() throws Exception {
        for (Operacion operacion : operaciones(999999)) {
            enviar(operacion.request(), entrenador, operacion.cuerpo())
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        }
    }

    @Test
    void unaParteInexistenteODeOtraPlantillaDa404() throws Exception {
        // Otra plantilla del mismo entrenador: sus partes no son de esta.
        String otra = crear(entrenador);
        String base = RUTA + "/" + id;
        int semanaAjena = JsonPath.read(otra, "$.semanas[0].id");
        int diaAjeno = JsonPath.read(otra, "$.semanas[0].dias[0].id");
        int ejercicioAjeno = JsonPath.read(otra, "$.semanas[0].dias[0].ejercicios[0].id");
        int serieAjena = JsonPath.read(otra, "$.semanas[0].dias[0].ejercicios[0].series[0].id");

        for (int semana : List.of(semanaAjena, 999999)) {
            enviar(delete(base + "/semanas/" + semana), entrenador, null).andExpect(status().isNotFound());
            enviar(post(base + "/semanas/" + semana + "/mover"), entrenador, "{\"posicion\": 1}")
                    .andExpect(status().isNotFound());
            enviar(post(base + "/semanas/" + semana + "/dias"), entrenador, "{\"numero\": 7, \"ejercicios\": []}")
                    .andExpect(status().isNotFound());
        }
        for (int dia : List.of(diaAjeno, 999999)) {
            enviar(delete(base + "/dias/" + dia), entrenador, null).andExpect(status().isNotFound());
            enviar(post(base + "/dias/" + dia + "/mover"), entrenador, "{\"numero\": 6}")
                    .andExpect(status().isNotFound());
            enviar(patch(base + "/dias/" + dia), entrenador, "{\"nombre\": \"X\"}").andExpect(status().isNotFound());
            enviar(post(base + "/dias/" + dia + "/ejercicios"), entrenador,
                    "{\"ejercicioId\": " + prensa.getId() + ", \"series\": []}")
                    .andExpect(status().isNotFound());
        }
        for (int ejercicio : List.of(ejercicioAjeno, 999999)) {
            enviar(delete(base + "/ejercicios/" + ejercicio), entrenador, null).andExpect(status().isNotFound());
            enviar(post(base + "/ejercicios/" + ejercicio + "/mover"), entrenador, "{\"posicion\": 1}")
                    .andExpect(status().isNotFound());
            enviar(patch(base + "/ejercicios/" + ejercicio), entrenador, "{\"observacion\": \"X\"}")
                    .andExpect(status().isNotFound());
            enviar(post(base + "/ejercicios/" + ejercicio + "/series"), entrenador, SIN_CARGA)
                    .andExpect(status().isNotFound());
            enviar(post(base + "/ejercicios/" + ejercicio + "/series/varias"), entrenador, DOS_SIN_CARGA)
                    .andExpect(status().isNotFound());
            enviar(post(base + "/ejercicios/" + ejercicio + "/unir"), entrenador, null)
                    .andExpect(status().isNotFound());
            enviar(post(base + "/ejercicios/" + ejercicio + "/separar"), entrenador, null)
                    .andExpect(status().isNotFound());
            enviar(post(base + "/ejercicios/" + ejercicio + "/bloque"), entrenador,
                    "{\"ejercicioId\": " + prensa.getId() + ", \"series\": []}")
                    .andExpect(status().isNotFound());
            enviar(post(base + "/ejercicios/" + ejercicio + "/bloque/mover"), entrenador, "{\"posicion\": 1}")
                    .andExpect(status().isNotFound());
            enviar(post(base + "/ejercicios/" + ejercicio + "/bloque/deshacer"), entrenador, null)
                    .andExpect(status().isNotFound());
            enviar(post(base + "/ejercicios/" + ejercicio + "/bloque/sacar"), entrenador, null)
                    .andExpect(status().isNotFound());
            enviar(patch(base + "/ejercicios/" + ejercicio + "/circuito/vueltas"), entrenador, "{\"vueltas\": 4}")
                    .andExpect(status().isNotFound());
            enviar(post(base + "/ejercicios/" + ejercicio + "/circuito/deshacer"), entrenador, null)
                    .andExpect(status().isNotFound());
        }
        for (int serie : List.of(serieAjena, 999999)) {
            enviar(delete(base + "/series/" + serie), entrenador, null).andExpect(status().isNotFound());
            enviar(post(base + "/series/" + serie + "/mover"), entrenador, "{\"posicion\": 1}")
                    .andExpect(status().isNotFound());
            enviar(put(base + "/series/" + serie), entrenador, SIN_CARGA).andExpect(status().isNotFound());
        }
    }

    @Test
    void unEjercicioOUnaBaseInexistenteDa404() throws Exception {
        String base = RUTA + "/" + id;
        String sinEjercicio = "{\"ejercicioId\": 999999, \"series\": []}";
        String sinBase = "{\"tipoCarga\": \"PORCENTAJE_RM\", \"porcentaje\": 75, \"repeticiones\": 8, "
                + "\"ejercicioBaseId\": 999999}";

        enviar(post(base + "/dias/" + dias.get(0) + "/ejercicios"), entrenador, sinEjercicio)
                .andExpect(status().isNotFound());
        enviar(post(base + "/semanas"), entrenador,
                "{\"dias\": [{\"numero\": 1, \"ejercicios\": [" + sinEjercicio + "]}]}")
                .andExpect(status().isNotFound());
        enviar(post(base + "/ejercicios/" + ejercicios.get(0) + "/series"), entrenador, sinBase)
                .andExpect(status().isNotFound());
        enviar(post(base + "/ejercicios/" + ejercicios.get(0) + "/series/varias"), entrenador,
                "{\"series\": [" + SIN_CARGA + ", " + sinBase + "]}")
                .andExpect(status().isNotFound());
        descartarRequestFallido();
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series[*].id", contains(series.toArray())));
        enviar(put(base + "/series/" + series.get(0)), entrenador, sinBase)
                .andExpect(status().isNotFound());
    }

    // Un ejercicio desactivado no se agrega (decisiones 21 y 80): 409 como
    // ejercicio o como base en el cuerpo. La plantilla lo sigue mostrando y a
    // su ejercicio del día se le pueden agregar series sin base.
    @Test
    void unEjercicioOUnaBaseDesactivadoDa409YLaPlantillaLoSigueMostrando() throws Exception {
        String base = RUTA + "/" + id;
        mvc.perform(post("/api/ejercicios/" + prensa.getId() + "/desactivar").with(conCredenciales(admin)))
                .andExpect(status().isOk());
        // A la base antes de descartar los pedidos fallidos.
        em.flush();
        String conPrensa = "{\"ejercicioId\": " + prensa.getId() + ", \"series\": []}";
        String basePrensa = "{\"tipoCarga\": \"PORCENTAJE_RM\", \"porcentaje\": 75, \"repeticiones\": 8, "
                + "\"ejercicioBaseId\": " + prensa.getId() + "}";

        enviar(post(base + "/dias/" + dias.get(0) + "/ejercicios"), entrenador, conPrensa)
                .andExpect(status().isConflict());
        descartarRequestFallido();
        enviar(post(base + "/ejercicios/" + ejercicios.get(0) + "/bloque"), entrenador, conPrensa)
                .andExpect(status().isConflict());
        descartarRequestFallido();
        enviar(post(base + "/semanas"), entrenador,
                "{\"dias\": [{\"numero\": 1, \"ejercicios\": [" + conPrensa + "]}]}")
                .andExpect(status().isConflict());
        descartarRequestFallido();
        enviar(post(base + "/ejercicios/" + ejercicios.get(0) + "/series"), entrenador, basePrensa)
                .andExpect(status().isConflict());
        descartarRequestFallido();
        enviar(post(base + "/ejercicios/" + ejercicios.get(0) + "/series/varias"), entrenador,
                "{\"series\": [" + SIN_CARGA + ", " + basePrensa + "]}")
                .andExpect(status().isConflict());
        descartarRequestFallido();
        enviar(put(base + "/series/" + series.get(0)), entrenador, basePrensa)
                .andExpect(status().isConflict());
        descartarRequestFallido();

        enviar(post(base + "/ejercicios/" + ejercicios.get(1) + "/series"), entrenador,
                "{\"tipoCarga\": \"PORCENTAJE_RM\", \"porcentaje\": 75, \"repeticiones\": 8}")
                .andExpect(status().isCreated());
        leerDesdeLaBase()
                .andExpect(jsonPath("$.semanas").value(hasSize(3)))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[1].ejercicioId").value(prensa.getId()))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[1].series").value(hasSize(1)))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series").value(hasSize(3)));
    }

    @Test
    void sinTokenDa401() throws Exception {
        for (Operacion operacion : operaciones(id)) {
            MockHttpServletRequestBuilder request = operacion.request();
            if (operacion.cuerpo() != null) {
                request.contentType(MediaType.APPLICATION_JSON).content(operacion.cuerpo());
            }
            mvc.perform(request).andExpect(status().isUnauthorized());
        }
    }

    private long filas(String tabla) {
        return ((Number) em.createNativeQuery("SELECT count(*) FROM " + tabla).getSingleResult()).longValue();
    }

    // Partes cuyo padre ya no existe (no debería haber: hay FK, pero lo
    // comprueba explícitamente).
    private long huerfanas() {
        em.flush();
        return ((Number) em.createNativeQuery("""
                SELECT (SELECT count(*) FROM plantilla_semana s
                          WHERE NOT EXISTS (SELECT 1 FROM plantilla p WHERE p.id = s.plantilla_id))
                     + (SELECT count(*) FROM plantilla_dia d
                          WHERE NOT EXISTS (SELECT 1 FROM plantilla_semana s WHERE s.id = d.semana_id))
                     + (SELECT count(*) FROM plantilla_ejercicio e
                          WHERE NOT EXISTS (SELECT 1 FROM plantilla_dia d WHERE d.id = e.dia_id))
                     + (SELECT count(*) FROM plantilla_serie x
                          WHERE NOT EXISTS (SELECT 1 FROM plantilla_ejercicio e WHERE e.id = x.ejercicio_dia_id))
                """).getSingleResult()).longValue();
    }
}
