package com.cookingplastic.triskeledu.contenido.controller;

import com.cookingplastic.triskeledu.contenido.dto.PuntoDtos.ActivoSolicitud;
import com.cookingplastic.triskeledu.contenido.dto.PuntoDtos.AsociarSolicitud;
import com.cookingplastic.triskeledu.contenido.dto.PuntoDtos.PuntoRespuesta;
import com.cookingplastic.triskeledu.contenido.dto.PuntoDtos.PuntoSolicitud;
import com.cookingplastic.triskeledu.contenido.security.UsuarioActual;
import com.cookingplastic.triskeledu.contenido.service.PuntoService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Endpoints de puntos de interés. El controller solo traduce HTTP: valida el cuerpo (@Valid),
// lee quién llama desde el token y delega las reglas en PuntoService
@RestController
@RequestMapping("/api/puntos")
public class PuntoController {

    private final PuntoService servicio;

    public PuntoController(PuntoService servicio) {
        this.servicio = servicio;
    }

    // MAP-02: los puntos que el rol puede ver (RN-15)
    @GetMapping
    public List<PuntoRespuesta> listar(@AuthenticationPrincipal Jwt jwt) {
        return servicio.listar(UsuarioActual.desde(jwt));
    }

    @GetMapping("/{id}")
    public PuntoRespuesta obtener(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
        return servicio.obtener(id, UsuarioActual.desde(jwt));
    }

    // ESC-01: buscar el punto por el código leído en el QR
    @GetMapping("/qr/{codigo}")
    public PuntoRespuesta porCodigoQr(@PathVariable String codigo, @AuthenticationPrincipal Jwt jwt) {
        return servicio.porCodigoQr(codigo, UsuarioActual.desde(jwt));
    }

    // ADM-02: 201 Created con la ubicación del punto nuevo
    @PostMapping
    public ResponseEntity<PuntoRespuesta> crear(@Valid @RequestBody PuntoSolicitud solicitud, @AuthenticationPrincipal Jwt jwt) {
        PuntoRespuesta creado = servicio.crear(solicitud, UsuarioActual.desde(jwt));
        return ResponseEntity.created(URI.create("/api/puntos/" + creado.id())).body(creado);
    }

    // ADM-05
    @PutMapping("/{id}")
    public PuntoRespuesta actualizar(@PathVariable String id, @Valid @RequestBody PuntoSolicitud solicitud,
                                     @AuthenticationPrincipal Jwt jwt) {
        return servicio.actualizar(id, solicitud, UsuarioActual.desde(jwt));
    }

    // ADM-09: el interruptor Activo
    @PatchMapping("/{id}/activo")
    public PuntoRespuesta cambiarActivo(@PathVariable String id, @Valid @RequestBody ActivoSolicitud solicitud,
                                        @AuthenticationPrincipal Jwt jwt) {
        return servicio.cambiarActivo(id, solicitud.activo(), UsuarioActual.desde(jwt));
    }

    // CRE-08 y ADM-07
    @PutMapping("/{id}/capsula")
    public PuntoRespuesta asociarCapsula(@PathVariable String id, @Valid @RequestBody AsociarSolicitud solicitud,
                                         @AuthenticationPrincipal Jwt jwt) {
        return servicio.asociarCapsula(id, solicitud.capsulaId(), UsuarioActual.desde(jwt));
    }

    // ADM-06: 204 No Content
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
        servicio.eliminar(id, UsuarioActual.desde(jwt), jwt.getTokenValue());
        return ResponseEntity.noContent().build();
    }
}
