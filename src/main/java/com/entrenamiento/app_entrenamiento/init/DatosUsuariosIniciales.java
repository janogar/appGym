package com.entrenamiento.app_entrenamiento.init;

import com.entrenamiento.app_entrenamiento.model.*;
import com.entrenamiento.app_entrenamiento.repository.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.controller.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.util.*;

import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

// Migra datos al jugador inicial
@Component
@Order(2)
public class DatosUsuariosIniciales implements CommandLineRunner {

    private final UsuarioRepository usuarioRepository;
    private final EntrenamientoRepository entrenamientoRepository;
    private final RegistroRMRepository registroRMRepository;
    private final ResultadoSerieRepository resultadoSerieRepository;
    private final PasswordEncoder passwordEncoder;

    public DatosUsuariosIniciales(
            UsuarioRepository usuarioRepository,
            EntrenamientoRepository entrenamientoRepository,
            RegistroRMRepository registroRMRepository,
            ResultadoSerieRepository resultadoSerieRepository,
            PasswordEncoder passwordEncoder) {

        this.usuarioRepository = usuarioRepository;
        this.entrenamientoRepository = entrenamientoRepository;
        this.registroRMRepository = registroRMRepository;
        this.resultadoSerieRepository = resultadoSerieRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {

        Usuario entrenador = obtenerOcrearEntrenador();
        Usuario jugador = obtenerOcrearJugador(entrenador);

        actualizarPasswordInicial(entrenador, "entrenador123");
        actualizarPasswordInicial(jugador, "jugador123");

        asociarEntrenamientos(jugador);
        asociarRMs(jugador);
        asociarResultados(jugador);
    }

    private Usuario obtenerOcrearEntrenador() {

        Usuario entrenador = usuarioRepository
                .findByEmail("entrenador@local")
                .orElse(null);

        if (entrenador == null) {
            entrenador = new Usuario(
                    "Entrenador Principal",
                    "entrenador@local",
                    "NO_LOGIN_CONFIGURADO",
                    Rol.ENTRENADOR,
                    true);

            entrenador = usuarioRepository.save(entrenador);
        }

        return entrenador;
    }

    private Usuario obtenerOcrearJugador(Usuario entrenador) {

        Usuario jugador = usuarioRepository
                .findByEmail("jugador@local")
                .orElse(null);

        if (jugador == null) {
            jugador = new Usuario(
                    "Jugador Principal",
                    "jugador@local",
                    "NO_LOGIN_CONFIGURADO",
                    Rol.JUGADOR,
                    true);

            jugador.setEntrenador(entrenador);

            return usuarioRepository.save(jugador);
        }

        if (jugador.getEntrenador() == null) {
            jugador.setEntrenador(entrenador);
            jugador = usuarioRepository.save(jugador);
        }

        return jugador;
    }

    private void actualizarPasswordInicial(
            Usuario usuario,
            String password) {

        if ("NO_LOGIN_CONFIGURADO".equals(
                usuario.getPasswordHash())) {

            usuario.setPasswordHash(
                    passwordEncoder.encode(password));
            usuarioRepository.save(usuario);
        }
    }

    private void asociarEntrenamientos(Usuario jugador) {

        List<Entrenamiento> entrenamientos = entrenamientoRepository.findAll();

        for (Entrenamiento entrenamiento : entrenamientos) {

            if (entrenamiento == null) {
                continue;
            }

            if (entrenamiento.getJugador() == null) {
                entrenamiento.setJugador(jugador);
                entrenamientoRepository.save(entrenamiento);
            }
        }
    }

    private void asociarRMs(Usuario jugador) {

        List<RegistroRM> registros = registroRMRepository.findAll();

        for (RegistroRM registro : registros) {

            if (registro == null) {
                continue;
            }

            if (registro.getJugador() == null) {
                registro.setJugador(jugador);
                registroRMRepository.save(registro);
            }
        }
    }

    private void asociarResultados(Usuario jugador) {

        List<ResultadoSerie> resultados = resultadoSerieRepository.findAll();

        for (ResultadoSerie resultado : resultados) {

            if (resultado == null) {
                continue;
            }

            if (resultado.getJugador() == null) {
                resultado.setJugador(jugador);
                resultadoSerieRepository.save(resultado);
            }
        }
    }
}