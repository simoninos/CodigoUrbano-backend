package com.cookingplastic.triskeledu.progreso.controller;

import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.ComentarioEnvio;
import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.ComentarioRespuesta;
import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.RespuestaRegistro;
import com.cookingplastic.triskeledu.progreso.security.UsuarioActual;
import com.cookingplastic.triskeledu.progreso.service.ComentarioService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// Comentarios de los lugares (ACT-04, RN-17)
@RestController
@RequestMapping("/api/comentarios")
public class ComentarioController {

    private final ComentarioService comentarios;

    public ComentarioController(ComentarioService comentarios) {
        this.comentarios = comentarios;
    }

    // D-16: /api/comentarios?puntoId=...
    @GetMapping
    public List<ComentarioRespuesta> dePunto(@RequestParam String puntoId, @AuthenticationPrincipal Jwt jwt) {
        return comentarios.dePunto(puntoId, jwt.getTokenValue());
    }

    // BKD-06: comentarios pendientes del teléfono -> una respuesta por comentario
    @PostMapping("/sincronizar")
    public List<RespuestaRegistro> sincronizar(@RequestBody @Size(max = 200) List<@Valid ComentarioEnvio> envios,
                                               @AuthenticationPrincipal Jwt jwt) {
        return comentarios.sincronizar(envios, UsuarioActual.desde(jwt), jwt.getTokenValue());
    }

    // 204; 403 si no es suyo (salvo el administrador)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
        comentarios.eliminar(id, UsuarioActual.desde(jwt));
        return ResponseEntity.noContent().build();
    }
}
