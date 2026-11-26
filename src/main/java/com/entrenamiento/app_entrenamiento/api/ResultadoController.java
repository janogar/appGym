package com.entrenamiento.app_entrenamiento.api;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.ResultadoSerieRequest;
import com.entrenamiento.app_entrenamiento.dto.ResultadoSerieResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.ResultadoService;

import jakarta.validation.Valid;

// Resultados de series del jugador. Solo el propio jugador (decisión 41).
@RestController
@RequestMapping("/api/jugadores/{jugadorId}/dias/{dia}/resultados")
public class ResultadoController {

    private final ResultadoService resultadoService;

    public ResultadoController(ResultadoService resultadoService) {
        this.resultadoService = resultadoService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResultadoSerieResponse registrar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int dia,
            @Valid @RequestBody ResultadoSerieRequest request) {
        return resultadoService.registrar(principal.usuarioAutenticado(), jugadorId, dia, request);
    }
}
