package com.entrenamiento.app_entrenamiento.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;

// ffmpeg del contenedor del servidor (T88, T89). Convierte a MP4 H.264 de 720p
// (el lado corto) sin audio, sin metadatos (el GPS del iPhone va en ellos) y
// con el moov al principio (+faststart) para que el iPhone pueda pedir por
// partes. La portada sale del MP4 ya convertido. No hay corte por tiempo en la
// subida: solo este tope largo para que un ffmpeg colgado no quede para siempre.
@Component
public class ConversorFfmpeg implements ConversorVideo {

    static final int MINUTOS_MAXIMOS = 10;

    private static final Pattern DURACION = Pattern.compile("Duration: (\\d+):(\\d{2}):(\\d{2}(?:\\.\\d+)?)");

    // Lado corto de a lo sumo 720 px; el otro lado sigue la proporción y queda par.
    static final String FILTRO = "scale=w='if(gt(iw,ih),-2,min(720,iw))':h='if(gt(iw,ih),min(720,ih),-2)'";

    private final String ffmpeg;

    public ConversorFfmpeg(@Value("${app.clips.ffmpeg:ffmpeg}") String ffmpeg) {
        this.ffmpeg = ffmpeg;
    }

    @Override
    public double duracion(Path video) {
        // "ffmpeg -i" sin salida termina con error, pero antes imprime los datos del archivo.
        String salida = ejecutar(List.of(ffmpeg, "-hide_banner", "-nostdin", "-i", video.toString()));
        return parsearDuracion(salida);
    }

    @Override
    public void convertir(Path original, Path mp4, Path portada) {
        int codigo = codigoDe(List.of(ffmpeg, "-hide_banner", "-nostdin", "-loglevel", "error", "-y",
                "-i", original.toString(),
                "-map", "0:v:0", "-an",
                "-vf", FILTRO,
                "-c:v", "libx264", "-preset", "veryfast", "-crf", "26", "-pix_fmt", "yuv420p",
                "-movflags", "+faststart",
                "-map_metadata", "-1", "-map_chapters", "-1",
                "-f", "mp4", mp4.toString()));
        if (codigo != 0) {
            throw new DatosInvalidosException("No se pudo convertir el video.");
        }
        codigo = codigoDe(List.of(ffmpeg, "-hide_banner", "-nostdin", "-loglevel", "error", "-y",
                "-i", mp4.toString(),
                "-map_metadata", "-1",
                "-vf", "thumbnail", "-frames:v", "1", "-q:v", "5",
                "-f", "image2", portada.toString()));
        if (codigo != 0) {
            throw new IllegalStateException("ffmpeg no pudo sacar la portada");
        }
    }

    // "Duration: 00:00:12.48" → 12,48. Sin duración o sin pista de video, no es un video.
    static double parsearDuracion(String salida) {
        Matcher m = DURACION.matcher(salida);
        if (!m.find() || !salida.contains("Video:")) {
            throw new DatosInvalidosException("El archivo no es un video que se pueda leer.");
        }
        return Integer.parseInt(m.group(1)) * 3600.0 + Integer.parseInt(m.group(2)) * 60.0
                + Double.parseDouble(m.group(3));
    }

    private String ejecutar(List<String> comando) {
        return correr(comando).salida();
    }

    private int codigoDe(List<String> comando) {
        return correr(comando).codigo();
    }

    private record Resultado(int codigo, String salida) {
    }

    private Resultado correr(List<String> comando) {
        Path registro = null;
        try {
            // La salida va a un archivo: leerla del pipe antes de esperar dejaría colgado
            // al servidor con un ffmpeg que no termina.
            registro = Files.createTempFile("ffmpeg", ".log");
            Process proceso = new ProcessBuilder(comando)
                    .redirectErrorStream(true)
                    .redirectOutput(registro.toFile())
                    .start();
            if (!proceso.waitFor(MINUTOS_MAXIMOS, TimeUnit.MINUTES)) {
                proceso.destroyForcibly();
                throw new IllegalStateException("ffmpeg tardó más de " + MINUTOS_MAXIMOS + " minutos");
            }
            return new Resultado(proceso.exitValue(), Files.readString(registro, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo ejecutar ffmpeg", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Se interrumpió ffmpeg", e);
        } finally {
            if (registro != null) {
                try {
                    Files.deleteIfExists(registro);
                } catch (IOException e) {
                    // Un log temporal que no se borra no frena nada.
                }
            }
        }
    }
}
