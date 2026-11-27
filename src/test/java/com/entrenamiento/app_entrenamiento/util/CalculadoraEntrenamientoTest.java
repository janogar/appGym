package com.entrenamiento.app_entrenamiento.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

// Tests unitarios: no levantan Spring, solo prueban los cálculos.
class CalculadoraEntrenamientoTest {

    // =========================================================
    // redondearPeso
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
}
