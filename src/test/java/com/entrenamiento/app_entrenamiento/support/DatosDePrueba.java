package com.entrenamiento.app_entrenamiento.support;

import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.boot.test.context.TestComponent;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.EjercicioEntrenamiento;
import com.entrenamiento.app_entrenamiento.model.Entrenamiento;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.EntrenamientoRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;

// Crea datos para tests de integración directamente con los repositories,
// así no dependen de los services que se están refactorizando.
// Cada dato lleva un sufijo único para no chocar con los datos iniciales
// ni con otros tests.
@TestComponent
public class DatosDePrueba {

    public static final String PASSWORD = "password-de-prueba";

    private static final AtomicInteger SECUENCIA = new AtomicInteger();

    private final UsuarioRepository usuarios;
    private final EjercicioRepository ejercicios;
    private final EntrenamientoRepository entrenamientos;
    private final PasswordEncoder passwordEncoder;

    public DatosDePrueba(
            UsuarioRepository usuarios,
            EjercicioRepository ejercicios,
            EntrenamientoRepository entrenamientos,
            PasswordEncoder passwordEncoder) {

        this.usuarios = usuarios;
        this.ejercicios = ejercicios;
        this.entrenamientos = entrenamientos;
        this.passwordEncoder = passwordEncoder;
    }

    // Entrenador activo con contraseña PASSWORD.
    public Usuario entrenador() {
        return usuario(Rol.ENTRENADOR, null);
    }

    // Jugador activo de ese entrenador, con contraseña PASSWORD.
    public Usuario jugadorDe(Usuario entrenador) {
        return usuario(Rol.JUGADOR, entrenador);
    }

    // Ejercicio del catálogo. Tipo "P" = con porcentaje del RM.
    public Ejercicio ejercicio(String tipo) {
        return ejercicios.save(new Ejercicio("Ejercicio " + siguiente(), tipo));
    }

    // Día del plan del jugador con los ejercicios indicados, en ese orden.
    public Entrenamiento diaConEjercicios(Usuario jugador, int dia, Ejercicio... delDia) {
        Entrenamiento entrenamiento = new Entrenamiento(dia, "Día " + dia);
        entrenamiento.setJugador(jugador);
        for (Ejercicio ejercicio : delDia) {
            entrenamiento.agregarEjercicio(new EjercicioEntrenamiento(ejercicio));
        }
        return entrenamientos.save(entrenamiento);
    }

    private Usuario usuario(Rol rol, Usuario entrenador) {
        int n = siguiente();
        Usuario usuario = new Usuario(
                rol.name().toLowerCase() + " " + n,
                rol.name().toLowerCase() + n + "@test",
                passwordEncoder.encode(PASSWORD),
                rol,
                true);
        usuario.setEntrenador(entrenador);
        return usuarios.save(usuario);
    }

    private static int siguiente() {
        return SECUENCIA.incrementAndGet();
    }
}
