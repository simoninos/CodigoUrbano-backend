package com.cookingplastic.triskeledu.contenido.service;

import com.cookingplastic.triskeledu.contenido.exception.Errores.DatoInvalido;
import com.cookingplastic.triskeledu.contenido.exception.Errores.NoEncontrado;
import com.cookingplastic.triskeledu.contenido.security.UsuarioActual;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

// ADM-03: las imágenes de los puntos viven en el servidor, no en el teléfono que las eligió. El administrador sube
// el archivo y el punto guarda la ruta que devuelve (imagenUri = "/api/puntos/imagenes/<id>.jpg"); la app le
// antepone la dirección del servidor que esté usando. Los archivos quedan en una carpeta (un volumen de Docker)
@Service
public class ImagenService {

    public static final String RUTA = "/api/puntos/imagenes/";
    public static final long MAXIMO_BYTES = 5L * 1024 * 1024;

    // solo los nombres que genera este servicio: evita leer archivos fuera de la carpeta ("../")
    private static final Pattern NOMBRE = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|png|webp)");

    private final Path carpeta;

    public ImagenService(@Value("${triskeledu.imagenes.carpeta}") String carpeta) {
        this.carpeta = Path.of(carpeta).toAbsolutePath().normalize();
    }

    public record Imagen(byte[] bytes, MediaType tipo) {
    }

    public String guardar(MultipartFile archivo, UsuarioActual usuario) {
        usuario.exigirAdministrador();
        if (archivo == null || archivo.isEmpty()) {
            throw new DatoInvalido("Falta la imagen");
        }
        if (archivo.getSize() > MAXIMO_BYTES) {
            throw new DatoInvalido("La imagen pesa más de 5 MB");
        }
        try {
            byte[] bytes = archivo.getBytes();
            // el tipo se lee del contenido, no del nombre ni del Content-Type que manda el cliente
            String extension = extension(bytes);
            if (extension == null) {
                throw new DatoInvalido("La imagen debe ser JPG, PNG o WebP");
            }
            String nombre = UUID.randomUUID() + "." + extension;
            Files.createDirectories(carpeta);
            Files.write(carpeta.resolve(nombre), bytes);
            return RUTA + nombre;
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo guardar la imagen", e);
        }
    }

    // ADM-03: borra el archivo de una imagen del servidor cuando el punto la cambia o se elimina. Otras imagenUri
    // (la imagen de prueba de la app, un content:// antiguo) no son archivos de aquí y se ignoran. Si el archivo
    // no se puede borrar, solo queda ocupando espacio: el punto ya se guardó
    public void borrar(String ruta) {
        if (ruta == null || !ruta.startsWith(RUTA)) {
            return;
        }
        String nombre = ruta.substring(RUTA.length());
        if (!NOMBRE.matcher(nombre).matches()) {
            return;
        }
        try {
            Files.deleteIfExists(carpeta.resolve(nombre));
        } catch (IOException e) {
            // queda el archivo huérfano; no afecta a ningún punto
        }
    }

    public Imagen leer(String nombre) {
        if (nombre == null || !NOMBRE.matcher(nombre).matches()) {
            throw new NoEncontrado("La imagen no existe");
        }
        Path archivo = carpeta.resolve(nombre);
        if (!Files.isRegularFile(archivo)) {
            throw new NoEncontrado("La imagen no existe");
        }
        try {
            return new Imagen(Files.readAllBytes(archivo), tipo(nombre));
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer la imagen", e);
        }
    }

    // firmas de los formatos: JPEG FF D8 FF, PNG 89 50 4E 47, WebP "RIFF" .... "WEBP"
    static String extension(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (b.length >= 4 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "png";
        }
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "webp";
        }
        return null;
    }

    private static MediaType tipo(String nombre) {
        if (nombre.endsWith(".png")) {
            return MediaType.IMAGE_PNG;
        }
        if (nombre.endsWith(".webp")) {
            return MediaType.parseMediaType("image/webp");
        }
        return MediaType.IMAGE_JPEG;
    }
}
