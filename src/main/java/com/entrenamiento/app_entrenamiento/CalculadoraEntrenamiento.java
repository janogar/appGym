package com.entrenamiento.app_entrenamiento;

public class CalculadoraEntrenamiento {

    public static double calcularPeso(
            double rm,
            double porcentajeRM) {

        return rm * porcentajeRM;
    }

    public static double redondearPeso(double peso) {

        return Math.round(peso * 2) / 2.0;
    }

    public static String formatearPorcentaje(double porcentaje) {

    double valor = porcentaje * 100;

    if (valor == Math.floor(valor)) {
        return String.valueOf((int) valor);
    }

    return String.valueOf(valor);
}
}