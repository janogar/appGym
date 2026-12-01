package com.entrenamiento.app_entrenamiento.service;

import java.text.Normalizer;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.CrearPlantillaRequest;
import com.entrenamiento.app_entrenamiento.dto.VocabularioEntrenadorResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.VocabularioEntrenador;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.repository.VocabularioEntrenadorRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;

// Vocabulario aprendido por cada entrenador (decisión 140). Guarda las parejas
// (texto normalizado, ejercicio) y la cantidad de confirmaciones al elegir un
// ejercicio para un texto que no coincidía exacto.
@Service
public class VocabularioEntrenadorService {

    private static final int MAXIMO_TEXTO = 255;

    private final VocabularioEntrenadorRepository vocabulario;
    private final UsuarioRepository usuarios;
    private final Clock clock;

    public VocabularioEntrenadorService(
            VocabularioEntrenadorRepository vocabulario,
            UsuarioRepository usuarios,
            Clock clock) {
        this.vocabulario = vocabulario;
        this.usuarios = usuarios;
        this.clock = clock;
    }

    // Sin tildes, en minúscula y sin espacios de más (decisión 140).
    public static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim()
                .replaceAll("\\s+", " ");
    }

    @Transactional(readOnly = true)
    public List<VocabularioEntrenadorResponse> listar(UsuarioAutenticado autenticado) {
        verificarEntrenador(autenticado);
        return vocabulario.listarDelEntrenador(autenticado.id()).stream()
                .map(v -> new VocabularioEntrenadorResponse(
                        v.getId(),
                        v.getTexto(),
                        v.getEjercicio().getId(),
                        v.getEjercicio().getNombre(),
                        v.getEjercicio().isActivo(),
                        v.getConfirmaciones(),
                        v.getActualizadoEn()))
                .toList();
    }

    @Transactional
    public void borrar(UsuarioAutenticado autenticado, int id) {
        verificarEntrenador(autenticado);
        VocabularioEntrenador entrada = vocabulario.findByIdAndEntrenadorId(id, autenticado.id())
                .orElseThrow(() -> new RecursoNoEncontradoException("Entrada de vocabulario no encontrada"));
        vocabulario.delete(entrada);
    }

    @Transactional
    public void registrarConfirmacion(int entrenadorId, String textoOriginal, Ejercicio ejercicio) {
        String texto = normalizar(textoOriginal);
        if (texto.isEmpty() || texto.length() > MAXIMO_TEXTO || ejercicio == null || !ejercicio.isActivo()) {
            return;
        }
        if (texto.equals(normalizar(ejercicio.getNombre()))) {
            return;
        }
        List<VocabularioEntrenador> existentes = vocabulario.findByEntrenadorIdAndTexto(entrenadorId, texto);
        Instant ahora = clock.instant();
        for (VocabularioEntrenador otra : existentes) {
            if (!ahora.isAfter(otra.getActualizadoEn())) {
                ahora = otra.getActualizadoEn().plusMillis(1);
            }
        }
        VocabularioEntrenador existente = existentes.stream()
                .filter(v -> v.getEjercicio().getId() == ejercicio.getId())
                .findFirst()
                .orElse(null);
        if (existente != null) {
            existente.confirmar(ahora);
        } else {
            vocabulario.save(new VocabularioEntrenador(
                    usuarios.getReferenceById(entrenadorId), texto, ejercicio, ahora));
        }
    }

    @Transactional
    public void registrarConfirmaciones(
            int entrenadorId,
            List<CrearPlantillaRequest.Ejercicio> ejerciciosRequest,
            Map<Integer, Ejercicio> cargados) {
        if (ejerciciosRequest == null || ejerciciosRequest.isEmpty()) {
            return;
        }
        Set<String> vistos = new HashSet<>();
        for (CrearPlantillaRequest.Ejercicio item : ejerciciosRequest) {
            String texto = normalizar(item.textoConfirmado());
            if (texto.isEmpty() || item.ejercicioId() == null) {
                continue;
            }
            if (vistos.add(texto + "\0" + item.ejercicioId())) {
                registrarConfirmacion(entrenadorId, texto, cargados.get(item.ejercicioId()));
            }
        }
    }

    private static void verificarEntrenador(UsuarioAutenticado autenticado) {
        if (autenticado.rol() != Rol.ENTRENADOR) {
            throw new AccesoDenegadoException("Solo un entrenador puede hacer esto");
        }
    }
}
