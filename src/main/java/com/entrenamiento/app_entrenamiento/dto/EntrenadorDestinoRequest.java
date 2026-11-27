package com.entrenamiento.app_entrenamiento.dto;

// Cuerpo de POST /api/jugadores/{id}/reasignar y POST /api/plantillas/{id}/transferir
// (decisión 83): el entrenador que recibe al jugador o la plantilla. La
// validación vive en los services.
public record EntrenadorDestinoRequest(Integer entrenadorId) {
}
