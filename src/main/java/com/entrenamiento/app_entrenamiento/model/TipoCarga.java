package com.entrenamiento.app_entrenamiento.model;

// Tipo de carga de una serie (sección 5 de DECISIONS). Cada valor está también
// en el CHECK ck_plantilla_serie_tipo_carga.
public enum TipoCarga {
    // Porcentaje del RM de un ejercicio base (decisión 27).
    PORCENTAJE_RM,
    KILOS_FIJOS,
    // Solo repeticiones o tiempo.
    SIN_CARGA
}
