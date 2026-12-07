package com.entrenamiento.app_entrenamiento.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import com.entrenamiento.app_entrenamiento.model.ClipTecnica;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.ClipTecnicaRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.service.ClipTecnicaService;
import com.entrenamiento.app_entrenamiento.service.ConversorVideo;
import com.entrenamiento.app_entrenamiento.service.EnlacesClip;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManager;

// Clips de técnica por serie (T89, decisión 123): subida con función clips
// activa (hasta 30 s), enlaces firmados que vencen a los 5 min con Range,
// comentario del entrenador y borrado programado a los 30 días (T139: el clip guarda ejercicio, fecha y
// texto de la serie y sobrevive a que el entrenador la quite).
class ClipTecnicaControllerTest extends ApiTest {

    private static final byte[] VIDEO_FALSO = "0123456789ABCDEF".getBytes(StandardCharsets.UTF_8);
    private static final byte[] PORTADA_FALSA = "JPG!".getBytes(StandardCharsets.UTF_8);

    @Autowired UsuarioRepository usuarios;
    @Autowired ClipTecnicaRepository clips;
    @Autowired ClipTecnicaService clipService;
    @Autowired EnlacesClip enlaces;
    @Autowired EntityManager em;
    @Autowired Clock clock;

    @Value("${app.clips.carpeta}")
    String carpetaClips;

    @MockitoBean
    ConversorVideo conversor;

    private Usuario entrenador;
    private Usuario otroEntrenador;
    private Usuario jugador;
    private Usuario otroJugador;
    private Usuario admin;
    private Ejercicio sentadilla;

    private LocalDate hoy;
    private int plantilla;
    private int plan;
    private int serieHoy;
    private int serieHoy2;
    private int serieFutura;
    private Path carpeta;

    @BeforeEach
    void preparar() throws Exception {
        carpeta = Path.of(carpetaClips).toAbsolutePath().normalize();
        limpiarCarpeta();

        entrenador = datos.entrenador();
        otroEntrenador = datos.entrenador();
        jugador = datos.jugadorDe(entrenador);
        otroJugador = datos.jugadorDe(entrenador);
        admin = usuarios.save(new Usuario("Admin", "admin-clip@test", "x", Rol.ADMIN, true));
        sentadilla = datos.ejercicio("P");
        hoy = LocalDate.now(clock);

        when(conversor.duracion(any())).thenReturn(12.4);
        doAnswer(inv -> {
            Files.write(inv.getArgument(1, Path.class), VIDEO_FALSO);
            Files.write(inv.getArgument(2, Path.class), PORTADA_FALSA);
            return null;
        }).when(conversor).convertir(any(), any(), any());

        mvc.perform(patch("/api/jugadores/" + jugador.getId() + "/funciones")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clips\": true}"))
                .andExpect(status().isOk());

