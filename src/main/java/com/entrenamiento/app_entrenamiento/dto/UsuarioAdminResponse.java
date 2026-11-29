package com.entrenamiento.app_entrenamiento.dto;

import java.time.Instant;

import com.entrenamiento.app_entrenamiento.model.Rol;

// Usuario en el listado del ADMIN (decisión 109): los datos de UsuarioResponse
// más el estado de la cuenta.
// bloqueado: bloqueo manual, o automático todavía vigente según el Clock.
// bloqueadoHasta: solo con un bloqueo automático vigente; si no, null.
// fechaDesactivacion: null en las cuentas activas.
public record UsuarioAdminResponse(
        int id,
        String nombre,
        String apellido,
        String email,
        Rol rol,
        boolean activo,
        Integer entrenadorId,
        boolean debeCambiarPassword,
        boolean bloqueado,
        boolean bloqueoManual,
        Instant bloqueadoHasta,
        Instant fechaDesactivacion) {
}
