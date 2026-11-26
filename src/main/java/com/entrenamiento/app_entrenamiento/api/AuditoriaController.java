package com.entrenamiento.app_entrenamiento.api;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.EventoAuditoriaResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.AuditoriaService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

// Lectura de la auditoría, solo para el ADMIN (decisión 17).
@RestController
@RequestMapping("/api/auditoria")
@Tag(name = "Auditoría")
public class AuditoriaController {

    private final AuditoriaService auditoriaService;

    public AuditoriaController(AuditoriaService auditoriaService) {
        this.auditoriaService = auditoriaService;
    }

    @GetMapping
    @Operation(summary = "Eventos de auditoría, del más nuevo al más viejo (solo ADMIN)",
            description = "Logins fallidos, bloqueos (automático y manual), desbloqueos, resets de contraseña "
                    + "y altas de RM. actorId es null cuando el evento lo produjo el sistema "
                    + "(login fallido, bloqueo automático).")
    @ApiResponse(responseCode = "200", description = "Lista de eventos")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "El usuario no es ADMIN")
    public List<EventoAuditoriaResponse> listar(@AuthenticationPrincipal UsuarioPrincipal principal) {
        return auditoriaService.listar(principal.usuarioAutenticado());
    }
}
