package com.entrenamiento.app_entrenamiento.service.excepcion;

// La operación choca con el estado actual, p. ej. email duplicado (409, decisión 40).
public class ConflictoException extends RuntimeException {

    public ConflictoException(String mensaje) {
        super(mensaje);
    }
}
