package com.entrenamiento.app_entrenamiento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class AppEntrenamientoApplicationTests {

        @Autowired
        private EntrenamientoService entrenamientoService;

        @Autowired
        private EntrenamientoRepository entrenamientoRepository;

        @Autowired
        private EjercicioRepository ejercicioRepository;

        @Autowired
        private ResultadoSerieRepository resultadoSerieRepository;

        @Autowired
        private ResultadoSerieService resultadoSerieService;

        @Autowired
        private UsuarioRepository usuarioRepository;

        @Test
        void contextLoads() {
        }

        @Test
        void testEjercicioDuplicadoEnMismoEntrenamientoNoMezclaResultados() {

                Usuario jugador = obtenerJugadorDePrueba();

                Ejercicio sentadilla = crearEjercicioPrueba();

                Entrenamiento entrenamiento = new Entrenamiento(99, "Día de Test Duplicados");

                entrenamiento.setJugador(jugador);

                EjercicioEntrenamiento ee1 = new EjercicioEntrenamiento(sentadilla);

                BloqueCarga b1_ee1 = new BloqueCarga(1, 0.8);

                b1_ee1.agregarRepeticiones(5);
                ee1.agregarBloque(b1_ee1);

                EjercicioEntrenamiento ee2 = new EjercicioEntrenamiento(sentadilla);

                BloqueCarga b1_ee2 = new BloqueCarga(1, 0.85);

                b1_ee2.agregarRepeticiones(3);
                ee2.agregarBloque(b1_ee2);

                entrenamiento.agregarEjercicio(ee1);
                entrenamiento.agregarEjercicio(ee2);

                entrenamiento = entrenamientoRepository.save(entrenamiento);

                int idEE1 = entrenamiento.getEjercicios()
                                .get(0)
                                .getId();

                int idEE2 = entrenamiento.getEjercicios()
                                .get(1)
                                .getId();

                assertTrue(idEE1 > 0);
                assertTrue(idEE2 > 0);

                assertTrue(
                                idEE1 != idEE2,
                                "Las dos apariciones deben tener diferente id de EjercicioEntrenamiento");

                assertFalse(
                                entrenamientoService.serieCompletadaHoy(
                                                jugador,
                                                idEE1,
                                                99,
                                                1,
                                                1));

                assertFalse(
                                entrenamientoService.serieCompletadaHoy(
                                                jugador,
                                                idEE2,
                                                99,
                                                1,
                                                1));

                entrenamientoService.guardarResultadoSerie(
                                jugador,
                                idEE1,
                                99,
                                1,
                                1,
                                100.0,
                                5,
                                0);

                assertTrue(
                                entrenamientoService.serieCompletadaHoy(
                                                jugador,
                                                idEE1,
                                                99,
                                                1,
                                                1));

                assertFalse(
                                entrenamientoService.serieCompletadaHoy(
                                                jugador,
                                                idEE2,
                                                99,
                                                1,
                                                1));

                entrenamientoService.guardarResultadoSerie(
                                jugador,
                                idEE2,
                                99,
                                1,
                                1,
                                110.0,
                                3,
                                0);

                assertTrue(
                                entrenamientoService.serieCompletadaHoy(
                                                jugador,
                                                idEE1,
                                                99,
                                                1,
                                                1));

                assertTrue(
                                entrenamientoService.serieCompletadaHoy(
                                                jugador,
                                                idEE2,
                                                99,
                                                1,
                                                1));

                long completadas = entrenamientoService.obtenerSeriesCompletadasHoy(
                                jugador,
                                entrenamiento);

                assertEquals(
                                2,
                                completadas,
                                "Deben haberse completado 2 series en total");

                entrenamientoRepository.delete(entrenamiento);
                ejercicioRepository.delete(sentadilla);
        }

        @Test
        void testResultadosHistoricosConEjercicioEntrenamientoNullFuncionanSinError() {

                Usuario jugador = obtenerJugadorDePrueba();

                Ejercicio ejercicio = crearEjercicioPrueba();

                ResultadoSerie historico = new ResultadoSerie(
                                ejercicio,
                                1,
                                LocalDate.now().minusDays(30),
                                1,
                                1,
                                80.0,
                                10,
                                0,
                                100.0);

                historico.setJugador(jugador);

                assertNull(
                                historico.getEjercicioEntrenamiento());

                historico = resultadoSerieRepository.save(historico);

                assertNotNull(historico.getId());

                List<ResultadoSerie> resultados = resultadoSerieService.obtenerPorEjercicio(
                                jugador,
                                ejercicio.getId());

                assertFalse(resultados.isEmpty());

                double volumen = resultadoSerieService.calcularVolumen(
                                resultados);

                assertTrue(volumen > 0);

                double pesoMaximo = resultadoSerieService.calcularPesoMaximo(
                                resultados);

                assertTrue(pesoMaximo >= 80.0);

                int cantidadSeries = resultadoSerieService.obtenerCantidadSeries(
                                jugador,
                                ejercicio.getId());

                assertTrue(cantidadSeries > 0);

                resultadoSerieRepository.delete(historico);
                ejercicioRepository.delete(ejercicio);
        }

        // Ejercicio aislado para tests
        private Ejercicio crearEjercicioPrueba() {

                Ejercicio ejercicio = new Ejercicio(
                                "Ejercicio Test",
                                "P");

                return ejercicioRepository.save(ejercicio);
        }
        private Usuario obtenerJugadorDePrueba() {
                return usuarioRepository.findByEmail("test-jugador@local")
                                .orElseGet(() -> usuarioRepository.save(
                                                new Usuario(
                                                                "Jugador Test",
                                                                "test-jugador@local",
                                                                "test",
                                                                Rol.JUGADOR,
                                                                true)));
        }

}