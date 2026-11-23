package com.cookingplastic.triskeledu.contenido.controller;

import com.cookingplastic.triskeledu.contenido.dto.CapsulaDtos.CapsulaRespuesta;
import com.cookingplastic.triskeledu.contenido.dto.CapsulaDtos.CapsulaSolicitud;
import com.cookingplastic.triskeledu.contenido.security.UsuarioActual;
import com.cookingplastic.triskeledu.contenido.service.CapsulaService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Endpoints de cápsulas (Mis cápsulas del creador, P17 y P18)
@RestController
@RequestMapping("/api/capsulas")
public class CapsulaController {

    private final CapsulaService servicio;

    public CapsulaController(CapsulaService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<CapsulaRespuesta> listar(@AuthenticationPrincipal Jwt jwt) {
        return servicio.listar(UsuarioActual.desde(jwt));
    }

    @GetMapping("/{id}")
    public CapsulaRespuesta obtener(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
        return servicio.obtener(id, UsuarioActual.desde(jwt));
    }

    // CRE-02
    @PostMapping
    public ResponseEntity<CapsulaRespuesta> crear(@Valid @RequestBody CapsulaSolicitud solicitud, @AuthenticationPrincipal Jwt jwt) {
        CapsulaRespuesta creada = servicio.crear(solicitud, UsuarioActual.desde(jwt));
        return ResponseEntity.created(URI.create("/api/capsulas/" + creada.id())).body(creada);
    }

    // CRE-06
    @PutMapping("/{id}")
    public CapsulaRespuesta actualizar(@PathVariable String id, @Valid @RequestBody CapsulaSolicitud solicitud,
                                       @AuthenticationPrincipal Jwt jwt) {
        return servicio.actualizar(id, solicitud, UsuarioActual.desde(jwt));
    }

    // CRE-05
    @PostMapping("/{id}/publicar")
    public CapsulaRespuesta publicar(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
        return servicio.publicar(id, UsuarioActual.desde(jwt));
    }

    // CRE-05 y RN-21
    @PostMapping("/{id}/retirar")
    public CapsulaRespuesta retirar(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
        return servicio.retirar(id, UsuarioActual.desde(jwt));
    }

    // CRE-06
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
        servicio.eliminar(id, UsuarioActual.desde(jwt));
        return ResponseEntity.noContent().build();
    }
}
