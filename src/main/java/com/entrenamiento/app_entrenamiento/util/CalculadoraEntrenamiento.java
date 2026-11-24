package com.entrenamiento.app_entrenamiento.util;

import com.entrenamiento.app_entrenamiento.model.*;
import com.entrenamiento.app_entrenamiento.repository.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.controller.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.init.*;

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

    double valor = Math.round(porcentaje * 10000) / 100.0;

    if (valor == Math.floor(valor)) {
        return String.valueOf((int) valor);
    }

    return String.valueOf(valor);
}
}