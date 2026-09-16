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
        Usuario jugador = usuarioRepository.findByEmail("jugador@local").orElseThrow();

        // 1. Obtener o crear ejercicio de prueba (ej. Sentadilla)
        Ejercicio sentadilla = ejercicioRepository.findAll().stream()
                .filter(e -> e.getNombre().equalsIgnoreCase("Sentadilla"))
                .findFirst()
                .orElseGet(() -> ejercicioRepository.save(new Ejercicio("Sentadilla", "P")));

        // 2. Crear un entrenamiento temporal de prueba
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

        int idEE1 = entrenamiento.getEjercicios().get(0).getId();
        int idEE2 = entrenamiento.getEjercicios().get(1).getId();

        assertTrue(idEE1 > 0);
        assertTrue(idEE2 > 0);
        assertTrue(idEE1 != idEE2, "Las dos apariciones deben tener diferente id de EjercicioEntrenamiento");

        // Al inicio, ninguna serie está completada hoy
        assertFalse(entrenamientoService.serieCompletadaHoy(jugador, idEE1, 99, 1, 1));
        assertFalse(entrenamientoService.serieCompletadaHoy(jugador, idEE2, 99, 1, 1));

        // Completar la primera Sentadilla (bloque 1, serie 1)
        entrenamientoService.guardarResultadoSerie(jugador, idEE1, 99, 1, 1, 100.0, 5, 0);

        // La primera debe aparecer completada, pero la segunda NO
        assertTrue(entrenamientoService.serieCompletadaHoy(jugador, idEE1, 99, 1, 1),
                "La primera aparición debe estar marcada como hecha");
        assertFalse(entrenamientoService.serieCompletadaHoy(jugador, idEE2, 99, 1, 1),
                "La segunda aparición NO debe estar marcada como hecha");

        // Completar la segunda Sentadilla (bloque 1, serie 1)
        entrenamientoService.guardarResultadoSerie(jugador, idEE2, 99, 1, 1, 110.0, 3, 0);

        // Ahora ambas deben aparecer completadas
        assertTrue(entrenamientoService.serieCompletadaHoy(jugador, idEE1, 99, 1, 1),
                "La primera aparición sigue hecha");
        assertTrue(entrenamientoService.serieCompletadaHoy(jugador, idEE2, 99, 1, 1),
                "La segunda aparición ahora también está hecha");

        // Verificar series completadas del entrenamiento
        long completadas = entrenamientoService.obtenerSeriesCompletadasHoy(jugador, entrenamiento);
        assertEquals(2, completadas, "Deben haberse completado 2 series en total");

        // Limpiar datos de prueba creados
        entrenamientoRepository.delete(entrenamiento);
    }

    @Test
    void testResultadosHistoricosConEjercicioEntrenamientoNullFuncionanSinError() {
        Usuario jugador = usuarioRepository.findByEmail("jugador@local").orElseThrow();
        Ejercicio ejercicio = ejercicioRepository.findAll().get(0);

        // Crear un resultado histórico simulado con ejercicioEntrenamiento = null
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
        assertNull(historico.getEjercicioEntrenamiento());

        historico = resultadoSerieRepository.save(historico);
        assertNotNull(historico.getId());

        // Verificar que ResultadoSerieService puede consultar y calcular estadísticas sin fallar
        List<ResultadoSerie> resultados = resultadoSerieService.obtenerPorEjercicio(jugador, ejercicio.getId());
        assertFalse(resultados.isEmpty());

        double volumen = resultadoSerieService.calcularVolumen(resultados);
        assertTrue(volumen > 0);

        double pesoMaximo = resultadoSerieService.calcularPesoMaximo(resultados);
        assertTrue(pesoMaximo >= 80.0);

        int cantidadSeries = resultadoSerieService.obtenerCantidadSeries(jugador, ejercicio.getId());
        assertTrue(cantidadSeries > 0);

        // Limpiar registro de prueba
        resultadoSerieRepository.delete(historico);
    }
}
