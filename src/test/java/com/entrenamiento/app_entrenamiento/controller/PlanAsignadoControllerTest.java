package com.entrenamiento.app_entrenamiento.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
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
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoEjercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSemana;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSerie;
import com.entrenamiento.app_entrenamiento.model.RegistroRM;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoCarga;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManager;

// Lectura y edición del plan asignado (T28): leen el jugador, su entrenador y
// el ADMIN, con la fecha de cada día y los kilos de cada serie según el RM de
// esa fecha; edita el contenido solo su entrenador, sin tocar la plantilla.
class PlanAsignadoControllerTest extends ApiTest {

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    PlanAsignadoRepository planes;

    @Autowired
    EjercicioRepository ejercicios;

    @Autowired
    RegistroRMRepository registrosRM;

    @Autowired
    EntityManager em;

    @Autowired
    Clock clock;

    private Usuario entrenador;
    private Usuario otroEntrenador;
    private Usuario jugador;
    private Usuario otroJugador;
    private Usuario jugadorAjeno;
    private Usuario admin;
    private Ejercicio sentadilla;
    private Ejercicio prensa;

    private LocalDate hoy;
    private LocalDate inicio;
    private int plantilla;
    private int plan;
    private Ids ids;

    // Ids de las partes del plan: semanas 1 a 3; en la semana 1, los días 1 y
    // 3; en el día 1, la sentadilla (e1) con cuatro series y la prensa (e2).
    private record Ids(int s1, int s2, int s3, int d11, int d13, int d21, int e1, int e2, List<Integer> series) {
    }

    @BeforeEach
    void preparar() throws Exception {
        entrenador = datos.entrenador();
        otroEntrenador = datos.entrenador();
        jugador = datos.jugadorDe(entrenador);
        otroJugador = datos.jugadorDe(entrenador);
        jugadorAjeno = datos.jugadorDe(otroEntrenador);
        admin = usuarios.save(new Usuario("Admin", "admin-plan@test", "x", Rol.ADMIN, true));
        sentadilla = datos.ejercicio("P");
        sentadilla.setVideo("https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=10&end=40");
        ejercicios.save(sentadilla);
        prensa = datos.ejercicio("P");

        // El día 1 de la semana 1 es pasado, el de la semana 2 es hoy y el de
        // la semana 3, futuro. La prensa tenía 100 de RM y ahora tiene 120.
        hoy = LocalDate.now(clock);
        inicio = hoy.minusDays(7);
        rm(prensa, 100, hoy.minusDays(10));
        rm(prensa, 120, hoy.minusDays(3));

        plantilla = JsonPath.read(crearPlantilla(), "$.id");
        plan = asignar(jugador);
        ids = idsDe(jugador, plan);
    }

    private void rm(Ejercicio ejercicio, double peso, LocalDate fecha) {
        RegistroRM registro = new RegistroRM(ejercicio, peso, fecha);
        registro.setJugador(jugador);
        registrosRM.save(registro);
    }

