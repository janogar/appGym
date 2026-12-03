package com.entrenamiento.app_entrenamiento.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoDia;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoEjercicio;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSemana;
import com.entrenamiento.app_entrenamiento.model.PlanAsignadoSerie;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoCarga;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.PlanAsignadoRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManager;

// Asignación de plantillas (T27): asigna solo su entrenador y solo a sus
// jugadores; cada uno recibe una copia independiente y activa, y su plan
// activo anterior se desactiva. Todo o nada.
class AsignacionPlanControllerTest extends ApiTest {

    private static final String RUTA = "/api/plantillas";
    private static final String INICIO = "2026-12-07";

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    PlanAsignadoRepository planes;

    @Autowired
    EntityManager em;

    private Usuario entrenador;
    private Usuario otroEntrenador;
    private Usuario jugador;
    private Usuario otroJugador;
    private Usuario jugadorAjeno;
    private Usuario admin;
    private Ejercicio sentadilla;
    private Ejercicio prensa;

    private int plantilla;
    private int primeraSerie;

    @BeforeEach
    void preparar() throws Exception {
        entrenador = datos.entrenador();
        otroEntrenador = datos.entrenador();
        jugador = datos.jugadorDe(entrenador);
        otroJugador = datos.jugadorDe(entrenador);
        jugadorAjeno = datos.jugadorDe(otroEntrenador);
        admin = usuarios.save(new Usuario("Admin", "admin-asignacion@test", "x", Rol.ADMIN, true));
        sentadilla = datos.ejercicio("P");
        prensa = datos.ejercicio("P");

        String creada = crearPlantilla(entrenador);
        plantilla = JsonPath.read(creada, "$.id");
        primeraSerie = JsonPath.read(creada, "$.semanas[0].dias[0].ejercicios[0].series[0].id");
    }

