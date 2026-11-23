package com.cookingplastic.triskeledu.usuarios.controller;

import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.UsuarioRespuesta;
import com.cookingplastic.triskeledu.usuarios.security.UsuarioActual;
import com.cookingplastic.triskeledu.usuarios.service.SolicitudService;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// ADM-10 (P22): solicitudes de creador. Un cliente o creador recibe 403 (BKD-05)
@RestController
@RequestMapping("/api/solicitudes")
public class SolicitudController {

    private final SolicitudService solicitudes;

    public SolicitudController(SolicitudService solicitudes) {
        this.solicitudes = solicitudes;
    }

    @GetMapping
    public List<UsuarioRespuesta> pendientes(@AuthenticationPrincipal Jwt jwt) {
        return solicitudes.pendientes(UsuarioActual.desde(jwt));
    }

    @PostMapping("/{usuarioId}/aprobar")
    public UsuarioRespuesta aprobar(@PathVariable String usuarioId, @AuthenticationPrincipal Jwt jwt) {
        return solicitudes.responder(usuarioId, true, UsuarioActual.desde(jwt));
    }

    @PostMapping("/{usuarioId}/rechazar")
    public UsuarioRespuesta rechazar(@PathVariable String usuarioId, @AuthenticationPrincipal Jwt jwt) {
        return solicitudes.responder(usuarioId, false, UsuarioActual.desde(jwt));
    }
}
