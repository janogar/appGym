package com.entrenamiento.app_entrenamiento.controller;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.List;

import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRange;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.entrenamiento.app_entrenamiento.dto.ClipEnlaceResponse;
import com.entrenamiento.app_entrenamiento.dto.ClipJugadorResponse;
import com.entrenamiento.app_entrenamiento.dto.ClipTecnicaResponse;
import com.entrenamiento.app_entrenamiento.dto.ComentarioClipRequest;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.ArchivoClip;
import com.entrenamiento.app_entrenamiento.service.ClipTecnicaService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

// Clips de técnica de las series del plan asignado (T89, decisión 123).
// Sube y borra el propio jugador (41) cuando tiene la función clips activa;
// comentan solo su entrenador (excepción de la sección 5); ven el jugador, su
// entrenador y el ADMIN (13). El archivo se sirve por enlace firmado (5 min)
// con soporte Range (206 Partial Content) para Safari en iPhone.
@RestController
@Tag(name = "Clips de técnica", description = "Clips de video por serie del plan asignado")
public class ClipTecnicaController {

    private static final long TAMANO_CHUNK_BYTES = 1024 * 1024;
    private static final String SIN_CREDENCIALES = "Sin credenciales o credenciales incorrectas";

    private final ClipTecnicaService clips;

    public ClipTecnicaController(ClipTecnicaService clips) {
        this.clips = clips;
    }

