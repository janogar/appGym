package com.entrenamiento.app_entrenamiento.service.excepcion;

// El recurso pedido no existe (404, decisión 40).
public class RecursoNoEncontradoException extends RuntimeException {

    public RecursoNoEncontradoException(String mensaje) {
        super(mensaje);
    }
}
