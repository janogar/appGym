package com.entrenamiento.app_entrenamiento.util;

import com.entrenamiento.app_entrenamiento.model.*;
import com.entrenamiento.app_entrenamiento.repository.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.init.*;

public class CalculadoraEntrenamiento {

    public static double redondearPeso(double peso) {

        return Math.round(peso * 2) / 2.0;
    }
}