    // Dos semanas. Semana 1: día 3 "Fuerza" con la sentadilla (una serie de
    // cada tipo de carga, base prensa en la de %) y la prensa sin series;
    // día 5 vacío. Semana 2: día 1 vacío.
    private String crearPlantilla(Usuario dueno) throws Exception {
        String cuerpo = """
                {"nombre": "Pretemporada", "semanas": [
                  {"dias": [
                    {"numero": 3, "nombre": "Fuerza", "ejercicios": [
                      {"ejercicioId": %1$d, "observacion": "Bajar lento", "series": [
                        {"tipoCarga": "PORCENTAJE_RM", "porcentaje": 75, "repeticiones": 8, "ejercicioBaseId": %2$d},
                        {"tipoCarga": "KILOS_FIJOS", "kilos": 40, "repeticiones": 5, "repeticionesParte2": 3},
                        {"tipoCarga": "SIN_CARGA", "segundos": 30},
                        {"tipoCarga": "PORCENTAJE_RM", "porcentaje": 70, "alMaximo": true}
                      ]},
                      {"ejercicioId": %2$d, "combinadoConAnterior": true, "series": []}
                    ]},
                    {"numero": 5, "ejercicios": []}
                  ]},
                  {"dias": [{"numero": 1, "ejercicios": []}]}
                ]}
                """.formatted(sentadilla.getId(), prensa.getId());
        return mvc.perform(post(RUTA).with(conCredenciales(dueno))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    private ResultActions asignar(Usuario usuario, int plantillaId, String cuerpo) throws Exception {
        return mvc.perform(post(RUTA + "/" + plantillaId + "/asignaciones").with(conCredenciales(usuario))
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private static String pedido(Usuario... jugadores) {
        String ids = String.join(", ", java.util.Arrays.stream(jugadores)
                .map(j -> String.valueOf(j.getId())).toList());
        return "{\"jugadorIds\": [" + ids + "], \"fechaInicio\": \"" + INICIO + "\"}";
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

    private PlanAsignado activoDe(Usuario delJugador) {
        return planes.findByJugadorIdAndActivoTrue(delJugador.getId()).orElseThrow();
    }

    private long planesDe(Usuario delJugador) {
        em.flush();
        return ((Number) em.createNativeQuery("SELECT count(*) FROM plan_asignado WHERE jugador_id = ?1")
                .setParameter(1, delJugador.getId()).getSingleResult()).longValue();
    }

    // Una copia como la plantilla de preparar(), leída desde la base.
    private void comprobarCopiaCompleta(PlanAsignado plan) {
        assertThat(plan.getNombre()).isEqualTo("Pretemporada");
        assertThat(plan.getFechaInicio()).isEqualTo(LocalDate.parse(INICIO));
        assertThat(plan.isActivo()).isTrue();
        assertThat(plan.getSemanas()).extracting(PlanAsignadoSemana::getNumero).containsExactly(1, 2);

        PlanAsignadoSemana semana1 = plan.getSemanas().get(0);
        assertThat(semana1.getDias()).extracting(PlanAsignadoDia::getNumero).containsExactly(3, 5);
        assertThat(semana1.getDias()).extracting(PlanAsignadoDia::getFechaOriginal)
                .containsExactly(LocalDate.of(2026, 12, 9), LocalDate.of(2026, 12, 11));
        assertThat(semana1.getDias()).extracting(PlanAsignadoDia::getFechaActual)
                .containsExactly(LocalDate.of(2026, 12, 9), LocalDate.of(2026, 12, 11));
        assertThat(plan.getSemanas().get(1).getDias()).extracting(PlanAsignadoDia::getFechaActual)
                .containsExactly(LocalDate.of(2026, 12, 14));

        PlanAsignadoDia dia = semana1.getDias().get(0);
        assertThat(dia.getNombre()).isEqualTo("Fuerza");
        assertThat(dia.getEjercicios()).extracting(PlanAsignadoEjercicio::getOrden).containsExactly(1, 2);
        assertThat(dia.getEjercicios()).extracting(e -> e.getEjercicio().getId())
                .containsExactly(sentadilla.getId(), prensa.getId());
        assertThat(dia.getEjercicios()).extracting(PlanAsignadoEjercicio::getObservacion)
                .containsExactly("Bajar lento", null);
        assertThat(dia.getEjercicios()).extracting(PlanAsignadoEjercicio::isCombinadoConAnterior)
                .containsExactly(false, true);

        List<PlanAsignadoSerie> series = dia.getEjercicios().get(0).getSeries();
        assertThat(series).extracting(PlanAsignadoSerie::getOrden).containsExactly(1, 2, 3, 4);
        assertThat(series).extracting(PlanAsignadoSerie::getTipoCarga)
                .containsExactly(TipoCarga.PORCENTAJE_RM, TipoCarga.KILOS_FIJOS, TipoCarga.SIN_CARGA,
                        TipoCarga.PORCENTAJE_RM);
        assertThat(series).extracting(PlanAsignadoSerie::getRepeticiones).containsExactly(8, 5, null, null);
        assertThat(series).extracting(PlanAsignadoSerie::getRepeticionesParte2).containsExactly(null, 3, null, null);
        assertThat(series).extracting(PlanAsignadoSerie::getSegundos).containsExactly(null, null, 30, null);
        assertThat(series).extracting(PlanAsignadoSerie::isAlMaximo).containsExactly(false, false, false, true);
        assertThat(series).extracting(PlanAsignadoSerie::getPorcentajeRm).containsExactly(75.0, null, null, 70.0);
        assertThat(series).extracting(PlanAsignadoSerie::getKilos).containsExactly(null, 40.0, null, null);
        assertThat(series).extracting(s -> s.getEjercicioBase() == null ? null : s.getEjercicioBase().getId())
                .containsExactly(prensa.getId(), null, null, sentadilla.getId());
        assertThat(dia.getEjercicios().get(1).getSeries()).isEmpty();
    }

    @Test
    void elEntrenadorAsignaUnaCopiaCompletaASuJugador() throws Exception {
        asignar(entrenador, plantilla, pedido(jugador))
                .andExpect(status().isCreated())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").isNumber())
                .andExpect(jsonPath("$[0].jugadorId").value(jugador.getId()))
                .andExpect(jsonPath("$[0].plantillaId").value(plantilla))
                .andExpect(jsonPath("$[0].nombre").value("Pretemporada"))
                .andExpect(jsonPath("$[0].fechaInicio").value(INICIO))
                .andExpect(jsonPath("$[0].semanas").value(2));

        bajarALaBase();
        PlanAsignado plan = activoDe(jugador);
        assertThat(plan.getPlantillaId()).isEqualTo(plantilla);
        comprobarCopiaCompleta(plan);
    }

    @Test
    void asignaAVariosJugadoresUnaCopiaParaCadaUno() throws Exception {
        asignar(entrenador, plantilla, pedido(otroJugador, jugador))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[*].jugadorId", contains(otroJugador.getId(), jugador.getId())));

        bajarALaBase();
        PlanAsignado delJugador = activoDe(jugador);
        PlanAsignado delOtro = activoDe(otroJugador);
        assertThat(delJugador.getId()).isNotEqualTo(delOtro.getId());
        comprobarCopiaCompleta(delJugador);
        comprobarCopiaCompleta(delOtro);
        assertThat(delJugador.getSemanas().get(0).getId()).isNotEqualTo(delOtro.getSemanas().get(0).getId());
    }

    @Test
    void editarLaPlantillaDespuesNoCambiaElPlan() throws Exception {
        asignar(entrenador, plantilla, pedido(jugador)).andExpect(status().isCreated());

        mvc.perform(patch(RUTA + "/" + plantilla).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\": \"Otra\"}"))
                .andExpect(status().isOk());
        mvc.perform(delete(RUTA + "/" + plantilla + "/series/" + primeraSerie).with(conCredenciales(entrenador)))
                .andExpect(status().isOk());

        bajarALaBase();
        comprobarCopiaCompleta(activoDe(jugador));
    }

    @Test
    void borrarLaPlantillaDespuesNoCambiaElPlanYSoloQuitaLaReferencia() throws Exception {
        asignar(entrenador, plantilla, pedido(jugador)).andExpect(status().isCreated());

        mvc.perform(delete(RUTA + "/" + plantilla).with(conCredenciales(entrenador)))
                .andExpect(status().isNoContent());

        bajarALaBase();
        PlanAsignado plan = activoDe(jugador);
        assertThat(plan.getPlantillaId()).isNull();
        comprobarCopiaCompleta(plan);
    }

    @Test
    void asignarOtroPlanDesactivaElAnteriorYQuedaUnSoloActivo() throws Exception {
        String primero = asignar(entrenador, plantilla, pedido(jugador))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int primerPlan = JsonPath.read(primero, "$[0].id");
        bajarALaBase();

        String segundo = asignar(entrenador, plantilla, pedido(jugador, otroJugador))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int segundoPlan = JsonPath.read(segundo, "$[0].id");

        bajarALaBase();
        assertThat(planes.findById(primerPlan).orElseThrow().isActivo()).isFalse();
        assertThat(activoDe(jugador).getId()).isEqualTo(segundoPlan);
        assertThat(planesDe(jugador)).isEqualTo(2);
        assertThat(planesDe(otroJugador)).isEqualTo(1);
    }

    @Test
    void datosInvalidosDan400SinAsignar() throws Exception {
        for (String cuerpo : List.of(
                "{\"jugadorIds\": [], \"fechaInicio\": \"" + INICIO + "\"}",
                "{\"fechaInicio\": \"" + INICIO + "\"}",
                "{\"jugadorIds\": [" + jugador.getId() + "]}",
                "{\"jugadorIds\": [" + jugador.getId() + ", null], \"fechaInicio\": \"" + INICIO + "\"}",
                pedido(jugador, jugador))) {
            asignar(entrenador, plantilla, cuerpo)
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        }
        assertThat(planesDe(jugador)).isZero();
    }

    // Asignar crea un plan nuevo: un ejercicio desactivado de la plantilla, del
    // día o base, da 409 sin asignar (decisiones 21 y 80). Reactivado, se asigna.
    @Test
    void unaPlantillaConUnEjercicioDesactivadoDa409SinAsignar() throws Exception {
        for (Ejercicio desactivado : List.of(sentadilla, prensa)) {
            mvc.perform(post("/api/ejercicios/" + desactivado.getId() + "/desactivar").with(conCredenciales(admin)))
                    .andExpect(status().isOk());
            asignar(entrenador, plantilla, pedido(jugador))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail")
                            .value("El ejercicio " + desactivado.getNombre() + " está desactivado."));
            assertThat(planesDe(jugador)).isZero();
            mvc.perform(post("/api/ejercicios/" + desactivado.getId() + "/reactivar").with(conCredenciales(admin)))
                    .andExpect(status().isOk());
        }

        asignar(entrenador, plantilla, pedido(jugador)).andExpect(status().isCreated());
        assertThat(planesDe(jugador)).isEqualTo(1);
    }

    // Un jugador desactivado está en modo lectura (decisiones 14 y 82):
    // asignarle da 409 sin asignar a ninguno. Reactivado, se asigna.
    @Test
    void unJugadorDesactivadoDa409SinAsignarANinguno() throws Exception {
        mvc.perform(post("/api/jugadores/" + jugador.getId() + "/desactivar").with(conCredenciales(entrenador)))
                .andExpect(status().isOk());

        asignar(entrenador, plantilla, pedido(otroJugador, jugador))
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        assertThat(planesDe(jugador)).isZero();
        assertThat(planesDe(otroJugador)).isZero();

        mvc.perform(post("/api/jugadores/" + jugador.getId() + "/reactivar").with(conCredenciales(entrenador)))
                .andExpect(status().isOk());
        asignar(entrenador, plantilla, pedido(otroJugador, jugador)).andExpect(status().isCreated());
        assertThat(planesDe(jugador)).isEqualTo(1);
    }

    @Test
    void unaFechaDeInicioPasadaSeAcepta() throws Exception {
        asignar(entrenador, plantilla, "{\"jugadorIds\": [" + jugador.getId() + "], \"fechaInicio\": \"2020-01-06\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].fechaInicio").value("2020-01-06"));
    }

    @Test
    void elAdminUnJugadorYOtroEntrenadorReciben403() throws Exception {
        for (Usuario usuario : List.of(admin, jugador, otroEntrenador)) {
            asignar(usuario, plantilla, pedido(jugador))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        }
        assertThat(planesDe(jugador)).isZero();
    }

    @Test
    void unJugadorAjenoDa403SinAsignarANinguno() throws Exception {
        asignar(entrenador, plantilla, pedido(jugador, jugadorAjeno))
                .andExpect(status().isForbidden());

        assertThat(planesDe(jugador)).isZero();
        assertThat(planesDe(jugadorAjeno)).isZero();
    }

    @Test
    void unaPlantillaOUnJugadorInexistentesDan404() throws Exception {
        asignar(entrenador, 999_999, pedido(jugador))
                .andExpect(status().isNotFound());
        asignar(entrenador, plantilla, "{\"jugadorIds\": [" + jugador.getId() + ", 999999], \"fechaInicio\": \""
                + INICIO + "\"}")
                .andExpect(status().isNotFound());
        asignar(entrenador, plantilla, pedido(otroEntrenador))
                .andExpect(status().isNotFound());

        assertThat(planesDe(jugador)).isZero();
    }

    @Test
    void asignarCopiaCircuitosConVueltasYLibres() throws Exception {
        String cuerpo = """
                {"nombre": "Con circuitos", "semanas": [
                  {"dias": [
                    {"numero": 1, "ejercicios": [
                      {"ejercicioId": %1$d, "circuito": true, "vueltas": 5, "series": [
                        {"tipoCarga": "KILOS_FIJOS", "kilos": 30, "repeticiones": 8}
                      ]},
                      {"ejercicioId": %2$d, "combinadoConAnterior": true, "series": [
                        {"tipoCarga": "SIN_CARGA", "segundos": 40}
                      ]}
                    ]},
                    {"numero": 2, "ejercicios": [
                      {"ejercicioId": %1$d, "circuito": true, "series": [
                        {"tipoCarga": "SIN_CARGA", "repeticiones": 10}
                      ]}
                    ]}
                  ]}
                ]}
                """.formatted(sentadilla.getId(), prensa.getId());
        String creada = mvc.perform(post(RUTA).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int conCircuitos = JsonPath.read(creada, "$.id");

        asignar(entrenador, conCircuitos, pedido(jugador)).andExpect(status().isCreated());
        bajarALaBase();

        PlanAsignado plan = activoDe(jugador);
        List<PlanAsignadoEjercicio> dia1 = plan.getSemanas().get(0).getDias().get(0).getEjercicios();
        assertThat(dia1).extracting(PlanAsignadoEjercicio::isCircuito).containsExactly(true, false);
        assertThat(dia1).extracting(PlanAsignadoEjercicio::getVueltas).containsExactly(5, null);
        assertThat(dia1).extracting(PlanAsignadoEjercicio::isCombinadoConAnterior).containsExactly(false, true);

        PlanAsignadoEjercicio dia2 = plan.getSemanas().get(0).getDias().get(1).getEjercicios().get(0);
        assertThat(dia2.isCircuito()).isTrue();
        assertThat(dia2.getVueltas()).isNull();
    }

    @Test
    void sinCredencialesDa401() throws Exception {
        mvc.perform(post(RUTA + "/" + plantilla + "/asignaciones")
                        .contentType(MediaType.APPLICATION_JSON).content(pedido(jugador)))
                .andExpect(status().isUnauthorized());
    }
}
