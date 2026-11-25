package com.entrenamiento.app_entrenamiento.config;

import com.entrenamiento.app_entrenamiento.model.*;
import com.entrenamiento.app_entrenamiento.repository.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.controller.*;
import com.entrenamiento.app_entrenamiento.init.*;
import com.entrenamiento.app_entrenamiento.util.*;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {

        http
                .authorizeHttpRequests(autorizacion -> autorizacion
                        .requestMatchers(
                                "/login",
                                "/registro",
                                "/error",
                                "/css/**",
                                "/js/**",
                                "/images/**",
                                "/v3/api-docs/**",
                                "/swagger-ui/**",
                                "/swagger-ui.html")
                        .permitAll()
                        .requestMatchers("/jugadores/**")
                        .hasRole("ENTRENADOR")
                        .requestMatchers("/perfil", "/perfil/**")
                        .hasRole("JUGADOR")
                        .requestMatchers(
                                "/dia/*/ejercicios",
                                "/dia/*/ejercicios/agregar",
                                "/dia/*/ejercicio/*/configurar",
                                "/dia/*/ejercicio/*/eliminar",
                                "/dia/*/ejercicio/*/subir",
                                "/dia/*/ejercicio/*/bajar",
                                "/dia/*/editar",
                                "/ejercicios/nuevo")
                        .hasRole("ENTRENADOR")
                        .requestMatchers(
                                HttpMethod.POST,
                                "/dia/*/ejercicio/*/bloque/*/serie/*/resultado")
                        .hasRole("JUGADOR")
                        .requestMatchers(HttpMethod.POST, "/ejercicios/*/rm")
                        .hasRole("ENTRENADOR")
                        .anyRequest()
                        .authenticated())
                .formLogin(login -> login
                        .loginPage("/login")
                        .defaultSuccessUrl("/", true)
                        .failureUrl("/login?error")
                        .permitAll())
                .logout(logout -> logout
                        .logoutSuccessUrl("/login?logout")
                        .permitAll());

        return http.build();
    }
}