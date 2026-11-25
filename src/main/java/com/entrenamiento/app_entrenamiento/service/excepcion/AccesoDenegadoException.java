package com.entrenamiento.app_entrenamiento.service.excepcion;

// El usuario no tiene acceso al recurso por propiedad (403, decisión 40).
public class AccesoDenegadoException extends RuntimeException {

    public AccesoDenegadoException(String mensaje) {
        super(mensaje);
    }
}