    @GetMapping("/api/jugadores/{jugadorId}/planes/{planId}/clips")
    @Operation(summary = "Listar clips de un plan asignado")
    @ApiResponse(responseCode = "200", description = "Los clips del plan, del más nuevo al más viejo")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = "Sin acceso al jugador")
    @ApiResponse(responseCode = "404", description = "Jugador o plan inexistente")
    public List<ClipTecnicaResponse> listar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId) {
        return clips.listar(principal.usuarioAutenticado(), jugadorId, planId);
    }

    @PostMapping(value = "/api/jugadores/{jugadorId}/planes/{planId}/series/{serieId}/clip",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Subir un clip de técnica a una serie",
            description = "Solo el propio jugador con la función clips activa, en un día de hoy o pasado, hasta 30 s y 100 MB.")
    @ApiResponse(responseCode = "201", description = "El clip subido y convertido a MP4 720p")
    @ApiResponse(responseCode = "400", description = "Archivo faltante, ilegible, mayor a 30 s o día futuro")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = "El usuario no es el propio jugador")
    @ApiResponse(responseCode = "404", description = "Jugador, plan o serie inexistente")
    @ApiResponse(responseCode = "409", description = "Ya tiene clip, plan inactivo, jugador desactivado o función apagada")
    public ClipTecnicaResponse subir(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int serieId,
            @RequestParam("archivo") MultipartFile archivo) {
        return clips.subir(principal.usuarioAutenticado(), jugadorId, planId, serieId, archivo);
    }

    @DeleteMapping("/api/jugadores/{jugadorId}/planes/{planId}/clips/{clipId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Borrar un clip de técnica")
    @ApiResponse(responseCode = "204", description = "Clip borrado")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = "El usuario no es el propio jugador")
    @ApiResponse(responseCode = "404", description = "Jugador, plan o clip inexistente")
    @ApiResponse(responseCode = "409", description = "El jugador está desactivado")
    public void borrar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int clipId) {
        clips.borrar(principal.usuarioAutenticado(), jugadorId, planId, clipId);
    }

    @GetMapping("/api/jugadores/{jugadorId}/planes/{planId}/clips/{clipId}/enlace")
    @Operation(summary = "Obtener enlaces firmados del video y portada (vencen a los 5 minutos)")
    @ApiResponse(responseCode = "200", description = "Enlaces firmados de video y portada")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = "Sin acceso al jugador")
    @ApiResponse(responseCode = "404", description = "Jugador, plan o clip inexistente")
    public ClipEnlaceResponse enlace(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int clipId) {
        return clips.enlace(principal.usuarioAutenticado(), jugadorId, planId, clipId);
    }

    @PutMapping("/api/jugadores/{jugadorId}/planes/{planId}/clips/{clipId}/comentario")
    @Operation(summary = "Dejar o reemplazar el comentario del entrenador sobre un clip")
    @ApiResponse(responseCode = "200", description = "El clip con el comentario actualizado")
    @ApiResponse(responseCode = "400", description = "Comentario en blanco o demasiado largo")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = "El usuario no es el entrenador del jugador")
    @ApiResponse(responseCode = "404", description = "Jugador, plan o clip inexistente")
    @ApiResponse(responseCode = "409", description = "El jugador está desactivado")
    public ClipTecnicaResponse comentar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int clipId,
            @Valid @RequestBody ComentarioClipRequest request) {
        return clips.comentar(principal.usuarioAutenticado(), jugadorId, planId, clipId, request.texto());
    }

    @DeleteMapping("/api/jugadores/{jugadorId}/planes/{planId}/clips/{clipId}/comentario")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Quitar el comentario del entrenador de un clip")
    @ApiResponse(responseCode = "204", description = "Comentario borrado")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = "El usuario no es el entrenador del jugador")
    @ApiResponse(responseCode = "404", description = "Jugador, plan, clip o comentario inexistente")
    @ApiResponse(responseCode = "409", description = "El jugador está desactivado")
    public void quitarComentario(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int clipId) {
        clips.quitarComentario(principal.usuarioAutenticado(), jugadorId, planId, clipId);
    }

    @GetMapping("/api/jugadores/{jugadorId}/clips")
    @Operation(summary = "Listar los clips del jugador, de todos sus planes y también los sin serie",
            description = "Del más nuevo al más viejo. Con ejercicioId, solo los de ese ejercicio.")
    @ApiResponse(responseCode = "200", description = "Los clips del jugador")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = "Sin acceso al jugador")
    @ApiResponse(responseCode = "404", description = "Jugador inexistente")
    public List<ClipJugadorResponse> listarDelJugador(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @RequestParam(required = false) Integer ejercicioId) {
        return clips.listarDelJugador(principal.usuarioAutenticado(), jugadorId, ejercicioId);
    }

    @GetMapping("/api/jugadores/{jugadorId}/clips/{clipId}/enlace")
    @Operation(summary = "Obtener enlaces firmados del video y portada de un clip, con o sin serie (vencen a los 5 minutos)")
    @ApiResponse(responseCode = "200", description = "Enlaces firmados de video y portada")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = "Sin acceso al jugador")
    @ApiResponse(responseCode = "404", description = "Jugador o clip inexistente")
    public ClipEnlaceResponse enlace(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int clipId) {
        return clips.enlace(principal.usuarioAutenticado(), jugadorId, clipId);
    }

    @DeleteMapping("/api/jugadores/{jugadorId}/clips/{clipId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Borrar un clip de técnica, con o sin serie")
    @ApiResponse(responseCode = "204", description = "Clip borrado")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = "El usuario no es el propio jugador")
    @ApiResponse(responseCode = "404", description = "Jugador o clip inexistente")
    @ApiResponse(responseCode = "409", description = "El jugador está desactivado")
    public void borrar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int clipId) {
        clips.borrar(principal.usuarioAutenticado(), jugadorId, clipId);
    }

    @PutMapping("/api/jugadores/{jugadorId}/clips/{clipId}/comentario")
    @Operation(summary = "Dejar o reemplazar el comentario del entrenador sobre un clip, con o sin serie")
    @ApiResponse(responseCode = "200", description = "El clip con el comentario actualizado")
    @ApiResponse(responseCode = "400", description = "Comentario en blanco o demasiado largo")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = "El usuario no es el entrenador del jugador")
    @ApiResponse(responseCode = "404", description = "Jugador o clip inexistente")
    @ApiResponse(responseCode = "409", description = "El jugador está desactivado")
    public ClipJugadorResponse comentarDelJugador(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int clipId,
            @Valid @RequestBody ComentarioClipRequest request) {
        return clips.comentarDelJugador(principal.usuarioAutenticado(), jugadorId, clipId, request.texto());
    }

    @DeleteMapping("/api/jugadores/{jugadorId}/clips/{clipId}/comentario")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Quitar el comentario del entrenador de un clip, con o sin serie")
    @ApiResponse(responseCode = "204", description = "Comentario borrado")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = "El usuario no es el entrenador del jugador")
    @ApiResponse(responseCode = "404", description = "Jugador, clip o comentario inexistente")
    @ApiResponse(responseCode = "409", description = "El jugador está desactivado")
    public void quitarComentario(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int clipId) {
        clips.quitarComentario(principal.usuarioAutenticado(), jugadorId, clipId);
    }

    @GetMapping("/api/clips/{clipId}/{tipo}")
    @Operation(summary = "Servir el video MP4 o la portada JPEG con enlace firmado y soporte Range")
    @ApiResponse(responseCode = "200", description = "Archivo completo")
    @ApiResponse(responseCode = "206", description = "Parte del archivo (Range)")
    @ApiResponse(responseCode = "403", description = "Enlace vencido o firma inválida")
    @ApiResponse(responseCode = "404", description = "Clip o archivo inexistente")
    public ResponseEntity<?> archivo(
            @PathVariable int clipId,
            @PathVariable String tipo,
            @RequestParam long vence,
            @RequestParam String firma,
            @RequestHeader HttpHeaders headers) throws IOException {

        ArchivoClip archivo = clips.archivo(clipId, tipo, vence, firma);
        Resource recurso = archivo.recurso();
        List<HttpRange> rangos = headers.getRange();

        if (rangos.isEmpty()) {
            return ResponseEntity.ok()
                    .contentType(archivo.tipo())
                    .contentLength(recurso.contentLength())
                    .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                    .cacheControl(CacheControl.noStore())
                    .body(recurso);
        }

        long largo = recurso.contentLength();
        HttpRange rango = rangos.getFirst();
        long inicio = rango.getRangeStart(largo);
        long fin = rango.getRangeEnd(largo);
        if (inicio >= largo || fin < inicio) {
            return ResponseEntity.status(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE)
                    .header(HttpHeaders.CONTENT_RANGE, "bytes */" + largo)
                    .build();
        }
        long finReal = Math.min(fin, inicio + TAMANO_CHUNK_BYTES - 1);
        int tamano = (int) (finReal - inicio + 1);
        byte[] parte = leerRango(recurso, inicio, tamano);
        return ResponseEntity.status(HttpStatus.PARTIAL_CONTENT)
                .contentType(archivo.tipo())
                .contentLength(parte.length)
                .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                .header(HttpHeaders.CONTENT_RANGE, "bytes " + inicio + "-" + finReal + "/" + largo)
                .cacheControl(CacheControl.noStore())
                .body(parte);
    }

    private static byte[] leerRango(Resource recurso, long inicio, int tamano) throws IOException {
        try (InputStream entrada = Files.newInputStream(recurso.getFile().toPath())) {
            entrada.skipNBytes(inicio);
            return entrada.readNBytes(tamano);
        }
    }
}
