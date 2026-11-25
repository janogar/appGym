package com.entrenamiento.app_entrenamiento.security;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

// Respuestas 401 y 403 de /api/** en formato ProblemDetail (RFC 9457, decisión 40).
// Se escriben acá porque ocurren en los filtros, antes de llegar a ApiExceptionHandler.
@Component
public class RespuestaProblemaJson {

    private final JsonMapper jsonMapper;

    public RespuestaProblemaJson(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    public AuthenticationEntryPoint noAutenticado() {
        return (HttpServletRequest request, HttpServletResponse response, AuthenticationException e) -> escribir(
                request, response, HttpStatus.UNAUTHORIZED, "Credenciales ausentes o inválidas");
    }

    public AccessDeniedHandler accesoDenegado() {
        return (HttpServletRequest request, HttpServletResponse response, AccessDeniedException e) -> escribir(
                request, response, HttpStatus.FORBIDDEN, "No tenés permiso para este recurso");
    }

    private void escribir(HttpServletRequest request, HttpServletResponse response,
            HttpStatus status, String detalle) throws IOException {

        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("type", "about:blank");
        cuerpo.put("title", status.getReasonPhrase());
        cuerpo.put("status", status.value());
        cuerpo.put("detail", detalle);
        cuerpo.put("instance", request.getRequestURI());

        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        jsonMapper.writeValue(response.getWriter(), cuerpo);
    }
}
