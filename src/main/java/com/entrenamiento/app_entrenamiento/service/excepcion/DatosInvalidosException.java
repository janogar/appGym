package com.entrenamiento.app_entrenamiento.service.excepcion;

// Datos inválidos en la petición (400, decisión 40).
public class DatosInvalidosException extends RuntimeException {

    public DatosInvalidosException(String mensaje) {
        super(mensaje);
    }
}