    private String crearPlantilla() throws Exception {
        String cuerpo = """
                {"nombre": "Pretemporada", "semanas": [
                  {"dias": [
                    {"numero": 1, "nombre": "Fuerza", "ejercicios": [
                      {"ejercicioId": %1$d, "observacion": "Bajar lento", "series": [
                        {"tipoCarga": "PORCENTAJE_RM", "porcentaje": 75, "repeticiones": 8, "ejercicioBaseId": %2$d},
                        {"tipoCarga": "KILOS_FIJOS", "kilos": 40, "repeticiones": 5, "repeticionesParte2": 3},
                        {"tipoCarga": "SIN_CARGA", "segundos": 30},
                        {"tipoCarga": "PORCENTAJE_RM", "porcentaje": 80, "repeticiones": 3}
                      ]},
                      {"ejercicioId": %2$d, "series": [
                        {"tipoCarga": "PORCENTAJE_RM", "porcentaje": 70, "repeticiones": 10}
                      ]}
                    ]},
                    {"numero": 3, "ejercicios": []}
                  ]},
                  {"dias": [
                    {"numero": 1, "nombre": "Hoy", "ejercicios": [
                      {"ejercicioId": %1$d, "series": [
                        {"tipoCarga": "PORCENTAJE_RM", "porcentaje": 75, "repeticiones": 8, "ejercicioBaseId": %2$d}
                      ]}
                    ]}
                  ]},
                  {"dias": [{"numero": 1, "ejercicios": []}]}
                ]}
                """.formatted(sentadilla.getId(), prensa.getId());
        return mvc.perform(post("/api/plantillas").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    private int asignar(Usuario delJugador) throws Exception {
        String respuesta = mvc.perform(post("/api/plantillas/" + plantilla + "/asignaciones")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jugadorIds\": [" + delJugador.getId() + "], \"fechaInicio\": \"" + inicio + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        bajarALaBase();
        return JsonPath.read(respuesta, "$[0].id");
    }

    private Ids idsDe(Usuario delJugador, int planId) throws Exception {
        String json = mvc.perform(get(rutaJugador(delJugador) + "/planes/" + planId).with(conCredenciales(admin)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String dia = "$.semanas[0].dias[0]";
        return new Ids(
                JsonPath.read(json, "$.semanas[0].id"),
                JsonPath.read(json, "$.semanas[1].id"),
                JsonPath.read(json, "$.semanas[2].id"),
                JsonPath.read(json, dia + ".id"),
                JsonPath.read(json, "$.semanas[0].dias[1].id"),
                JsonPath.read(json, "$.semanas[1].dias[0].id"),
                JsonPath.read(json, dia + ".ejercicios[0].id"),
                JsonPath.read(json, dia + ".ejercicios[1].id"),
                JsonPath.read(json, dia + ".ejercicios[0].series[*].id"));
    }

    private String rutaJugador(Usuario delJugador) {
        return "/api/jugadores/" + delJugador.getId();
    }

    private ResultActions leer(Usuario usuario, String ruta) throws Exception {
        return mvc.perform(get(rutaJugador(jugador) + ruta).with(conCredenciales(usuario)));
    }

    private ResultActions editar(Usuario usuario, MockHttpServletRequestBuilder pedido) throws Exception {
        return mvc.perform(pedido.with(conCredenciales(usuario)));
    }

    // El cuerpo de …/series/varias con la misma serie repetida.
    private static String varias(int cantidad, String serie) {
        return "{\"series\": [" + String.join(", ", Collections.nCopies(cantidad, serie)) + "]}";
    }

    private static MockHttpServletRequestBuilder conCuerpo(MockHttpServletRequestBuilder pedido, String cuerpo) {
        return pedido.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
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

    private PlanAsignado desdeLaBase() {
        bajarALaBase();
        return planes.findById(plan).orElseThrow();
    }

    private String foto(int planId) throws Exception {
        return leer(admin, "/planes/" + planId).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private static String sinCarga() {
        return "{\"tipoCarga\": \"SIN_CARGA\", \"segundos\": 30}";
    }

    // Una operación de edición de cada tipo, sobre el plan y las partes dadas.
    // En este orden se pueden hacer todas seguidas.
    private List<MockHttpServletRequestBuilder> operaciones(int planId, Ids partes) {
        String base = rutaJugador(jugador) + "/planes/" + planId;
        String sinCarga = "{\"tipoCarga\": \"SIN_CARGA\", \"segundos\": 30}";
        return List.of(
                conCuerpo(patch(base), "{\"nombre\": \"Otro\"}"),
                conCuerpo(post(base + "/semanas"), "{\"dias\": []}"),
                delete(base + "/semanas/" + partes.s3()),
                conCuerpo(post(base + "/semanas/" + partes.s1() + "/mover"), "{\"posicion\": 2}"),
                conCuerpo(post(base + "/semanas/" + partes.s1() + "/dias"), "{\"numero\": 5, \"ejercicios\": []}"),
                delete(base + "/dias/" + partes.d13()),
                conCuerpo(patch(base + "/dias/" + partes.d11()), "{\"nombre\": \"Otro\"}"),
                conCuerpo(post(base + "/dias/" + partes.d11() + "/ejercicios"),
                        "{\"ejercicioId\": " + prensa.getId() + ", \"series\": []}"),
                post(base + "/ejercicios/" + partes.e2() + "/unir"),
                post(base + "/ejercicios/" + partes.e2() + "/separar"),
                conCuerpo(post(base + "/ejercicios/" + partes.e2() + "/reemplazar"),
                        "{\"ejercicioId\": " + sentadilla.getId() + "}"),
                delete(base + "/ejercicios/" + partes.e2()),
                conCuerpo(post(base + "/ejercicios/" + partes.e1() + "/bloque"),
                        "{\"ejercicioId\": " + prensa.getId() + ", \"series\": []}"),
                conCuerpo(post(base + "/ejercicios/" + partes.e1() + "/bloque/mover"), "{\"posicion\": 2}"),
                post(base + "/ejercicios/" + partes.e1() + "/bloque/sacar"),
                post(base + "/ejercicios/" + partes.e1() + "/bloque/deshacer"),
                post(base + "/ejercicios/" + partes.e1() + "/circuito/deshacer"),
                conCuerpo(post(base + "/ejercicios/" + partes.e1() + "/mover"), "{\"posicion\": 2}"),
                conCuerpo(patch(base + "/ejercicios/" + partes.e1()), "{\"observacion\": \"Otra\"}"),
                conCuerpo(post(base + "/ejercicios/" + partes.e1() + "/series"), sinCarga),
                conCuerpo(post(base + "/ejercicios/" + partes.e1() + "/series/varias"), varias(2, sinCarga)),
                conCuerpo(post(base + "/series/" + partes.series().get(0) + "/mover"), "{\"posicion\": 2}"),
                conCuerpo(put(base + "/series/" + partes.series().get(0)), sinCarga),
                delete(base + "/series/" + partes.series().get(0)),
                conCuerpo(put(base + "/dias/" + partes.d11() + "/ejercicios"),
                        "{\"ejercicios\": [{\"ejercicioId\": " + prensa.getId() + ", \"series\": []}]}"));
    }

    // Lectura

    @Test
    void elJugadorSuEntrenadorYElAdminLeenElPlanActivoConFechasYKilos() throws Exception {
        String dia = "$.semanas[0].dias[0]";
        String series = dia + ".ejercicios[0].series";
        for (Usuario usuario : List.of(jugador, entrenador, admin)) {
            leer(usuario, "/plan")
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.id").value(plan))
                    .andExpect(jsonPath("$.jugadorId").value(jugador.getId()))
                    .andExpect(jsonPath("$.plantillaId").value(plantilla))
                    .andExpect(jsonPath("$.nombre").value("Pretemporada"))
                    .andExpect(jsonPath("$.fechaInicio").value(inicio.toString()))
                    .andExpect(jsonPath("$.activo").value(true))
                    .andExpect(jsonPath("$.semanas", hasSize(3)))
                    .andExpect(jsonPath(dia + ".nombre").value("Fuerza"))
                    .andExpect(jsonPath(dia + ".fechaOriginal").value(inicio.toString()))
                    .andExpect(jsonPath(dia + ".fechaActual").value(inicio.toString()))
                    .andExpect(jsonPath("$.semanas[0].dias[1].fechaActual").value(inicio.plusDays(2).toString()))
                    .andExpect(jsonPath("$.semanas[2].dias[0].fechaActual").value(hoy.plusDays(7).toString()))
                    .andExpect(jsonPath(dia + ".ejercicios[0].ejercicioVideo")
                            .value("https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=10&end=40"))
                    .andExpect(jsonPath(dia + ".ejercicios[1].ejercicioVideo", nullValue()))
                    .andExpect(jsonPath(dia + ".ejercicios[0].observacion").value("Bajar lento"))
                    .andExpect(jsonPath(series + "[*].tipoCarga",
                            contains("PORCENTAJE_RM", "KILOS_FIJOS", "SIN_CARGA", "PORCENTAJE_RM")))
                    .andExpect(jsonPath(series + "[0].porcentaje").value(75.0))
                    .andExpect(jsonPath(series + "[0].ejercicioBaseId").value(prensa.getId()))
                    .andExpect(jsonPath(series + "[1].repeticionesParte2").value(3))
                    .andExpect(jsonPath(series + "[2].segundos").value(30))
                    .andExpect(jsonPath(series + "[3].ejercicioBaseId").value(sentadilla.getId()));
        }
    }

    @Test
    void laLecturaTraeTerminadoEnNullYMarcado() throws Exception {
        String terminado = "$.semanas[0].dias[0].terminadoEn";
        leer(jugador, "/plan").andExpect(jsonPath(terminado, nullValue()));

        editar(jugador, post(rutaJugador(jugador) + "/planes/" + plan + "/dias/" + ids.d11() + "/terminado"))
                .andExpect(status().isOk());

        leer(jugador, "/plan").andExpect(jsonPath(terminado).isNotEmpty());
    }

    // Día pasado: 75 % y 70 % del RM de 100 que regía entonces; hoy: 75 % del
    // RM actual de 120. Kilos fijos, los kilos; sin carga o sin RM, null.
    @Test
    void losKilosSalenDelTipoDeCargaYDelRmSegunLaFecha() throws Exception {
        String series = "$.semanas[0].dias[0].ejercicios[0].series";
        leer(jugador, "/plan")
                .andExpect(status().isOk())
                .andExpect(jsonPath(series + "[0].kilos").value(75.0))
                .andExpect(jsonPath(series + "[1].kilos").value(40.0))
                .andExpect(jsonPath(series + "[2].kilos", nullValue()))
                .andExpect(jsonPath(series + "[3].kilos", nullValue()))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[1].series[0].kilos").value(70.0))
                .andExpect(jsonPath("$.semanas[1].dias[0].fechaActual").value(hoy.toString()))
                .andExpect(jsonPath("$.semanas[1].dias[0].ejercicios[0].series[0].kilos").value(90.0));
    }

    @Test
    void laListaTraeTodosSusPlanesYUnoInactivoSeLeePorId() throws Exception {
        int nuevo = asignar(jugador);

        leer(jugador, "/planes")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains(nuevo, plan)))
                .andExpect(jsonPath("$[*].activo", contains(true, false)))
                .andExpect(jsonPath("$[0].plantillaId").value(plantilla))
                .andExpect(jsonPath("$[0].semanas").value(3))
                .andExpect(jsonPath("$[0].asignadoEn").isNotEmpty());
        leer(entrenador, "/planes/" + plan)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(plan))
                .andExpect(jsonPath("$.activo").value(false))
                .andExpect(jsonPath("$.semanas[1].dias[0].ejercicios[0].series[0].kilos").value(90.0));
        leer(admin, "/plan").andExpect(jsonPath("$.id").value(nuevo));
    }

    @Test
    void otroEntrenadorYOtroJugadorReciben403AlLeer() throws Exception {
        for (Usuario usuario : List.of(otroEntrenador, jugadorAjeno, otroJugador)) {
            for (String ruta : List.of("/plan", "/planes", "/planes/" + plan)) {
                leer(usuario, ruta)
                        .andExpect(status().isForbidden())
                        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
            }
        }
    }

    @Test
    void sinPlanActivoUnJugadorInexistenteOUnPlanDeOtroJugadorDan404() throws Exception {
        int delOtro = asignar(otroJugador);

        mvc.perform(get("/api/jugadores/" + jugadorAjeno.getId() + "/plan").with(conCredenciales(otroEntrenador)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/jugadores/999999/plan").with(conCredenciales(admin)))
                .andExpect(status().isNotFound());
        leer(entrenador, "/planes/" + delOtro).andExpect(status().isNotFound());
        leer(entrenador, "/planes/999999").andExpect(status().isNotFound());
    }

    @Test
    void sinCredencialesLeerDa401() throws Exception {
        for (String ruta : List.of("/plan", "/planes", "/planes/" + plan)) {
            mvc.perform(get(rutaJugador(jugador) + ruta)).andExpect(status().isUnauthorized());
        }
    }

    // Edición

    @Test
    void renombrarElPlanUnDiaYCambiarUnaObservacion() throws Exception {
        String base = rutaJugador(jugador) + "/planes/" + plan;
        editar(entrenador, conCuerpo(patch(base), "{\"nombre\": \" Fuerza máxima \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Fuerza máxima"));
        editar(entrenador, conCuerpo(patch(base + "/dias/" + ids.d11()), "{\"nombre\": \" Pierna \"}"))
                .andExpect(status().isOk());
        editar(entrenador, conCuerpo(patch(base + "/dias/" + ids.d13()), "{\"nombre\": \"\"}"))
                .andExpect(status().isOk());
        editar(entrenador, conCuerpo(patch(base + "/ejercicios/" + ids.e1()), "{\"observacion\": null}"))
                .andExpect(status().isOk());
        editar(entrenador, conCuerpo(patch(base + "/ejercicios/" + ids.e2()), "{\"observacion\": \" Lento \"}"))
                .andExpect(status().isOk());

        PlanAsignado leido = desdeLaBase();
        PlanAsignadoSemana semana = leido.getSemanas().get(0);
        assertThat(leido.getNombre()).isEqualTo("Fuerza máxima");
        assertThat(semana.getDias()).extracting(PlanAsignadoDia::getNombre).containsExactly("Pierna", null);
        assertThat(semana.getDias().get(0).getEjercicios()).extracting(PlanAsignadoEjercicio::getObservacion)
                .containsExactly(null, "Lento");
    }

    @Test
    void agregarUnaSemanaYUnDiaLesDaLaFechaDeSuNumero() throws Exception {
        String base = rutaJugador(jugador) + "/planes/" + plan;
        editar(entrenador, conCuerpo(post(base + "/semanas"), """
                {"dias": [{"numero": 2, "nombre": "Extra", "ejercicios": [
                  {"ejercicioId": %d, "series": [{"tipoCarga": "PORCENTAJE_RM", "porcentaje": 50, "repeticiones": 5}]}
                ]}]}
                """.formatted(prensa.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.semanas[3].numero").value(4))
                .andExpect(jsonPath("$.semanas[3].dias[0].id").isNumber())
                .andExpect(jsonPath("$.semanas[3].dias[0].fechaActual").value(inicio.plusDays(22).toString()))
                .andExpect(jsonPath("$.semanas[3].dias[0].ejercicios[0].series[0].kilos").value(60.0));
        editar(entrenador, conCuerpo(post(base + "/semanas/" + ids.s1() + "/dias"),
                "{\"numero\": 5, \"ejercicios\": []}"))
                .andExpect(status().isCreated());

        PlanAsignado leido = desdeLaBase();
        assertThat(leido.getSemanas()).extracting(PlanAsignadoSemana::getNumero).containsExactly(1, 2, 3, 4);
        PlanAsignadoDia extra = leido.getSemanas().get(3).getDias().get(0);
        assertThat(extra.getNombre()).isEqualTo("Extra");
        assertThat(extra.getFechaOriginal()).isEqualTo(inicio.plusDays(22));
        assertThat(extra.getFechaActual()).isEqualTo(inicio.plusDays(22));
        assertThat(extra.getEjercicios().get(0).getSeries().get(0).getEjercicioBase().getId())
                .isEqualTo(prensa.getId());
        List<PlanAsignadoDia> semana1 = leido.getSemanas().get(0).getDias();
        assertThat(semana1).extracting(PlanAsignadoDia::getNumero).containsExactly(1, 3, 5);
        assertThat(semana1.get(2).getFechaOriginal()).isEqualTo(inicio.plusDays(4));
        assertThat(semana1.get(2).getFechaActual()).isEqualTo(inicio.plusDays(4));
    }

    @Test
    void quitarYMoverSemanasRenumeraYCorreLasFechas() throws Exception {
        String base = rutaJugador(jugador) + "/planes/" + plan;
        editar(entrenador, delete(base + "/semanas/" + ids.s1()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[*].id", contains(ids.s2(), ids.s3())))
                .andExpect(jsonPath("$.semanas[0].dias[0].fechaActual").value(inicio.toString()));

        PlanAsignado leido = desdeLaBase();
        assertThat(leido.getSemanas()).extracting(PlanAsignadoSemana::getNumero).containsExactly(1, 2);
        assertThat(leido.getSemanas().get(0).getDias().get(0).getFechaOriginal()).isEqualTo(inicio);
        assertThat(leido.getSemanas().get(1).getDias().get(0).getFechaActual()).isEqualTo(inicio.plusDays(7));

        editar(entrenador, conCuerpo(post(base + "/semanas/" + ids.s3() + "/mover"), "{\"posicion\": 1}"))
                .andExpect(status().isOk());

        leido = desdeLaBase();
        assertThat(leido.getSemanas()).extracting(PlanAsignadoSemana::getId).containsExactly(ids.s3(), ids.s2());
        assertThat(leido.getSemanas()).extracting(PlanAsignadoSemana::getNumero).containsExactly(1, 2);
        PlanAsignadoDia movido = leido.getSemanas().get(0).getDias().get(0);
        assertThat(movido.getFechaOriginal()).isEqualTo(inicio);
        assertThat(movido.getFechaActual()).isEqualTo(inicio);
        assertThat(leido.getSemanas().get(1).getDias().get(0).getFechaActual()).isEqualTo(inicio.plusDays(7));
    }

    @Test
    void quitarUnDiaDejaALosDemasConSuNumeroYSuFecha() throws Exception {
        editar(entrenador, delete(rutaJugador(jugador) + "/planes/" + plan + "/dias/" + ids.d11()))
                .andExpect(status().isOk());

        List<PlanAsignadoDia> dias = desdeLaBase().getSemanas().get(0).getDias();
        assertThat(dias).extracting(PlanAsignadoDia::getId).containsExactly(ids.d13());
        assertThat(dias.get(0).getNumero()).isEqualTo(3);
        assertThat(dias.get(0).getFechaActual()).isEqualTo(inicio.plusDays(2));
    }

    @Test
    void agregarQuitarYMoverEjerciciosRenumeraSinHuecos() throws Exception {
        String base = rutaJugador(jugador) + "/planes/" + plan;
        editar(entrenador, conCuerpo(post(base + "/dias/" + ids.d11() + "/ejercicios"), """
                {"ejercicioId": %d, "observacion": " Final ", "series": [
                  {"tipoCarga": "PORCENTAJE_RM", "porcentaje": 60, "repeticiones": 5}
                ]}
                """.formatted(prensa.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[2].orden").value(3))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[2].series[0].kilos").value(60.0));
        editar(entrenador, delete(base + "/ejercicios/" + ids.e1())).andExpect(status().isOk());
        String json = editar(entrenador, conCuerpo(post(base + "/ejercicios/" + ids.e2() + "/mover"),
                "{\"posicion\": 2}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        int agregado = JsonPath.read(json, "$.semanas[0].dias[0].ejercicios[0].id");

        List<PlanAsignadoEjercicio> delDia = desdeLaBase().getSemanas().get(0).getDias().get(0).getEjercicios();
        assertThat(delDia).extracting(PlanAsignadoEjercicio::getId).containsExactly(agregado, ids.e2());
        assertThat(delDia).extracting(PlanAsignadoEjercicio::getOrden).containsExactly(1, 2);
        assertThat(delDia.get(0).getObservacion()).isEqualTo("Final");
        assertThat(delDia.get(0).getSeries().get(0).getEjercicioBase().getId()).isEqualTo(prensa.getId());
    }

    // Bloques (decisión 121)

    private List<Boolean> combinadosDelPrimerDia() {
        return desdeLaBase().getSemanas().get(0).getDias().get(0).getEjercicios().stream()
                .map(PlanAsignadoEjercicio::isCombinadoConAnterior).toList();
    }

    @Test
    void unirYSepararEnElPlanYMoverOQuitarSacanDelBloque() throws Exception {
        String base = rutaJugador(jugador) + "/planes/" + plan;
        editar(entrenador, post(base + "/ejercicios/" + ids.e2() + "/unir"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].combinadoConAnterior", contains(false, true)));
        assertThat(combinadosDelPrimerDia()).containsExactly(false, true);

        editar(entrenador, post(base + "/ejercicios/" + ids.e2() + "/separar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].combinadoConAnterior", contains(false, false)));
        assertThat(combinadosDelPrimerDia()).containsExactly(false, false);

        // Mover dentro del bloque lo reordena sin sacarlo.
        editar(entrenador, post(base + "/ejercicios/" + ids.e2() + "/unir")).andExpect(status().isOk());
        editar(entrenador, conCuerpo(post(base + "/ejercicios/" + ids.e2() + "/mover"), "{\"posicion\": 1}"))
                .andExpect(status().isOk());
        assertThat(desdeLaBase().getSemanas().get(0).getDias().get(0).getEjercicios())
                .extracting(PlanAsignadoEjercicio::getId).containsExactly(ids.e2(), ids.e1());
        assertThat(combinadosDelPrimerDia()).containsExactly(false, true);

        // Al quitar el primero, el siguiente queda primero y solo.
        editar(entrenador, delete(base + "/ejercicios/" + ids.e2())).andExpect(status().isOk());
        assertThat(combinadosDelPrimerDia()).containsExactly(false);
    }

    @Test
    void agregarAlBloqueEnMedioDelDiaMoverDeshacerSacarYMoverEnBordeDelBloque() throws Exception {
        String base = rutaJugador(jugador) + "/planes/" + plan;
        // [e1, e2] -> agregar al bloque desde e1 inserta después de e1, antes de e2, con combinadoConAnterior = true.
        String resp = editar(entrenador, conCuerpo(post(base + "/ejercicios/" + ids.e1() + "/bloque"), """
                {"ejercicioId": %d, "observacion": " Al bloque ", "combinadoConAnterior": false, "series": [
                  {"tipoCarga": "PORCENTAJE_RM", "porcentaje": 60, "repeticiones": 5}
                ]}
                """.formatted(prensa.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].orden", contains(1, 2, 3)))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].combinadoConAnterior",
                        contains(false, true, false)))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[1].series[0].kilos").value(60.0))
                .andReturn().getResponse().getContentAsString();
        int enBloque = JsonPath.read(resp, "$.semanas[0].dias[0].ejercicios[1].id");

        // Mover bloque [e1, enBloque] a posición 2 -> [e2], [e1, enBloque].
        editar(entrenador, conCuerpo(post(base + "/ejercicios/" + ids.e1() + "/bloque/mover"), "{\"posicion\": 2}"))
                .andExpect(status().isOk());
        assertThat(desdeLaBase().getSemanas().get(0).getDias().get(0).getEjercicios())
                .extracting(PlanAsignadoEjercicio::getId).containsExactly(ids.e2(), ids.e1(), enBloque);
        assertThat(combinadosDelPrimerDia()).containsExactly(false, false, true);

        // Mover enBloque al borde (posición 1, fuera del bloque) lo saca dejando e1 suelto.
        editar(entrenador, conCuerpo(post(base + "/ejercicios/" + enBloque + "/mover"), "{\"posicion\": 1}"))
                .andExpect(status().isOk());
        assertThat(combinadosDelPrimerDia()).containsExactly(false, false, false);

        // Unir los 3, sacar del medio (e2), sacar inicio y fin, y deshacer.
        editar(entrenador, post(base + "/ejercicios/" + ids.e2() + "/unir")).andExpect(status().isOk());
        editar(entrenador, post(base + "/ejercicios/" + ids.e1() + "/unir")).andExpect(status().isOk());
        // [enBloque, e2, e1] -> sacar e2 (medio) -> [enBloque, e1], [e2].
        editar(entrenador, post(base + "/ejercicios/" + ids.e2() + "/bloque/sacar")).andExpect(status().isOk());
        assertThat(desdeLaBase().getSemanas().get(0).getDias().get(0).getEjercicios())
                .extracting(PlanAsignadoEjercicio::getId).containsExactly(enBloque, ids.e1(), ids.e2());
        assertThat(combinadosDelPrimerDia()).containsExactly(false, true, false);

        // Sacar inicio (enBloque) -> [enBloque], [e1], [e2].
        editar(entrenador, post(base + "/ejercicios/" + enBloque + "/bloque/sacar")).andExpect(status().isOk());
        assertThat(combinadosDelPrimerDia()).containsExactly(false, false, false);

        // Armar bloque y deshacerlo.
        editar(entrenador, post(base + "/ejercicios/" + ids.e1() + "/unir")).andExpect(status().isOk());
        editar(entrenador, post(base + "/ejercicios/" + enBloque + "/bloque/deshacer")).andExpect(status().isOk());
        assertThat(combinadosDelPrimerDia()).containsExactly(false, false, false);
    }

    // Reemplazar un ejercicio

    @Test
    void reemplazarCambiaElEjercicioYLaBaseDeSusSeriesSinTocarLasDemas() throws Exception {
        String base = rutaJugador(jugador) + "/planes/" + plan;
        editar(entrenador, conCuerpo(post(base + "/ejercicios/" + ids.e1() + "/reemplazar"),
                "{\"ejercicioId\": " + prensa.getId() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].id").value(ids.e1()))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].ejercicioId").value(prensa.getId()))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].observacion").value("Bajar lento"));

        PlanAsignadoEjercicio reemplazado = desdeLaBase().getSemanas().get(0).getDias().get(0).getEjercicios().get(0);
        assertThat(reemplazado.getEjercicio().getId()).isEqualTo(prensa.getId());
        assertThat(reemplazado.getSeries()).extracting(PlanAsignadoSerie::getId).containsExactlyElementsOf(ids.series());
        assertThat(reemplazado.getSeries()).extracting(serie -> serie.getEjercicioBase() == null
                ? null : serie.getEjercicioBase().getId())
                .containsExactly(prensa.getId(), null, null, prensa.getId());
    }

    @Test
    void reemplazarConUnaSerieHechaOSinEjercicioDa409O400() throws Exception {
        String base = rutaJugador(jugador) + "/planes/" + plan;
        editar(jugador, conCuerpo(post(base + "/series/" + ids.series().get(0) + "/resultado"),
                "{\"peso\": 50, \"repeticiones\": 5}"))
                .andExpect(status().isCreated());

        editar(entrenador, conCuerpo(post(base + "/ejercicios/" + ids.e1() + "/reemplazar"),
                "{\"ejercicioId\": " + prensa.getId() + "}"))
                .andExpect(status().isConflict());
        editar(entrenador, conCuerpo(post(base + "/ejercicios/" + ids.e2() + "/reemplazar"), "{}"))
                .andExpect(status().isBadRequest());
        assertThat(desdeLaBase().getSemanas().get(0).getDias().get(0).getEjercicios())
                .extracting(delDia -> delDia.getEjercicio().getId())
                .containsExactly(sentadilla.getId(), prensa.getId());
    }

    @Test
    void reemplazarLasSeriesPoneSoloLasNuevasYConUnaHechaDa409() throws Exception {
        String base = rutaJugador(jugador) + "/planes/" + plan;
        String cuatro = "{\"tipoCarga\": \"KILOS_FIJOS\", \"kilos\": 40, \"repeticiones\": 4}";
        editar(entrenador, conCuerpo(put(base + "/ejercicios/" + ids.e2() + "/series"),
                "{\"series\": [" + cuatro + ", " + cuatro + "], \"observacion\": \"pausa\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[1].series[*].kilos", contains(40.0, 40.0)))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[1].observacion").value("pausa"));
        List<PlanAsignadoSerie> leidas = desdeLaBase().getSemanas().get(0).getDias().get(0)
                .getEjercicios().get(1).getSeries();
        assertThat(leidas).extracting(PlanAsignadoSerie::getOrden).containsExactly(1, 2);

        editar(jugador, conCuerpo(post(base + "/series/" + ids.series().get(0) + "/resultado"),
                "{\"peso\": 50, \"repeticiones\": 5}"))
                .andExpect(status().isCreated());
        editar(entrenador, conCuerpo(put(base + "/ejercicios/" + ids.e1() + "/series"), "{\"series\": [" + cuatro + "]}"))
                .andExpect(status().isConflict());
        assertThat(desdeLaBase().getSemanas().get(0).getDias().get(0).getEjercicios().get(0).getSeries())
                .extracting(PlanAsignadoSerie::getId).isEqualTo(ids.series());
    }

    @Test
    void reemplazarElDiaPoneSoloLosNuevosYConUnaSerieHechaDa409() throws Exception {
        String base = rutaJugador(jugador) + "/planes/" + plan;
        String cuerpo = "{\"ejercicios\": [{\"ejercicioId\": " + prensa.getId() + ", \"observacion\": \"pausa\", "
                + "\"series\": [{\"tipoCarga\": \"PORCENTAJE_RM\", \"porcentaje\": 50, \"repeticiones\": 4}]}, "
                + "{\"ejercicioId\": " + sentadilla.getId() + ", \"combinadoConAnterior\": true, \"series\": ["
                + sinCarga() + ", " + sinCarga() + "]}]}";
        editar(entrenador, conCuerpo(put(base + "/dias/" + ids.d11() + "/ejercicios"), cuerpo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series[0].kilos").value(50.0))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].observacion").value("pausa"));
        List<PlanAsignadoEjercicio> delDia = desdeLaBase().getSemanas().get(0).getDias().get(0).getEjercicios();
        assertThat(delDia).extracting(PlanAsignadoEjercicio::getOrden).containsExactly(1, 2);
        assertThat(delDia).extracting(ejercicio -> ejercicio.getEjercicio().getId())
                .containsExactly(prensa.getId(), sentadilla.getId());
        assertThat(delDia).extracting(PlanAsignadoEjercicio::isCombinadoConAnterior).containsExactly(false, true);
        assertThat(delDia.get(1).getSeries()).extracting(PlanAsignadoSerie::getOrden).containsExactly(1, 2);

        int hecha = delDia.get(0).getSeries().get(0).getId();
        editar(jugador, conCuerpo(post(base + "/series/" + hecha + "/resultado"), "{\"peso\": 50, \"repeticiones\": 4}"))
                .andExpect(status().isCreated());
        editar(entrenador, conCuerpo(put(base + "/dias/" + ids.d11() + "/ejercicios"), cuerpo))
                .andExpect(status().isConflict());
        assertThat(desdeLaBase().getSemanas().get(0).getDias().get(0).getEjercicios())
                .extracting(PlanAsignadoEjercicio::getId).isEqualTo(delDia.stream().map(PlanAsignadoEjercicio::getId).toList());
    }

    @Test
    void unaPlantillaConUnBloqueSeAsignaYElJugadorLoVe() throws Exception {
        String json = mvc.perform(get("/api/plantillas/" + plantilla).with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        int segundo = JsonPath.read(json, "$.semanas[0].dias[0].ejercicios[1].id");
        mvc.perform(post("/api/plantillas/" + plantilla + "/ejercicios/" + segundo + "/unir")
                        .with(conCredenciales(entrenador)))
                .andExpect(status().isOk());
        bajarALaBase();

        int nuevo = asignar(jugador);

        leer(jugador, "/plan")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(nuevo))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[*].combinadoConAnterior", contains(false, true)))
                .andExpect(jsonPath("$.semanas[1].dias[0].ejercicios[*].combinadoConAnterior", contains(false)));
    }

    @Test
    void agregarQuitarMoverYReemplazarSeriesRenumeraSinHuecos() throws Exception {
        String base = rutaJugador(jugador) + "/planes/" + plan;
        List<Integer> series = ids.series();
        editar(entrenador, conCuerpo(post(base + "/ejercicios/" + ids.e1() + "/series"),
                "{\"tipoCarga\": \"KILOS_FIJOS\", \"kilos\": 50, \"repeticiones\": 2}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series[4].orden").value(5))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series[4].kilos").value(50.0));
        editar(entrenador, delete(base + "/series/" + series.get(1))).andExpect(status().isOk());
        editar(entrenador, conCuerpo(post(base + "/series/" + series.get(3) + "/mover"), "{\"posicion\": 1}"))
                .andExpect(status().isOk());
        // 50 % del RM de la prensa en el día pasado: 50 kg.
        editar(entrenador, conCuerpo(put(base + "/series/" + series.get(0)), """
                {"tipoCarga": "PORCENTAJE_RM", "porcentaje": 50, "repeticiones": 6, "ejercicioBaseId": %d}
                """.formatted(prensa.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series[1].kilos").value(50.0));

        List<PlanAsignadoSerie> leidas = desdeLaBase().getSemanas().get(0).getDias().get(0)
                .getEjercicios().get(0).getSeries();
        assertThat(leidas).extracting(PlanAsignadoSerie::getId)
                .startsWith(series.get(3), series.get(0), series.get(2));
        assertThat(leidas).extracting(PlanAsignadoSerie::getOrden).containsExactly(1, 2, 3, 4);
        assertThat(leidas).extracting(PlanAsignadoSerie::getTipoCarga).containsExactly(
                TipoCarga.PORCENTAJE_RM, TipoCarga.PORCENTAJE_RM, TipoCarga.SIN_CARGA, TipoCarga.KILOS_FIJOS);
        assertThat(leidas.get(1).getRepeticiones()).isEqualTo(6);
        assertThat(leidas.get(1).getPorcentajeRm()).isEqualTo(50.0);

        editar(entrenador, conCuerpo(put(base + "/series/" + series.get(0)),
                "{\"tipoCarga\": \"KILOS_FIJOS\", \"kilos\": 60, \"alMaximo\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series[1].alMaximo").value(true))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series[1].repeticiones", nullValue()))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series[1].kilos").value(60.0));
    }

    @Test
    void agregarVariasSeriesLasPoneAlFinal() throws Exception {
        String base = rutaJugador(jugador) + "/planes/" + plan;
        String dos = "{\"tipoCarga\": \"KILOS_FIJOS\", \"kilos\": 50, \"repeticiones\": 2}";
        editar(entrenador, conCuerpo(post(base + "/ejercicios/" + ids.e1() + "/series/varias"), varias(3, dos)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series[6].id").isNumber())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series[4:7].kilos", contains(50.0, 50.0, 50.0)));

        List<PlanAsignadoSerie> leidas = desdeLaBase().getSemanas().get(0).getDias().get(0)
                .getEjercicios().get(0).getSeries();
        assertThat(leidas).extracting(PlanAsignadoSerie::getOrden).containsExactly(1, 2, 3, 4, 5, 6, 7);
        assertThat(leidas.subList(0, 4)).extracting(PlanAsignadoSerie::getId).isEqualTo(ids.series());
        assertThat(leidas.subList(4, 7)).allSatisfy(serie -> {
            assertThat(serie.getTipoCarga()).isEqualTo(TipoCarga.KILOS_FIJOS);
            assertThat(serie.getRepeticiones()).isEqualTo(2);
            assertThat(serie.getKilos()).isEqualTo(50.0);
        });
    }

    @Test
    void editarElPlanNoCambiaLaPlantilla() throws Exception {
        String antes = mvc.perform(get("/api/plantillas/" + plantilla).with(conCredenciales(entrenador)))
                .andReturn().getResponse().getContentAsString();

        for (MockHttpServletRequestBuilder operacion : operaciones(plan, ids)) {
            editar(entrenador, operacion).andExpect(status().is2xxSuccessful());
        }
        bajarALaBase();

        mvc.perform(get("/api/plantillas/" + plantilla).with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(content().json(antes, true));
    }

    @Test
    void datosInvalidosDan400SinCambios() throws Exception {
        String foto = foto(plan);
        String base = rutaJugador(jugador) + "/planes/" + plan;
        for (MockHttpServletRequestBuilder pedido : List.of(
                conCuerpo(patch(base), "{\"nombre\": \" \"}"),
                conCuerpo(post(base + "/semanas"), "{\"dias\": [{\"numero\": 8, \"ejercicios\": []}]}"),
                conCuerpo(post(base + "/semanas/" + ids.s1() + "/dias"), "{\"numero\": 3, \"ejercicios\": []}"),
                conCuerpo(post(base + "/semanas/" + ids.s1() + "/mover"), "{\"posicion\": 4}"),
                conCuerpo(post(base + "/ejercicios/" + ids.e1() + "/mover"), "{\"posicion\": 0}"),
                conCuerpo(post(base + "/ejercicios/" + ids.e1() + "/bloque/mover"), "{\"posicion\": 3}"),
                conCuerpo(post(base + "/ejercicios/" + ids.e1() + "/bloque"), "{\"series\": []}"),
                post(base + "/ejercicios/" + ids.e1() + "/unir"),
                conCuerpo(post(base + "/ejercicios/" + ids.e1() + "/series"),
                        "{\"tipoCarga\": \"KILOS_FIJOS\", \"porcentaje\": 70, \"repeticiones\": 5}"),
                conCuerpo(put(base + "/series/" + ids.series().get(0)),
                        "{\"tipoCarga\": \"SIN_CARGA\", \"repeticiones\": 5, \"segundos\": 30}"),
                conCuerpo(put(base + "/dias/" + ids.d11() + "/ejercicios"), "{}"),
                conCuerpo(put(base + "/dias/" + ids.d11() + "/ejercicios"), "{\"ejercicios\": []}"),
                conCuerpo(put(base + "/ejercicios/" + ids.e1() + "/series"), "{}"),
                conCuerpo(put(base + "/ejercicios/" + ids.e1() + "/series"), varias(0, sinCarga())),
                conCuerpo(put(base + "/ejercicios/" + ids.e1() + "/series"), varias(21, sinCarga())),
                conCuerpo(post(base + "/ejercicios/" + ids.e1() + "/series/varias"), "{}"),
                conCuerpo(post(base + "/ejercicios/" + ids.e1() + "/series/varias"), varias(0, sinCarga())),
                conCuerpo(post(base + "/ejercicios/" + ids.e1() + "/series/varias"), varias(21, sinCarga())),
                conCuerpo(post(base + "/ejercicios/" + ids.e1() + "/series/varias"), "{\"series\": [" + sinCarga()
                        + ", {\"tipoCarga\": \"KILOS_FIJOS\", \"porcentaje\": 70, \"repeticiones\": 5}]}"))) {
            editar(entrenador, pedido)
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        }
        bajarALaBase();
        assertThat(foto(plan)).isEqualTo(foto);
    }

    // Un ejercicio desactivado no se agrega al plan (decisiones 21 y 80): 409
    // como ejercicio o como base en el cuerpo, sin cambios. El plan lo sigue
    // mostrando, con sus kilos.
    @Test
    void unEjercicioOUnaBaseDesactivadoDa409SinCambiosYElPlanLoSigueMostrando() throws Exception {
        mvc.perform(post("/api/ejercicios/" + prensa.getId() + "/desactivar").with(conCredenciales(admin)))
                .andExpect(status().isOk());
        bajarALaBase();
        String foto = foto(plan);
        String base = rutaJugador(jugador) + "/planes/" + plan;
        String conPrensa = "{\"ejercicioId\": " + prensa.getId() + ", \"series\": []}";
        String basePrensa = "{\"tipoCarga\": \"PORCENTAJE_RM\", \"porcentaje\": 50, \"repeticiones\": 6, "
                + "\"ejercicioBaseId\": " + prensa.getId() + "}";
        for (MockHttpServletRequestBuilder pedido : List.of(
                conCuerpo(post(base + "/dias/" + ids.d11() + "/ejercicios"), conPrensa),
                conCuerpo(put(base + "/dias/" + ids.d11() + "/ejercicios"), "{\"ejercicios\": [" + conPrensa + "]}"),
                conCuerpo(post(base + "/ejercicios/" + ids.e1() + "/bloque"), conPrensa),
                conCuerpo(post(base + "/semanas"),
                        "{\"dias\": [{\"numero\": 1, \"ejercicios\": [" + conPrensa + "]}]}"),
                conCuerpo(post(base + "/semanas/" + ids.s1() + "/dias"),
                        "{\"numero\": 5, \"ejercicios\": [" + conPrensa + "]}"),
                conCuerpo(post(base + "/ejercicios/" + ids.e1() + "/series"), basePrensa),
                conCuerpo(post(base + "/ejercicios/" + ids.e1() + "/series/varias"),
                        "{\"series\": [" + sinCarga() + ", " + basePrensa + "]}"),
                conCuerpo(put(base + "/series/" + ids.series().get(1)), basePrensa))) {
            editar(entrenador, pedido)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value("El ejercicio " + prensa.getNombre() + " está desactivado."));
            // En la app la transacción del pedido se revierte entera.
            em.clear();
        }
        bajarALaBase();

        assertThat(foto(plan)).isEqualTo(foto);
        leer(jugador, "/planes/" + plan)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[1].ejercicioId").value(prensa.getId()))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[0].series[0].kilos").isNumber());
    }

    @Test
    void elAdminElJugadorYOtroEntrenadorReciben403AlEditarSinCambios() throws Exception {
        String foto = foto(plan);
        for (Usuario usuario : List.of(admin, jugador, otroEntrenador)) {
            for (MockHttpServletRequestBuilder operacion : operaciones(plan, ids)) {
                editar(usuario, operacion)
                        .andExpect(status().isForbidden())
                        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
            }
        }
        bajarALaBase();
        assertThat(foto(plan)).isEqualTo(foto);
    }

    @Test
    void unPlanInactivoDa409SinCambios() throws Exception {
        asignar(jugador);
        String foto = foto(plan);

        for (MockHttpServletRequestBuilder operacion : operaciones(plan, ids)) {
            editar(entrenador, operacion)
                    .andExpect(status().isConflict())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        }
        bajarALaBase();
        assertThat(foto(plan)).isEqualTo(foto);
    }

    @Test
    void unaParteDeOtroPlanUnPlanAjenoOInexistenteDan404() throws Exception {
        Ids delOtro = idsDe(otroJugador, asignar(otroJugador));
        String foto = foto(plan);

        List<MockHttpServletRequestBuilder> conPartesAjenas = operaciones(plan, delOtro);
        for (MockHttpServletRequestBuilder operacion : conPartesAjenas.subList(2, conPartesAjenas.size())) {
            editar(entrenador, operacion).andExpect(status().isNotFound());
        }
        String base = rutaJugador(jugador) + "/planes/";
        editar(entrenador, conCuerpo(patch(base + 999999), "{\"nombre\": \"Otro\"}"))
                .andExpect(status().isNotFound());
        editar(entrenador, delete(base + plan + "/series/999999")).andExpect(status().isNotFound());
        editar(entrenador, conCuerpo(post(base + plan + "/ejercicios/" + ids.e1() + "/series/varias"),
                "{\"series\": [" + sinCarga() + ", {\"tipoCarga\": \"PORCENTAJE_RM\", \"porcentaje\": 70, "
                        + "\"repeticiones\": 5, \"ejercicioBaseId\": 999999}]}"))
                .andExpect(status().isNotFound());
        em.clear();
        editar(entrenador, conCuerpo(post(base + plan + "/dias/" + ids.d11() + "/ejercicios"),
                "{\"ejercicioId\": 999999, \"series\": []}"))
                .andExpect(status().isNotFound());
        editar(entrenador, conCuerpo(patch("/api/jugadores/999999/planes/" + plan), "{\"nombre\": \"Otro\"}"))
                .andExpect(status().isNotFound());
        bajarALaBase();
        assertThat(foto(plan)).isEqualTo(foto);
    }

    @Test
    void sinCredencialesEditarDa401() throws Exception {
        for (MockHttpServletRequestBuilder operacion : operaciones(plan, ids)) {
            mvc.perform(operacion).andExpect(status().isUnauthorized());
        }
    }

    // Mover días (T29): el día 1 de la semana 1 es pasado, el de la semana 2
    // es hoy y el de la semana 3, futuro.

    private MockHttpServletRequestBuilder mover(int planId, int diaId, Object fecha) {
        String cuerpo = fecha == null ? "{}" : "{\"fecha\": \"" + fecha + "\"}";
        return conCuerpo(post(rutaJugador(jugador) + "/planes/" + planId + "/dias/" + diaId + "/mover"), cuerpo);
    }

    private int diaFuturo() throws Exception {
        return JsonPath.read(foto(plan), "$.semanas[2].dias[0].id");
    }

    private PlanAsignadoDia diaDesdeLaBase(int diaId) {
        return desdeLaBase().getSemanas().stream().flatMap(semana -> semana.getDias().stream())
                .filter(dia -> dia.getId() == diaId).findFirst().orElseThrow();
    }

    @Test
    void elJugadorMueveUnDiaSuyoAHoyOAUnaFechaFutura() throws Exception {
        int futuro = diaFuturo();
        editar(jugador, mover(plan, futuro, hoy))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(plan))
                .andExpect(jsonPath("$.semanas[2].dias[0].fechaOriginal").value(hoy.plusDays(7).toString()))
                .andExpect(jsonPath("$.semanas[2].dias[0].fechaActual").value(hoy.toString()));
        editar(jugador, mover(plan, ids.d21(), hoy.plusDays(30))).andExpect(status().isOk());

        PlanAsignadoDia movido = diaDesdeLaBase(futuro);
        assertThat(movido.getFechaOriginal()).isEqualTo(hoy.plusDays(7));
        assertThat(movido.getFechaActual()).isEqualTo(hoy);
        assertThat(movido.getNumero()).isEqualTo(1);
        assertThat(movido.isMovidoPorEntrenador()).isFalse();
        PlanAsignadoDia deHoy = diaDesdeLaBase(ids.d21());
        assertThat(deHoy.getFechaOriginal()).isEqualTo(hoy);
        assertThat(deHoy.getFechaActual()).isEqualTo(hoy.plusDays(30));
        leer(entrenador, "/plan")
                .andExpect(jsonPath("$.semanas[1].dias[0].fechaActual").value(hoy.plusDays(30).toString()))
                .andExpect(jsonPath("$.semanas[2].dias[0].fechaActual").value(hoy.toString()));
    }

    // El día de hoy tiene 75 % de la prensa: 90 kg con el RM actual de 120.
    // Movido a hace 5 días, rige el RM de 100 de entonces: 75 kg.
    @Test
    void elEntrenadorMueveUnDiaYLaLecturaUsaElRmDeLaFechaNueva() throws Exception {
        String series = "$.semanas[1].dias[0].ejercicios[0].series[0]";
        editar(entrenador, mover(plan, ids.d21(), hoy.minusDays(5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[1].dias[0].fechaActual").value(hoy.minusDays(5).toString()))
                .andExpect(jsonPath(series + ".kilos").value(75.0));

        PlanAsignadoDia movido = diaDesdeLaBase(ids.d21());
        assertThat(movido.getFechaOriginal()).isEqualTo(hoy);
        assertThat(movido.getFechaActual()).isEqualTo(hoy.minusDays(5));
        assertThat(movido.isMovidoPorEntrenador()).isTrue();
        leer(jugador, "/plan")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[1].dias[0].fechaOriginal").value(hoy.toString()))
                .andExpect(jsonPath("$.semanas[1].dias[0].fechaActual").value(hoy.minusDays(5).toString()))
                .andExpect(jsonPath(series + ".kilos").value(75.0));
    }

    @Test
    void valeLaFechaDelEntrenadorYElJugadorYaNoMueveEseDia() throws Exception {
        int futuro = diaFuturo();
        editar(jugador, mover(plan, futuro, hoy.plusDays(3))).andExpect(status().isOk());
        editar(entrenador, mover(plan, futuro, hoy.plusDays(10))).andExpect(status().isOk());

        editar(jugador, mover(plan, futuro, hoy.plusDays(4)))
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

        PlanAsignadoDia movido = diaDesdeLaBase(futuro);
        assertThat(movido.getFechaActual()).isEqualTo(hoy.plusDays(10));
        assertThat(movido.isMovidoPorEntrenador()).isTrue();
        editar(entrenador, mover(plan, futuro, hoy.plusDays(7))).andExpect(status().isOk());
        assertThat(diaDesdeLaBase(futuro).getFechaActual()).isEqualTo(hoy.plusDays(7));
    }

    // movidoPorEntrenador (T47): true solo en el día que movió el entrenador;
    // false en uno que movió el jugador y en uno sin mover.
    @Test
    void laLecturaMarcaLosDiasQueMovioElEntrenador() throws Exception {
        int futuro = diaFuturo();
        editar(entrenador, mover(plan, ids.d21(), hoy.plusDays(2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[1].dias[0].movidoPorEntrenador").value(true));
        editar(jugador, mover(plan, futuro, hoy.plusDays(3)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[2].dias[0].movidoPorEntrenador").value(false));

        for (Usuario usuario : List.of(jugador, entrenador)) {
            leer(usuario, "/plan")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.semanas[0].dias[0].movidoPorEntrenador").value(false))
                    .andExpect(jsonPath("$.semanas[1].dias[0].movidoPorEntrenador").value(true))
                    .andExpect(jsonPath("$.semanas[2].dias[0].movidoPorEntrenador").value(false));
        }
    }

    @Test
    void elJugadorRecibe400AlMoverAUnaFechaPasadaDesdeUnDiaPasadoOSinFecha() throws Exception {
        int futuro = diaFuturo();
        String foto = foto(plan);
        for (MockHttpServletRequestBuilder pedido : List.of(
                mover(plan, futuro, hoy.minusDays(1)),
                mover(plan, ids.d11(), hoy.plusDays(1)),
                mover(plan, futuro, null))) {
            editar(jugador, pedido)
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        }
        editar(entrenador, mover(plan, futuro, null)).andExpect(status().isBadRequest());
        bajarALaBase();
        assertThat(foto(plan)).isEqualTo(foto);
    }

    @Test
    void elAdminOtroJugadorYUnEntrenadorAjenoReciben403AlMoverSinCambios() throws Exception {
        int futuro = diaFuturo();
        String foto = foto(plan);
        for (Usuario usuario : List.of(admin, otroJugador, jugadorAjeno, otroEntrenador)) {
            editar(usuario, mover(plan, futuro, hoy.plusDays(1)))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        }
        bajarALaBase();
        assertThat(foto(plan)).isEqualTo(foto);
    }

    @Test
    void moverUnDiaDeUnPlanInactivoDa409() throws Exception {
        int futuro = diaFuturo();
        asignar(jugador);
        String foto = foto(plan);

        for (Usuario usuario : List.of(entrenador, jugador)) {
            editar(usuario, mover(plan, futuro, hoy.plusDays(1))).andExpect(status().isConflict());
        }
        bajarALaBase();
        assertThat(foto(plan)).isEqualTo(foto);
    }

    @Test
    void moverUnDiaDeOtroPlanOInexistenteDa404() throws Exception {
        Ids delOtro = idsDe(otroJugador, asignar(otroJugador));
        int futuro = diaFuturo();
        String foto = foto(plan);

        editar(entrenador, mover(plan, delOtro.d21(), hoy.plusDays(1))).andExpect(status().isNotFound());
        editar(jugador, mover(plan, 999999, hoy.plusDays(1))).andExpect(status().isNotFound());
        editar(entrenador, mover(999999, futuro, hoy.plusDays(1))).andExpect(status().isNotFound());
        editar(entrenador, conCuerpo(post("/api/jugadores/999999/planes/" + plan + "/dias/" + futuro + "/mover"),
                "{\"fecha\": \"" + hoy + "\"}"))
                .andExpect(status().isNotFound());
        bajarALaBase();
        assertThat(foto(plan)).isEqualTo(foto);
    }

    @Test
    void sinCredencialesMoverDa401() throws Exception {
        mvc.perform(mover(plan, ids.d21(), hoy)).andExpect(status().isUnauthorized());
    }

    // Jugador desactivado (decisiones 14 y 82): su entrenador y el ADMIN lo
    // siguen leyendo, editar o mover un día da 409 sin cambios; al
    // reactivarlo, todo vuelve a funcionar.

    private void cambiarActivo(String accion) throws Exception {
        mvc.perform(post(rutaJugador(jugador) + "/" + accion).with(conCredenciales(entrenador)))
                .andExpect(status().isOk());
    }

    @Test
    void unJugadorDesactivadoSeLeePeroEditarOMoverDa409HastaReactivarlo() throws Exception {
        int futuro = diaFuturo();
        cambiarActivo("desactivar");
        String foto = foto(plan);

        for (Usuario usuario : List.of(entrenador, admin)) {
            leer(usuario, "/plan").andExpect(status().isOk()).andExpect(jsonPath("$.id").value(plan));
            leer(usuario, "/planes").andExpect(status().isOk());
        }
        for (MockHttpServletRequestBuilder operacion : operaciones(plan, ids)) {
            editar(entrenador, operacion)
                    .andExpect(status().isConflict())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        }
        for (Usuario usuario : List.of(entrenador, jugador)) {
            editar(usuario, mover(plan, futuro, hoy.plusDays(1))).andExpect(status().isConflict());
        }
        // Los demás siguen recibiendo 403.
        editar(otroEntrenador, operaciones(plan, ids).get(0)).andExpect(status().isForbidden());
        bajarALaBase();
        assertThat(foto(plan)).isEqualTo(foto);

        cambiarActivo("reactivar");
        // Primero mover: las operaciones quitan la semana del día futuro.
        editar(jugador, mover(plan, futuro, hoy.plusDays(1))).andExpect(status().isOk());
        for (MockHttpServletRequestBuilder operacion : operaciones(plan, ids)) {
            editar(entrenador, operacion).andExpect(status().is2xxSuccessful());
        }
    }

    @Test
    void rmBasePorDefectoYRmEstimadoEnUnSaltoEnElPlan() throws Exception {
        Ejercicio arranque = datos.ejercicio("P");
        Ejercicio tiron = new Ejercicio("Tirón de arranque T96", "P");
        tiron.setRmBase(arranque);
        ejercicios.save(tiron);

        Ejercicio frontal = new Ejercicio("Sentadilla frontal T96", "P");
        frontal.setRmEstimadoDe(sentadilla);
        frontal.setRmEstimadoPorcentaje(80.0);
        ejercicios.save(frontal);

        rm(arranque, 100, hoy);
        rm(sentadilla, 100, hoy);
        bajarALaBase();

        String baseDia = rutaJugador(jugador) + "/planes/" + plan + "/dias/" + ids.d21() + "/ejercicios";
        editar(entrenador, conCuerpo(post(baseDia), """
                {"ejercicioId": %d, "series": [
                  {"tipoCarga": "PORCENTAJE_RM", "repeticiones": 3, "porcentaje": 80},
                  {"tipoCarga": "PORCENTAJE_RM", "repeticiones": 3, "porcentaje": 50, "ejercicioBaseId": %d}
                ]}
                """.formatted(tiron.getId(), tiron.getId())))
                .andExpect(status().isCreated());
        editar(entrenador, conCuerpo(post(baseDia), """
                {"ejercicioId": %d, "series": [
                  {"tipoCarga": "PORCENTAJE_RM", "repeticiones": 5, "porcentaje": 75}
                ]}
                """.formatted(frontal.getId())))
                .andExpect(status().isCreated());

        // Tirón toma RM del arranque (100 * 80 % = 80 kg); su segunda serie respeta override al propio (null);
        // Sentadilla frontal estima 80 % de Sentadilla (100 * 0.8 = 80 -> 75 % = 60 kg, estimado).
        leer(jugador, "/plan")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[1].dias[0].ejercicios[1].series[0].ejercicioBaseId")
                        .value(arranque.getId()))
                .andExpect(jsonPath("$.semanas[1].dias[0].ejercicios[1].series[0].kilos").value(80.0))
                .andExpect(jsonPath("$.semanas[1].dias[0].ejercicios[1].series[0].kilosEstimados").value(false))
                .andExpect(jsonPath("$.semanas[1].dias[0].ejercicios[1].series[1].ejercicioBaseId")
                        .value(tiron.getId()))
                .andExpect(jsonPath("$.semanas[1].dias[0].ejercicios[1].series[1].kilos").doesNotExist())
                .andExpect(jsonPath("$.semanas[1].dias[0].ejercicios[2].series[0].ejercicioBaseId")
                        .value(frontal.getId()))
                .andExpect(jsonPath("$.semanas[1].dias[0].ejercicios[2].series[0].kilos").value(60.0))
                .andExpect(jsonPath("$.semanas[1].dias[0].ejercicios[2].series[0].kilosEstimados").value(true));

        // Cuando el jugador carga su propio RM en Sentadilla frontal (90 kg), deja de estimar.
        mvc.perform(post(rutaJugador(jugador) + "/rm").with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ejercicioId\": " + frontal.getId() + ", \"peso\": 90, \"fecha\": \""
                                + hoy + "\"}"))
                .andExpect(status().isCreated());

        leer(jugador, "/plan")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[1].dias[0].ejercicios[2].series[0].kilos").value(67.5))
                .andExpect(jsonPath("$.semanas[1].dias[0].ejercicios[2].series[0].kilosEstimados").value(false));
    }

    @Test
    void circuitoEnElPlanAsignadoPermisos409CopiasYVueltas() throws Exception {
        String base = rutaJugador(jugador) + "/planes/" + plan;
        String resp = editar(entrenador, conCuerpo(post(base + "/dias/" + ids.d11() + "/ejercicios"),
                "{\"ejercicioId\": " + sentadilla.getId() + ", \"circuito\": true, \"vueltas\": 5, \"series\": ["
                        + sinCarga() + "]}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int c1 = JsonPath.read(resp, "$.semanas[0].dias[0].ejercicios[2].id");
        String resp2 = editar(entrenador, conCuerpo(post(base + "/ejercicios/" + c1 + "/bloque"),
                "{\"ejercicioId\": " + prensa.getId() + ", \"series\": [" + sinCarga() + "]}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int c2 = JsonPath.read(resp2, "$.semanas[0].dias[0].ejercicios[3].id");

        leer(jugador, "/plan")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[2].circuito").value(true))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[2].vueltas").value(5))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[3].combinadoConAnterior").value(true))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[3].circuito").value(false));

        // Cambiar vueltas desde el segundo ejercicio y pasar a libres.
        editar(entrenador, conCuerpo(patch(base + "/ejercicios/" + c2 + "/circuito/vueltas"), "{\"vueltas\": 3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[2].vueltas").value(3));
        editar(entrenador, conCuerpo(patch(base + "/ejercicios/" + c1 + "/circuito/vueltas"), "{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[2].circuito").value(true))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[2].vueltas", nullValue()));

        // Permisos (401, 403) y 404 para cambiar vueltas y deshacer.
        for (Usuario ajeno : List.of(admin, jugador, otroEntrenador)) {
            editar(ajeno, conCuerpo(patch(base + "/ejercicios/" + c1 + "/circuito/vueltas"), "{\"vueltas\": 4}"))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(conCuerpo(patch(base + "/ejercicios/" + c1 + "/circuito/vueltas"), "{\"vueltas\": 4}"))
                .andExpect(status().isUnauthorized());
        editar(entrenador, conCuerpo(patch(base + "/ejercicios/999999/circuito/vueltas"), "{\"vueltas\": 4}"))
                .andExpect(status().isNotFound());

        // 400 si >1 serie o en ejercicio fuera de circuito.
        editar(entrenador, conCuerpo(post(base + "/ejercicios/" + c1 + "/series"), sinCarga()))
                .andExpect(status().isBadRequest());
        editar(entrenador, conCuerpo(patch(base + "/ejercicios/" + ids.e1() + "/circuito/vueltas"), "{\"vueltas\": 4}"))
                .andExpect(status().isBadRequest());

        // Copiar circuito al duplicar semana (POST .../semanas) y reemplazar día (PUT .../dias/{diaId}/ejercicios).
        editar(entrenador, conCuerpo(post(base + "/semanas"), """
                {"dias": [{"numero": 1, "ejercicios": [
                  {"ejercicioId": %d, "circuito": true, "vueltas": 4, "series": [%s]}
                ]}]}
                """.formatted(sentadilla.getId(), sinCarga())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.semanas[3].dias[0].ejercicios[0].circuito").value(true))
                .andExpect(jsonPath("$.semanas[3].dias[0].ejercicios[0].vueltas").value(4));

        editar(entrenador, conCuerpo(put(base + "/dias/" + ids.d21() + "/ejercicios"), """
                {"ejercicios": [
                  {"ejercicioId": %1$d, "circuito": true, "series": [%3$s]},
                  {"ejercicioId": %2$d, "combinadoConAnterior": true, "series": [%3$s]}
                ]}
                """.formatted(sentadilla.getId(), prensa.getId(), sinCarga())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[1].dias[0].ejercicios[0].circuito").value(true))
                .andExpect(jsonPath("$.semanas[1].dias[0].ejercicios[0].vueltas", nullValue()))
                .andExpect(jsonPath("$.semanas[1].dias[0].ejercicios[1].combinadoConAnterior").value(true));

        // Deshacer circuito.
        editar(entrenador, post(base + "/ejercicios/" + c1 + "/circuito/deshacer"))
                .andExpect(status().isOk());
        leer(jugador, "/plan")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[2].circuito").value(false))
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios[3].combinadoConAnterior").value(false));

        // 409 en jugador desactivado y en plan inactivo para cambiar vueltas y deshacer.
        int cDia2 = JsonPath.read(foto(plan), "$.semanas[1].dias[0].ejercicios[0].id");
        cambiarActivo("desactivar");
        editar(entrenador, conCuerpo(patch(base + "/ejercicios/" + cDia2 + "/circuito/vueltas"), "{\"vueltas\": 2}"))
                .andExpect(status().isConflict());
        editar(entrenador, post(base + "/ejercicios/" + cDia2 + "/circuito/deshacer"))
                .andExpect(status().isConflict());
        cambiarActivo("reactivar");

        asignar(jugador);
        editar(entrenador, conCuerpo(patch(base + "/ejercicios/" + cDia2 + "/circuito/vueltas"), "{\"vueltas\": 2}"))
                .andExpect(status().isConflict());
        editar(entrenador, post(base + "/ejercicios/" + cDia2 + "/circuito/deshacer"))
                .andExpect(status().isConflict());
    }
}
