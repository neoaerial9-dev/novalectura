package com.novalectura.api.service;

import com.novalectura.api.exception.RecursoNoEncontradoException;
import com.novalectura.api.exception.SolicitudInvalidaException;
import com.novalectura.api.model.Imagen;
import com.novalectura.api.repository.ImagenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Guarda las portadas en la base de datos (no en disco: el disco de Render se borra en cada reinicio).
 * El tipo se decide por el contenido real del archivo, no por el nombre ni por el Content-Type del cliente.
 */
@Service
@RequiredArgsConstructor
public class AlmacenImagenes {

    public static final long MAX_BYTES = 2L * 1024 * 1024;
    public static final String PREFIJO = "/api/imagenes/";

    private static final Pattern NOMBRE_VALIDO =
            Pattern.compile("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|png|webp)$");

    public record ImagenLeida(byte[] contenido, String tipo) {
    }

    private final ImagenRepository imagenRepository;

    public String guardar(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) {
            throw new SolicitudInvalidaException("Selecciona una imagen");
        }
        if (archivo.getSize() > MAX_BYTES) {
            throw new SolicitudInvalidaException("La imagen no puede superar los 2 MB");
        }
        byte[] contenido;
        try {
            contenido = archivo.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer la imagen", e);
        }
        String extension = detectarExtension(contenido);
        if (extension == null) {
            throw new SolicitudInvalidaException("Solo se permiten imágenes JPG, PNG o WEBP");
        }
        String nombre = UUID.randomUUID() + "." + extension;
        imagenRepository.save(Imagen.builder()
                .nombre(nombre)
                .tipo(tipoDe(extension))
                .contenido(contenido)
                .fechaSubida(Instant.now())
                .build());
        return PREFIJO + nombre;
    }

    public ImagenLeida cargar(String nombre) {
        if (nombre == null || !NOMBRE_VALIDO.matcher(nombre).matches()) {
            throw new RecursoNoEncontradoException("Imagen no encontrada");
        }
        Imagen imagen = imagenRepository.findById(nombre)
                .orElseThrow(() -> new RecursoNoEncontradoException("Imagen no encontrada"));
        return new ImagenLeida(imagen.getContenido(), imagen.getTipo());
    }

    public void eliminar(String ruta) {
        if (ruta == null || !ruta.startsWith(PREFIJO)) {
            return;
        }
        String nombre = ruta.substring(PREFIJO.length());
        if (!NOMBRE_VALIDO.matcher(nombre).matches()) {
            return;
        }
        imagenRepository.deleteById(nombre);
    }

    /** Borra las imágenes que ningún libro usa y que tienen más de {@code antiguedadMinima}. */
    @Transactional
    public int limpiarHuerfanas(Set<String> rutasEnUso, Duration antiguedadMinima) {
        Instant limite = Instant.now().minus(antiguedadMinima);
        List<String> huerfanas = imagenRepository.findNombresSubidosAntesDe(limite).stream()
                .filter(nombre -> !rutasEnUso.contains(PREFIJO + nombre))
                .toList();
        if (huerfanas.isEmpty()) {
            return 0;
        }
        imagenRepository.deleteAllById(huerfanas);
        return huerfanas.size();
    }

    private static String detectarExtension(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G'
                && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A) {
            return "png";
        }
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "webp";
        }
        return null;
    }

    private static String tipoDe(String extension) {
        return switch (extension) {
            case "png" -> "image/png";
            case "webp" -> "image/webp";
            default -> "image/jpeg";
        };
    }
}
