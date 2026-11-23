package com.cookingplastic.triskeledu.contenido.security;

import com.cookingplastic.triskeledu.contenido.exception.Errores.SinPermiso;
import com.cookingplastic.triskeledu.contenido.model.Enums.Rol;
import org.springframework.security.oauth2.jwt.Jwt;

// Quién hace la petición, leído del token: id (claim "sub") y rol (claim "rol")
public record UsuarioActual(String id, Rol rol) {

    public static UsuarioActual desde(Jwt jwt) {
        try {
            return new UsuarioActual(jwt.getSubject(), Rol.valueOf(jwt.getClaimAsString("rol")));
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new SinPermiso("El token no trae un rol válido");
        }
    }

    public boolean esAdministrador() {
        return rol == Rol.ADMINISTRADOR;
    }

    public boolean esCreador() {
        return rol == Rol.CREADOR;
    }

    public void exigirAdministrador() {
        if (!esAdministrador()) {
            throw new SinPermiso("Solo un administrador puede hacer esto");
        }
    }

    public void exigirCreador() {
        if (!esCreador()) {
            throw new SinPermiso("Solo un creador de contenido puede hacer esto");
        }
    }
}
