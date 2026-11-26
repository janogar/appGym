package com.entrenamiento.app_entrenamiento.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.entrenamiento.app_entrenamiento.model.BloqueCarga;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.EjercicioEntrenamiento;
import com.entrenamiento.app_entrenamiento.model.Entrenamiento;
import com.entrenamiento.app_entrenamiento.model.RegistroRM;
import com.entrenamiento.app_entrenamiento.model.ResultadoSerie;
import com.entrenamiento.app_entrenamiento.model.SemanaEntrenamiento;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.EntrenamientoRepository;
import com.entrenamiento.app_entrenamiento.repository.RegistroRMRepository;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSerieRepository;
import com.entrenamiento.app_entrenamiento.repository.SemanaEntrenamientoRepository;
import com.entrenamiento.app_entrenamiento.support.ApiTest;

class DiaControllerTest extends ApiTest {

    @Autowired
    EntrenamientoRepository entrenamientos;

    @Autowired
    RegistroRMRepository registrosRM;

    @Autowired
    SemanaEntrenamientoRepository semanas;

    @Autowired
    ResultadoSerieRepository resultados;

    private Usuario entrenador;
    private Usuario jugador;

    // Día 1 del jugador: un ejercicio P con un bloque al 80 % de 2 series,
    // RM vigente 100 kg y la serie 1 registrada en la semana activa.
    @BeforeEach
    void preparar() {
        entrenador = datos.entrenador();
        jugador = datos.jugadorDe(entrenador);
        Ejercicio sentadilla = datos.ejercicio("P");

        Entrenamiento dia1 = datos.diaConEjercicios(jugador, 1, sentadilla);
        datos.diaConEjercicios(jugador, 2);
        EjercicioEntrenamiento delDia = dia1.getEjercicios().get(0);
        BloqueCarga bloque = new BloqueCarga(1, 0.8);
        bloque.agregarRepeticiones(5);
        bloque.agregarRepeticiones(5);
        delDia.agregarBloque(bloque);
        dia1 = entrenamientos.save(dia1);
        delDia = dia1.getEjercicios().get(0);

        RegistroRM viejo = new RegistroRM(sentadilla, 90, LocalDate.now().minusDays(10));
        viejo.setJugador(jugador);
        registrosRM.save(viejo);
        RegistroRM vigente = new RegistroRM(sentadilla, 100, LocalDate.now());
        vigente.setJugador(jugador);
        registrosRM.save(vigente);

        SemanaEntrenamiento semana = semanas.save(new SemanaEntrenamiento(
                1, LocalDate.now(), LocalDate.now().plusDays(6), jugador));
        ResultadoSerie resultado = new ResultadoSerie(
                sentadilla, delDia, 1, LocalDate.now(), 1, 1, 80, 5, 0, 100);
        resultado.setJugador(jugador);
        resultado.setSemana(semana);
        resultados.save(resultado);
    }

    private String rutaDia(Usuario jugador, int dia) {
        return "/api/jugadores/" + jugador.getId() + "/dias/" + dia;
    }

    // ---------- GET /api/jugadores/{id}/dias/{dia} ----------

    @Test
    void elJugadorLeeSuDiaConKilosYSeriesCompletadas() throws Exception {
        mvc.perform(get(rutaDia(jugador, 1)).with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dia").value(1))
                .andExpect(jsonPath("$.seriesTotales").value(2))
                .andExpect(jsonPath("$.seriesCompletadas").value(1))
                .andExpect(jsonPath("$.ejercicios[0].ejercicio.tipo").value("P"))
                .andExpect(jsonPath("$.ejercicios[0].bloques[0].modo").value("REPETICIONES"))
                .andExpect(jsonPath("$.ejercicios[0].bloques[0].series[0].kilos").value(80.0))
                .andExpect(jsonPath("$.ejercicios[0].bloques[0].series[0].completada").value(true))
                .andExpect(jsonPath("$.ejercicios[0].bloques[0].series[1].completada").value(false));
    }

    @Test
    void suEntrenadorVeLasSeriesCompletadasDelJugador() throws Exception {
        mvc.perform(get(rutaDia(jugador, 1)).with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seriesCompletadas").value(1))
                .andExpect(jsonPath("$.ejercicios[0].bloques[0].series[0].kilos").value(80.0))
                .andExpect(jsonPath("$.ejercicios[0].bloques[0].series[0].completada").value(true));
    }

    @Test
    void unEntrenadorAjenoRecibe403() throws Exception {
        mvc.perform(get(rutaDia(jugador, 1)).with(conCredenciales(datos.entrenador())))
                .andExpect(status().isForbidden());
    }

    @Test
    void otroJugadorRecibe403() throws Exception {
        mvc.perform(get(rutaDia(jugador, 1)).with(conCredenciales(datos.jugadorDe(entrenador))))
                .andExpect(status().isForbidden());
    }

    @Test
    void unDiaInexistenteDa404() throws Exception {
        mvc.perform(get(rutaDia(jugador, 9)).with(conCredenciales(jugador)))
                .andExpect(status().isNotFound());
    }

    // ---------- GET /api/jugadores/{id}/dias ----------

    @Test
    void laListaDeDiasVieneOrdenada() throws Exception {
        mvc.perform(get("/api/jugadores/" + jugador.getId() + "/dias").with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].dia").value(1))
                .andExpect(jsonPath("$[0].cantidadEjercicios").value(1))
                .andExpect(jsonPath("$[1].dia").value(2));
    }

    @Test
    void unJugadorPrevioSinDiasRecibeLosCincoDias() throws Exception {
        Usuario previo = datos.jugadorDe(entrenador);

        mvc.perform(get("/api/jugadores/" + previo.getId() + "/dias").with(conCredenciales(previo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5));

        mvc.perform(get("/api/jugadores/" + previo.getId() + "/dias").with(conCredenciales(previo)))
                .andExpect(jsonPath("$.length()").value(5));
    }
}
