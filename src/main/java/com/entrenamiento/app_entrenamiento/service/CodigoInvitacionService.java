package com.entrenamiento.app_entrenamiento.service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.CodigoInvitacionResponse;
import com.entrenamiento.app_entrenamiento.model.CodigoInvitacion;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.CodigoInvitacionRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;
import com.entrenamiento.app_entrenamiento.service.mapper.CodigoInvitacionMapper;

// Códigos de invitación (decisión 16): los genera, lista y revoca su
// entrenador; el registro los valida y los marca como usados.
@Service
@Transactional
public class CodigoInvitacionService {

    public static final Duration DURACION = Duration.ofDays(7);
    public static final int LARGO = 10;
    // Mayúsculas y dígitos sin los que se confunden al dictarlos (0/O, 1/I/L).
    public static final String ALFABETO = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";

    static final String CODIGO_INVALIDO = "El código de invitación no es válido.";
    private static final int INTENTOS = 5;

    private final CodigoInvitacionRepository codigos;
    private final UsuarioRepository usuarios;
    private final SecureRandom aleatorio = new SecureRandom();

    public CodigoInvitacionService(CodigoInvitacionRepository codigos, UsuarioRepository usuarios) {
        this.codigos = codigos;
        this.usuarios = usuarios;
    }

    public CodigoInvitacionResponse generar(UsuarioAutenticado autenticado) {
        verificarEntrenador(autenticado);
        Instant ahora = Instant.now();
        CodigoInvitacion codigo = codigos.save(new CodigoInvitacion(
                codigoLibre(), usuarios.getReferenceById(autenticado.id()), ahora, ahora.plus(DURACION)));
        return CodigoInvitacionMapper.aResponse(codigo, ahora);
    }

    // Los del entrenador autenticado, del más nuevo al más viejo.
    @Transactional(readOnly = true)
    public List<CodigoInvitacionResponse> listar(UsuarioAutenticado autenticado) {
        verificarEntrenador(autenticado);
        Instant ahora = Instant.now();
        return codigos.findByEntrenadorIdOrderByCreadoEnDescIdDesc(autenticado.id())
                .stream()
                .map(codigo -> CodigoInvitacionMapper.aResponse(codigo, ahora))
                .toList();
    }

    // Uno ajeno o inexistente da 404; uno usado, 409. Uno ya revocado o
    // vencido queda como está.
    public CodigoInvitacionResponse revocar(UsuarioAutenticado autenticado, int id) {
        verificarEntrenador(autenticado);
        CodigoInvitacion codigo = codigos.findByIdAndEntrenadorId(id, autenticado.id())
                .orElseThrow(() -> new RecursoNoEncontradoException("Código de invitación no encontrado"));
        Instant ahora = Instant.now();
        if (codigo.isUsado()) {
            throw new ConflictoException("El código de invitación ya se usó.");
        }
        if (!codigo.isRevocado() && !codigo.isVencido(ahora)) {
            codigo.revocar(ahora);
        }
        return CodigoInvitacionMapper.aResponse(codigo, ahora);
    }

    // Baja de entrenador (decisión 83): sus códigos pendientes quedan revocados
    // y no vuelven si se reactiva.
    public void revocarPendientes(int entrenadorId, Instant ahora) {
        codigos.revocarPendientes(entrenadorId, ahora);
    }

    // Para el registro: el código vigente con ese texto (sin espacios
    // alrededor y sin distinguir mayúsculas). Inexistente, vencido, usado o
    // revocado dan el mismo 400.
    @Transactional(readOnly = true)
    public CodigoInvitacion vigente(String texto) {
        String normalizado = texto == null ? "" : texto.trim().toUpperCase(Locale.ROOT);
        return codigos.findByCodigo(normalizado)
                .filter(codigo -> codigo.isVigente(Instant.now()))
                .orElseThrow(() -> new DatosInvalidosException(CODIGO_INVALIDO));
    }

    // Marca el código como usado por el jugador. Si otro registro lo usó
    // primero (o venció o se revocó mientras tanto), da el mismo 400 y la
    // transacción del registro se deshace.
    public void marcarUsado(CodigoInvitacion codigo, Usuario jugador) {
        if (codigos.marcarUsadoSiVigente(codigo.getId(), jugador, Instant.now()) == 0) {
            throw new DatosInvalidosException(CODIGO_INVALIDO);
        }
    }

    private static void verificarEntrenador(UsuarioAutenticado autenticado) {
        if (autenticado.rol() != Rol.ENTRENADOR) {
            throw new AccesoDenegadoException("Solo un entrenador puede hacer esto");
        }
    }

    // Reintenta si el código ya existe (muy improbable con ~50 bits).
    private String codigoLibre() {
        for (int i = 0; i < INTENTOS; i++) {
            String candidato = nuevoCodigo();
            if (!codigos.existsByCodigo(candidato)) {
                return candidato;
            }
        }
        throw new IllegalStateException("No se pudo generar un código de invitación único");
    }

    private String nuevoCodigo() {
        StringBuilder codigo = new StringBuilder(LARGO);
        for (int i = 0; i < LARGO; i++) {
            codigo.append(ALFABETO.charAt(aleatorio.nextInt(ALFABETO.length())));
        }
        return codigo.toString();
    }
}
