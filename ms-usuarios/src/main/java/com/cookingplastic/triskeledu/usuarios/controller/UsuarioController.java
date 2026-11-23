package com.cookingplastic.triskeledu.usuarios.controller;

import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.CambioClaveSolicitud;
import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.NombresSolicitud;
import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.PerfilSolicitud;
import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.PreferenciasDto;
import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.UsuarioRespuesta;
import com.cookingplastic.triskeledu.usuarios.service.PerfilService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Perfil y preferencias del usuario del token ("yo"): el id sale del token, nunca de la URL (BKD-05)
@RestController
@RequestMapping("/api/usuarios")
public class UsuarioController {

    private final PerfilService perfiles;

    public UsuarioController(PerfilService perfiles) {
        this.perfiles = perfiles;
    }

    // PER-02 (P15)
    @GetMapping("/yo")
    public UsuarioRespuesta perfil(@AuthenticationPrincipal Jwt jwt) {
        return perfiles.perfil(jwt.getSubject());
    }

    @PutMapping("/yo")
    public UsuarioRespuesta cambiarUsername(@Valid @RequestBody PerfilSolicitud solicitud, @AuthenticationPrincipal Jwt jwt) {
        return perfiles.cambiarUsername(jwt.getSubject(), solicitud.username());
    }

    @PutMapping("/yo/clave")
    public ResponseEntity<Void> cambiarClave(@Valid @RequestBody CambioClaveSolicitud solicitud, @AuthenticationPrincipal Jwt jwt) {
        perfiles.cambiarClave(jwt.getSubject(), solicitud);
        return ResponseEntity.noContent().build();
    }

    // PER-01 (P08)
    @GetMapping("/yo/preferencias")
    public PreferenciasDto preferencias(@AuthenticationPrincipal Jwt jwt) {
        return perfiles.preferencias(jwt.getSubject());
    }

    @PutMapping("/yo/preferencias")
    public PreferenciasDto guardarPreferencias(@Valid @RequestBody PreferenciasDto preferencias, @AuthenticationPrincipal Jwt jwt) {
        return perfiles.guardarPreferencias(jwt.getSubject(), preferencias);
    }

    // Lo usa ms-progreso para mostrar nombres en el ranking y los comentarios: {"ids": [...]} -> {id: username}
    @PostMapping("/nombres")
    public Map<String, String> nombres(@Valid @RequestBody NombresSolicitud solicitud) {
        return perfiles.nombres(solicitud.ids());
    }
}
