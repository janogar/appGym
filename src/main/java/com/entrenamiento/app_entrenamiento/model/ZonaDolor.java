package com.entrenamiento.app_entrenamiento.model;

// Zonas del cuerpo donde el jugador puede marcar dolor en la sensación del
// día (T149, decisión 160). Lista fija; el orden del enum es el de la
// respuesta. MUNECA es la muñeca; ESPALDA_ALTA y ESPALDA_BAJA, la espalda
// alta y la baja; OTRA, cualquier zona que no esté en la lista.
public enum ZonaDolor {
    CUELLO,
    HOMBRO,
    CODO,
    MUNECA,
    ESPALDA_ALTA,
    ESPALDA_BAJA,
    CADERA,
    RODILLA,
    TOBILLO,
    OTRA
}
