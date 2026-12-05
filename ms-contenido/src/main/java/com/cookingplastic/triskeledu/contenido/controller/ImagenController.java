package com.cookingplastic.triskeledu.contenido.controller;

import com.cookingplastic.triskeledu.contenido.security.UsuarioActual;
import com.cookingplastic.triskeledu.contenido.service.ImagenService;
import com.cookingplastic.triskeledu.contenido.service.ImagenService.Imagen;
import java.net.URI;
import java.time.Duration;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

// ADM-03: subir y servir las imágenes de los puntos. Pasa por el gateway como el resto de /api/puntos/**
@RestController
@RequestMapping("/api/puntos/imagenes")
public class ImagenController {

    public record ImagenRespuesta(String ruta) {
    }

    private final ImagenService servicio;

    public ImagenController(ImagenService servicio) {
        this.servicio = servicio;
    }

    // solo el administrador (403 si no); 201 con la ruta que se guarda en imagenUri
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImagenRespuesta> subir(@RequestParam("archivo") MultipartFile archivo,
                                                 @AuthenticationPrincipal Jwt jwt) {
        String ruta = servicio.guardar(archivo, UsuarioActual.desde(jwt));
        return ResponseEntity.created(URI.create(ruta)).body(new ImagenRespuesta(ruta));
    }

    // sin token (SeguridadConfig): el cargador de imágenes de la app no manda la cabecera Authorization.
    // El nombre es un UUID que no se puede adivinar. Un archivo nunca cambia: el teléfono lo guarda en caché
    @GetMapping("/{nombre}")
    public ResponseEntity<byte[]> ver(@PathVariable String nombre) {
        Imagen imagen = servicio.leer(nombre);
        return ResponseEntity.ok()
                .contentType(imagen.tipo())
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                .body(imagen.bytes());
    }
}
