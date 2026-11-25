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
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

import com.entrenamiento.app_entrenamiento.security.RespuestaProblemaJson;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            RespuestaProblemaJson problema) throws Exception {

        RequestMatcher api = PathPatternRequestMatcher.withDefaults().matcher("/api/**");
        AuthenticationEntryPoint loginWeb = new LoginUrlAuthenticationEntryPoint("/login");
        AccessDeniedHandler accesoDenegadoWeb = new AccessDeniedHandlerImpl();

        http
                .authorizeHttpRequests(autorizacion -> autorizacion
                        .requestMatchers(
                                "/login",
                                "/registro",
                                "/api/registro",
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
                        .requestMatchers("/api/**")
                        .authenticated()
                        .anyRequest()
                        .authenticated())
                // API con HTTP Basic, sin estado y sin CSRF (decisión 38).
                .csrf(csrf -> csrf.ignoringRequestMatchers(api))
                .httpBasic(basic -> basic
                        .authenticationEntryPoint(problema.noAutenticado()))
                // /api/** responde 401/403 en JSON; las pantallas web siguen
                // redirigiendo al login.
                .exceptionHandling(errores -> errores
                        .authenticationEntryPoint((request, response, e) -> {
                            if (api.matches(request)) {
                                problema.noAutenticado().commence(request, response, e);
                            } else {
                                loginWeb.commence(request, response, e);
                            }
                        })
                        .accessDeniedHandler((request, response, e) -> {
                            if (api.matches(request)) {
                                problema.accesoDenegado().handle(request, response, e);
                            } else {
                                accesoDenegadoWeb.handle(request, response, e);
                            }
                        }))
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