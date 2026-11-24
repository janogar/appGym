package com.entrenamiento.app_entrenamiento.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

// Tests unitarios: no levantan Spring, solo prueban los cálculos.
class CalculadoraEntrenamientoTest {

    // =========================================================
    // calcularPeso  (EJEMPLO COMPLETO: leelo y fijate el patrón)
    // =========================================================

    // Prueba el caso base: 70% de un RM de 100 kg son 70 kg.
    // Si fallara: el jugador vería en pantalla kilos incorrectos.
    @Test
    void deberiaCalcular70KgCuandoRmEs100YPorcentajeEs70() {
        // Arrange (preparar los datos)
        double rm = 100;
        double porcentaje = 0.70;

        // Act (ejecutar lo que queremos probar)
        double peso = CalculadoraEntrenamiento.calcularPeso(rm, porcentaje);

        // Assert (verificar el resultado)
        // within(...) es la tolerancia: con decimales nunca se compara con igualdad exacta.
        assertThat(peso).isCloseTo(70.0, within(0.0001));
    }

    // Prueba que sin RM cargado (0) el peso sea 0, sea cual sea el porcentaje.
    // Si fallara: aparecería un peso "fantasma" para un jugador sin RM.
    @Test
    void deberiaCalcular0KgCuandoRmEs0() {
        // Arrange
        double rm = 0;
        double porcentaje = 0.85;

        // Act
        double peso = CalculadoraEntrenamiento.calcularPeso(rm, porcentaje);

        // Assert
        assertThat(peso).isZero();
    }

    // Prueba que un porcentaje de 0 dé 0 kg.
    // Si fallara: ejercicios sin carga mostrarían kilos.
    @Test
    void deberiaCalcular0KgCuandoPorcentajeEs0() {
        // Arrange
        double rm = 120;
        double porcentaje = 0;

        // Act
        double peso = CalculadoraEntrenamiento.calcularPeso(rm, porcentaje);

        // Assert
        assertThat(peso).isZero();
    }

    // Prueba con decimales: 82,5 kg al 85% = 70,125 kg.
    // Si fallara: se perdería precisión antes de redondear.
    @Test
    void deberiaConservarDecimalesCuandoRmEs82ComaCincoYPorcentajeEs85() {
        // Arrange
        double rm = 82.5;
        double porcentaje = 0.85;

        // Act
        double peso = CalculadoraEntrenamiento.calcularPeso(rm, porcentaje);

        // Assert
        assertThat(peso).isCloseTo(70.125, within(0.0001));
    }

    // =========================================================
    // redondearPeso  (TU TURNO: completá los TODO)
    // La barra se carga de a 0,5 kg, así que el peso se redondea
    // al múltiplo de 0,5 más cercano.
    // =========================================================

    // Prueba varios pesos de entrada contra su redondeo esperado (al 0,5 más cercano).
    // Si fallara: el jugador cargaría discos que no existen.
    @ParameterizedTest
    @CsvSource({
            "72.0, 72.0",   // ya es múltiplo de 0,5: no cambia
            "72.2, 72.0",   // 144.4 -> 144 -> 72.0 (baja)
            "72.3, 72.5",   // 144.6 -> 145 -> 72.5 (sube)
            "72.25, 72.5",  // 144.5 -> 145 -> 72.5 (borde exacto: el .5 sube)
            "72.75, 73.0"   // 145.5 -> 146 -> 73.0 (borde exacto: el .5 sube)
    })
    void deberiaRedondearAlMedioKiloMasCercano(double entrada, double esperado) {
        // Arrange: los datos llegan por parámetro (una fila del @CsvSource por ejecución)

        // Act
        double resultado = CalculadoraEntrenamiento.redondearPeso(entrada);

        // Assert
        assertThat(resultado).isEqualTo(esperado);
    }

    // Prueba que redondear 0 kg devuelva 0.
    // Si fallara: un peso nulo se transformaría en otro valor.
    @Test
    void deberiaDevolver0CuandoElPesoEs0() {
        // Arrange
        double peso = 0;

        // Act
        double resultado = CalculadoraEntrenamiento.redondearPeso(peso);

        // Assert
        assertThat(resultado).isZero();
    }

    // =========================================================
    // formatearPorcentaje
    // =========================================================

    // Prueba que un porcentaje entero se muestre sin decimales.
    // Si fallara: la pantalla mostraría "70.0%" en vez de "70%".
    @ParameterizedTest
    @CsvSource({
            "0.7, 70",
            "1.0, 100",
            "0, 0"
    })
    void deberiaFormatearSinDecimalesCuandoElPorcentajeEsEntero(double porcentaje, String esperado) {
        // Arrange: datos por parámetro

        // Act
        String texto = CalculadoraEntrenamiento.formatearPorcentaje(porcentaje);

        // Assert
        assertThat(texto).isEqualTo(esperado);
    }

    // Prueba que un porcentaje con decimales conserve sus decimales (hasta 2).
    // Si fallara: 72,5% se mostraría como 72% o 73%, y 72,25% perdería un decimal.
    @ParameterizedTest
    @CsvSource({
            "0.725, 72.5",
            "0.7225, 72.25"
    })
    void deberiaFormatearConDecimalesCuandoElPorcentajeLosTiene(double porcentaje, String esperado) {
        // Arrange: datos por parámetro

        // Act
        String texto = CalculadoraEntrenamiento.formatearPorcentaje(porcentaje);

        // Assert
        assertThat(texto).isEqualTo(esperado);
    }

    // Prueba porcentajes enteros que en coma flotante dan "ruido" al multiplicar por 100
    // (0.07 * 100 = 7.000000000000001).
    // Si fallara: se mostraría "7.000000000000001%" en pantalla.
    @ParameterizedTest
    @CsvSource({
            "0.07, 7",
            "0.29, 29",
            "0.57, 57"
    })
    void deberiaFormatearSinRuidoCuandoElPorcentajeEsEnteroConErrorDeCotaFlotante(
            double porcentaje, String esperado) {
        // Arrange: datos por parámetro

        // Act
        String texto = CalculadoraEntrenamiento.formatearPorcentaje(porcentaje);

        // Assert
        assertThat(texto).isEqualTo(esperado);
    }
}
