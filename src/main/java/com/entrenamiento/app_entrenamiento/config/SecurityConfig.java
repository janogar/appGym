package com.entrenamiento.app_entrenamiento.config;

import com.entrenamiento.app_entrenamiento.model.*;
import com.entrenamiento.app_entrenamiento.repository.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.init.*;
import com.entrenamiento.app_entrenamiento.util.*;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import com.entrenamiento.app_entrenamiento.security.RespuestaProblemaJson;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // Una sola cadena: HTTP Basic, sin estado, sin CSRF ni login por
    // formulario (decisión 38). Solo se atienden /api/** y Swagger; el resto
    // da 401 sin credenciales y 404 con credenciales, nunca un redirect.
    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            RespuestaProblemaJson problema) throws Exception {

        http
                .authorizeHttpRequests(autorizacion -> autorizacion
                        .requestMatchers(
                                "/api/registro",
                                "/error",
                                "/v3/api-docs/**",
                                "/swagger-ui/**",
                                "/swagger-ui.html")
                        .permitAll()
                        .anyRequest()
                        .authenticated())
                .sessionManagement(sesion -> sesion
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.disable())
                .logout(logout -> logout.disable())
                .httpBasic(basic -> basic
                        .authenticationEntryPoint(problema.noAutenticado()))
                // 401/403 en JSON (ProblemDetail).
                .exceptionHandling(errores -> errores
                        .authenticationEntryPoint(problema.noAutenticado())
                        .accessDeniedHandler(problema.accesoDenegado()));

        return http.build();
    }
}