        plantilla = JsonPath.read(crearPlantilla(), "$.id");
        plan = asignar(jugador);
        String json = mvc.perform(get("/api/jugadores/" + jugador.getId() + "/planes/" + plan)
                        .with(conCredenciales(admin)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        serieHoy = JsonPath.read(json, "$.semanas[0].dias[0].ejercicios[0].series[0].id");
        serieHoy2 = JsonPath.read(json, "$.semanas[0].dias[0].ejercicios[0].series[1].id");
        serieFutura = JsonPath.read(json, "$.semanas[1].dias[0].ejercicios[0].series[0].id");
    }

    private void limpiarCarpeta() throws Exception {
        if (Files.isDirectory(carpeta)) {
            try (var archivos = Files.list(carpeta)) {
                for (Path p : archivos.toList()) {
                    Files.deleteIfExists(p);
                }
            }
        }
    }

    private String crearPlantilla() throws Exception {
        String dia = "{\"dias\": [{\"numero\": 1, \"ejercicios\": [{\"ejercicioId\": " + sentadilla.getId()
                + ", \"series\": [{\"tipoCarga\": \"SIN_CARGA\", \"repeticiones\": 5}, "
                + "{\"tipoCarga\": \"SIN_CARGA\", \"repeticiones\": 5}]}]}]}";
        String cuerpo = "{\"nombre\": \"Fuerza\", \"semanas\": [" + dia + ", " + dia + "]}";
        return mvc.perform(post("/api/plantillas").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    private int asignar(Usuario delJugador) throws Exception {
        String respuesta = mvc.perform(post("/api/plantillas/" + plantilla + "/asignaciones")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jugadorIds\": [" + delJugador.getId() + "], \"fechaInicio\": \"" + hoy + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        em.flush();
        em.clear();
        return JsonPath.read(respuesta, "$[0].id");
    }

    private static MockMultipartFile archivoPrueba() {
        return new MockMultipartFile("archivo", "sentadilla.mov", "video/quicktime", "bytes".getBytes());
    }

    private ResultActions subir(Usuario usuario, int serieId) throws Exception {
        return mvc.perform(multipart("/api/jugadores/" + jugador.getId() + "/planes/" + plan
                        + "/series/" + serieId + "/clip")
                .file(archivoPrueba())
                .with(conCredenciales(usuario)));
    }

    @Test
    void flujoCompletoSubirVerConRangeComentarYBorrar() throws Exception {
        String creado = subir(jugador, serieHoy)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.serieId").value(serieHoy))
                .andExpect(jsonPath("$.duracionSegundos").value(13))
                .andExpect(jsonPath("$.tamanoBytes").value(VIDEO_FALSO.length))
                .andExpect(jsonPath("$.comentario").value(nullValue()))
                .andReturn().getResponse().getContentAsString();
        int clipId = JsonPath.read(creado, "$.id");

        // Avisos (T143): la subida avisa al entrenador, una vez.
        mvc.perform(get("/api/yo/avisos").with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.tipo == 'CLIP_SUBIDO')]", hasSize(1)))
                .andExpect(jsonPath("$[?(@.tipo == 'CLIP_SUBIDO')].clipId").value(clipId))
                .andExpect(jsonPath("$[?(@.tipo == 'CLIP_SUBIDO')].jugadorId").value(jugador.getId()))
                .andExpect(jsonPath("$[?(@.tipo == 'CLIP_SUBIDO')].ejercicioId").value(sentadilla.getId()));
        mvc.perform(get("/api/yo/avisos").with(conCredenciales(jugador)))
                .andExpect(jsonPath("$[?(@.tipo == 'CLIP_SUBIDO')]", hasSize(0)));

        // La fila guarda el ejercicio y la fecha del día y el texto de la serie.
        ClipTecnica guardado = clips.findById(clipId).orElseThrow();
        assertThat(guardado.getEjercicio().getId()).isEqualTo(sentadilla.getId());
        assertThat(guardado.getFecha()).isEqualTo(hoy);
        assertThat(guardado.getSerieTexto()).isEqualTo("5 reps");

        // No queda ningún archivo .original.
        try (var archivos = Files.list(carpeta)) {
            assertThat(archivos.map(p -> p.getFileName().toString()).toList())
                    .noneMatch(n -> n.endsWith(".original"))
                    .hasSize(2);
        }

        // Lo listan jugador, su entrenador y ADMIN; otro jugador y otro entrenador reciben 403.
        mvc.perform(get("/api/jugadores/" + jugador.getId() + "/planes/" + plan + "/clips")
                        .with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/jugadores/" + jugador.getId() + "/planes/" + plan + "/clips")
                        .with(conCredenciales(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/jugadores/" + jugador.getId() + "/planes/" + plan + "/clips")
                        .with(conCredenciales(otroJugador)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/jugadores/" + jugador.getId() + "/planes/" + plan + "/clips")
                        .with(conCredenciales(otroEntrenador)))
                .andExpect(status().isForbidden());

        // Enlace firmado (sin token): 200 completo, 206 con Range, 416 fuera de rango, portada JPEG.
        String enlaceJson = mvc.perform(get("/api/jugadores/" + jugador.getId() + "/planes/" + plan
                        + "/clips/" + clipId + "/enlace").with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String urlVideo = JsonPath.read(enlaceJson, "$.video");
        String urlPortada = JsonPath.read(enlaceJson, "$.portada");

        mvc.perform(get(urlVideo))
                .andExpect(status().isOk())
                .andExpect(header().string("Accept-Ranges", "bytes"))
                .andExpect(content().contentType("video/mp4"))
                .andExpect(content().bytes(VIDEO_FALSO));

        mvc.perform(get(urlVideo).header("Range", "bytes=0-4"))
                .andExpect(status().isPartialContent())
                .andExpect(header().string("Accept-Ranges", "bytes"))
                .andExpect(header().string("Content-Range", "bytes 0-4/" + VIDEO_FALSO.length))
                .andExpect(content().bytes("01234".getBytes(StandardCharsets.UTF_8)));

        mvc.perform(get(urlVideo).header("Range", "bytes=9999-"))
                .andExpect(status().isRequestedRangeNotSatisfiable());

        mvc.perform(get(urlPortada))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG))
                .andExpect(content().bytes(PORTADA_FALSA));

        // Enlace con firma inválida o vencido -> 403.
        mvc.perform(get("/api/clips/" + clipId + "/video?vence=9999999999&firma=mala"))
                .andExpect(status().isForbidden());
        long vencido = clock.instant().minusSeconds(10).getEpochSecond();
        mvc.perform(get("/api/clips/" + clipId + "/video?vence=" + vencido
                        + "&firma=" + enlaces.firmar(clipId, "video", vencido)))
                .andExpect(status().isForbidden());

        // Comentario del entrenador (solo su entrenador).
        mvc.perform(put("/api/jugadores/" + jugador.getId() + "/planes/" + plan
                        + "/clips/" + clipId + "/comentario")
                        .with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"texto\": \"Buena profundidad\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/jugadores/" + jugador.getId() + "/planes/" + plan
                        + "/clips/" + clipId + "/comentario")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"texto\": \"Buena profundidad\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.comentario").value("Buena profundidad"));
        mvc.perform(get("/api/yo/avisos").with(conCredenciales(jugador)))
                .andExpect(jsonPath("$[?(@.tipo == 'CLIP_COMENTADO')]", hasSize(1)))
                .andExpect(jsonPath("$[?(@.tipo == 'CLIP_COMENTADO')].clipId").value(clipId));
        mvc.perform(get("/api/yo/avisos").with(conCredenciales(entrenador)))
                .andExpect(jsonPath("$[?(@.tipo == 'CLIP_COMENTADO')]", hasSize(0)));

        mvc.perform(delete("/api/jugadores/" + jugador.getId() + "/planes/" + plan
                        + "/clips/" + clipId + "/comentario")
                        .with(conCredenciales(entrenador)))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/yo/avisos").with(conCredenciales(jugador)))
                .andExpect(jsonPath("$[?(@.tipo == 'CLIP_COMENTADO')]", hasSize(1)));
        mvc.perform(delete("/api/jugadores/" + jugador.getId() + "/planes/" + plan
                        + "/clips/" + clipId + "/comentario")
                        .with(conCredenciales(entrenador)))
                .andExpect(status().isNotFound());

        // Borrar clip (solo el propio jugador).
        mvc.perform(delete("/api/jugadores/" + jugador.getId() + "/planes/" + plan + "/clips/" + clipId)
                        .with(conCredenciales(entrenador)))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/jugadores/" + jugador.getId() + "/planes/" + plan + "/clips/" + clipId)
                        .with(conCredenciales(jugador)))
                .andExpect(status().isNoContent());

        try (var archivos = Files.list(carpeta)) {
            assertThat(archivos.toList()).isEmpty();
        }
    }

    @Test
    void rechazaSubidaPorReglasDeNegocioYPermisos() throws Exception {
        // Día futuro -> 400.
        subir(jugador, serieFutura).andExpect(status().isBadRequest());

        // Otro jugador, entrenador y ADMIN -> 403.
        subir(otroJugador, serieHoy).andExpect(status().isForbidden());
        subir(entrenador, serieHoy).andExpect(status().isForbidden());
        subir(admin, serieHoy).andExpect(status().isForbidden());

        // Más de 30 s -> 400.
        when(conversor.duracion(any())).thenReturn(31.2);
        subir(jugador, serieHoy).andExpect(status().isBadRequest());
        when(conversor.duracion(any())).thenReturn(10.0);

        // Segunda subida en la misma serie -> 409.
        subir(jugador, serieHoy).andExpect(status().isCreated());
        subir(jugador, serieHoy).andExpect(status().isConflict());

        // Función apagada -> 409 al subir, pero los clips previos se siguen viendo.
        mvc.perform(patch("/api/jugadores/" + jugador.getId() + "/funciones")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clips\": false}"))
                .andExpect(status().isOk());
        subir(jugador, serieHoy2).andExpect(status().isConflict());
        mvc.perform(get("/api/jugadores/" + jugador.getId() + "/planes/" + plan + "/clips")
                        .with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void elClipSobreviveAQuitarLaSerieYElEjercicioDelPlan() throws Exception {
        int clipSerie = JsonPath.read(subir(jugador, serieHoy).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");
        int clipSerie2 = JsonPath.read(subir(jugador, serieHoy2).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");
        String base = "/api/jugadores/" + jugador.getId() + "/planes/" + plan;
        String json = mvc.perform(get(base).with(conCredenciales(entrenador)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        int ejercicioDia = JsonPath.read(json, "$.semanas[0].dias[0].ejercicios[0].id");
        em.flush();
        em.clear();

        // Quitar la serie: el clip queda sin serie, con ejercicio y fecha.
        mvc.perform(delete(base + "/series/" + serieHoy).with(conCredenciales(entrenador)))
                .andExpect(status().isOk());
        em.flush();
        em.clear();
        ClipTecnica sinSerie = clips.findById(clipSerie).orElseThrow();
        assertThat(sinSerie.getSerie()).isNull();
        assertThat(sinSerie.getEjercicio().getId()).isEqualTo(sentadilla.getId());
        assertThat(sinSerie.getFecha()).isEqualTo(hoy);
        assertThat(sinSerie.getSerieTexto()).isEqualTo("5 reps");
        mvc.perform(get(base + "/clips").with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(clipSerie2));
        mvc.perform(get(base + "/clips/" + clipSerie + "/enlace").with(conCredenciales(entrenador)))
                .andExpect(status().isNotFound());
        mvc.perform(put(base + "/clips/" + clipSerie + "/comentario")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"texto\": \"Bien\"}"))
                .andExpect(status().isNotFound());

        // Quitar el ejercicio del día (con su otra serie): el otro clip también sigue.
        em.flush();
        em.clear();
        mvc.perform(delete(base + "/ejercicios/" + ejercicioDia).with(conCredenciales(entrenador)))
                .andExpect(status().isOk());
        em.flush();
        em.clear();
        ClipTecnica sinEjercicio = clips.findById(clipSerie2).orElseThrow();
        assertThat(sinEjercicio.getSerie()).isNull();
        assertThat(sinEjercicio.getEjercicio().getId()).isEqualTo(sentadilla.getId());
        assertThat(sinEjercicio.getFecha()).isEqualTo(hoy);
        mvc.perform(get(base + "/clips").with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get(base + "/clips/" + clipSerie2 + "/enlace").with(conCredenciales(entrenador)))
                .andExpect(status().isNotFound());
        assertThat(clips.findById(clipSerie)).isPresent();
    }

    @Test
    void borraClipsDeMasDeTreintaDiasYArchivosHuerfanos() throws Exception {
        String c1 = subir(jugador, serieHoy).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String c2 = subir(jugador, serieHoy2).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int idViejo = JsonPath.read(c1, "$.id");
        int idNuevo = JsonPath.read(c2, "$.id");

        ClipTecnica viejo = clips.findById(idViejo).orElseThrow();
        String archivoViejo = viejo.getArchivo();
        String archivoNuevo = clips.findById(idNuevo).orElseThrow().getArchivo();

        Instant vencido = clock.instant().minus(Duration.ofDays(ClipTecnicaService.DIAS_DE_VIDA + 1));
        Instant casiVencido = clock.instant().minus(Duration.ofDays(ClipTecnicaService.DIAS_DE_VIDA - 1));
        em.createNativeQuery("UPDATE clip_tecnica SET creado_en = :fecha WHERE id = :id")
                .setParameter("fecha", java.sql.Timestamp.from(vencido))
                .setParameter("id", idViejo)
                .executeUpdate();
        em.createNativeQuery("UPDATE clip_tecnica SET creado_en = :fecha WHERE id = :id")
                .setParameter("fecha", java.sql.Timestamp.from(casiVencido))
                .setParameter("id", idNuevo)
                .executeUpdate();
        em.flush();
        em.clear();

        // Huérfano viejo (> 1 día) y huérfano reciente (< 1 día).
        Path huerfanoViejo = carpeta.resolve("huerfano-viejo.mp4");
        Path huerfanoNuevo = carpeta.resolve("huerfano-nuevo.mp4");
        Files.writeString(huerfanoViejo, "x");
        Files.writeString(huerfanoNuevo, "y");
        Files.setLastModifiedTime(huerfanoViejo, FileTime.from(clock.instant().minus(Duration.ofDays(2))));

        clipService.borrarVencidosYHuerfanos();

        assertThat(clips.findById(idViejo)).isEmpty();
        assertThat(clips.findById(idNuevo)).isPresent();
        assertThat(Files.exists(carpeta.resolve(archivoViejo + ".mp4"))).isFalse();
        assertThat(Files.exists(carpeta.resolve(archivoViejo + ".jpg"))).isFalse();
        assertThat(Files.exists(carpeta.resolve(archivoNuevo + ".mp4"))).isTrue();
        assertThat(Files.exists(huerfanoViejo)).isFalse();
        assertThat(Files.exists(huerfanoNuevo)).isTrue();
    }

    // --- Clips del jugador fuera del plan (T140) ---

    private int subirYLeerId(Usuario usuario, int serieId) throws Exception {
        return JsonPath.read(subir(usuario, serieId).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");
    }

    private void quitarSerie(int serieId) throws Exception {
        mvc.perform(delete("/api/jugadores/" + jugador.getId() + "/planes/" + plan + "/series/" + serieId)
                        .with(conCredenciales(entrenador)))
                .andExpect(status().isOk());
        em.flush();
        em.clear();
    }

    private int guardarClip(Ejercicio ejercicio, Instant creadoEn) {
        ClipTecnica clip = clips.saveAndFlush(new ClipTecnica(null, ejercicio, hoy, "3 reps",
                em.getReference(Usuario.class, jugador.getId()), "directo-" + creadoEn.toEpochMilli(),
                10, 100L, creadoEn));
        em.clear();
        return clip.getId();
    }

    // Un clip subido por la API y sin serie: el archivo existe.
    private int clipSinSerie() throws Exception {
        int id = subirYLeerId(jugador, serieHoy);
        em.flush();
        em.clear();
        quitarSerie(serieHoy);
        return id;
    }

    private String rutaJugador() {
        return "/api/jugadores/" + jugador.getId() + "/clips";
    }

    @Test
    void listaLosClipsDeTodosLosPlanesIncluidosLosSinSerieDelMasNuevoAlMasViejo() throws Exception {
        int clipPlan1 = subirYLeerId(jugador, serieHoy);
        int clipSinSerie = subirYLeerId(jugador, serieHoy2);
        em.flush();
        em.clear();
        quitarSerie(serieHoy2);

        // Reasignar crea el plan 2 y desactiva el 1.
        int plan2 = asignar(jugador);
        String json = mvc.perform(get("/api/jugadores/" + jugador.getId() + "/planes/" + plan2)
                        .with(conCredenciales(admin)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        int serie2 = JsonPath.read(json, "$.semanas[0].dias[0].ejercicios[0].series[0].id");
        int clipPlan2 = JsonPath.read(mvc.perform(multipart("/api/jugadores/" + jugador.getId()
                        + "/planes/" + plan2 + "/series/" + serie2 + "/clip")
                        .file(archivoPrueba()).with(conCredenciales(jugador)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");

        Ejercicio otro = datos.ejercicio("P");
        int viejo = guardarClip(otro, Instant.parse("2020-01-01T12:00:00Z"));

        mvc.perform(get(rutaJugador()).with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].id").value(clipPlan2))
                .andExpect(jsonPath("$[1].id").value(clipSinSerie))
                .andExpect(jsonPath("$[2].id").value(clipPlan1))
                .andExpect(jsonPath("$[3].id").value(viejo))
                .andExpect(jsonPath("$[0].ejercicioId").value(sentadilla.getId()))
                .andExpect(jsonPath("$[0].ejercicioNombre").value(sentadilla.getNombre()))
                .andExpect(jsonPath("$[0].fecha").value(hoy.toString()))
                .andExpect(jsonPath("$[0].serie").value("5 reps"))
                .andExpect(jsonPath("$[0].comentario").value(nullValue()))
                .andExpect(jsonPath("$[0].creadoEn").exists())
                .andExpect(jsonPath("$[3].ejercicioId").value(otro.getId()))
                .andExpect(jsonPath("$[3].serie").value("3 reps"));

        mvc.perform(get(rutaJugador() + "?ejercicioId=" + otro.getId()).with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(viejo));
        mvc.perform(get(rutaJugador() + "?ejercicioId=" + sentadilla.getId()).with(conCredenciales(jugador)))
                .andExpect(jsonPath("$", hasSize(3)));
    }

    @Test
    void seBorraElSeCalculaEnLaZonaDeLaApp() throws Exception {
        // 2026-01-10 02:00 UTC es el 9 en Buenos Aires (UTC-3); + 30 días = 2026-02-08.
        guardarClip(sentadilla, Instant.parse("2026-01-10T02:00:00Z"));

        mvc.perform(get(rutaJugador()).with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].seBorraEl").value("2026-02-08"));
    }

    @Test
    void unJugadorSinClipsRecibeUnaListaVacia() throws Exception {
        mvc.perform(get("/api/jugadores/" + otroJugador.getId() + "/clips").with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void listaYEnlaceFueraDelPlanRespetanPermisosYElClipDeOtroJugadorDa404() throws Exception {
        int clipId = clipSinSerie();
        String enlace = rutaJugador() + "/" + clipId + "/enlace";

        for (Usuario permitido : new Usuario[] {jugador, entrenador, admin}) {
            mvc.perform(get(rutaJugador()).with(conCredenciales(permitido))).andExpect(status().isOk());
            mvc.perform(get(enlace).with(conCredenciales(permitido))).andExpect(status().isOk());
        }
        for (Usuario ajeno : new Usuario[] {otroEntrenador, otroJugador}) {
            mvc.perform(get(rutaJugador()).with(conCredenciales(ajeno))).andExpect(status().isForbidden());
            mvc.perform(get(enlace).with(conCredenciales(ajeno))).andExpect(status().isForbidden());
        }

        // El clip del jugador pedido por la ruta de otro jugador del mismo entrenador.
        mvc.perform(get("/api/jugadores/" + otroJugador.getId() + "/clips/" + clipId + "/enlace")
                        .with(conCredenciales(entrenador)))
                .andExpect(status().isNotFound());

        // El enlace de un clip sin serie sirve el video.
        String json = mvc.perform(get(enlace).with(conCredenciales(jugador)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        mvc.perform(get((String) JsonPath.read(json, "$.video"))).andExpect(status().isOk());
    }

    @Test
    void comentarYBorrarFueraDelPlanUnClipSinSerie() throws Exception {
        int clipId = clipSinSerie();
        String ruta = rutaJugador() + "/" + clipId;
        String comentario = ruta + "/comentario";
        String cuerpo = "{\"texto\": \"Baja más\"}";

        mvc.perform(put(comentario).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(clipId))
                .andExpect(jsonPath("$.comentario").value("Baja más"));
        for (Usuario nopermitido : new Usuario[] {jugador, admin, otroEntrenador}) {
            mvc.perform(put(comentario).with(conCredenciales(nopermitido))
                            .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                    .andExpect(status().isForbidden());
            mvc.perform(delete(comentario).with(conCredenciales(nopermitido)))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(get(rutaJugador()).with(conCredenciales(jugador)))
                .andExpect(jsonPath("$[0].comentario").value("Baja más"));

        mvc.perform(delete(comentario).with(conCredenciales(entrenador))).andExpect(status().isNoContent());
        mvc.perform(delete(comentario).with(conCredenciales(entrenador))).andExpect(status().isNotFound());

        mvc.perform(delete(ruta).with(conCredenciales(entrenador))).andExpect(status().isForbidden());
        mvc.perform(delete(ruta).with(conCredenciales(jugador))).andExpect(status().isNoContent());
        assertThat(clips.findById(clipId)).isEmpty();
        mvc.perform(delete(ruta).with(conCredenciales(jugador))).andExpect(status().isNotFound());
        mvc.perform(put(comentario).with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isNotFound());
    }

    @Test
    void conElJugadorDesactivadoBorrarYComentarFueraDelPlanDan409() throws Exception {
        int clipId = clipSinSerie();
        mvc.perform(post("/api/jugadores/" + jugador.getId() + "/desactivar").with(conCredenciales(entrenador)))
                .andExpect(status().isOk());

        mvc.perform(put(rutaJugador() + "/" + clipId + "/comentario").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"texto\": \"Bien\"}"))
                .andExpect(status().isConflict());
        mvc.perform(delete(rutaJugador() + "/" + clipId).with(conCredenciales(jugador)))
                .andExpect(status().isConflict());
    }
}
