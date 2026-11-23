package com.cookingplastic.triskeledu.usuarios.service;

import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.CambioClaveSolicitud;
import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.PreferenciasDto;
import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.UsuarioRespuesta;
import com.cookingplastic.triskeledu.usuarios.exception.Errores.ErrorDeCampo;
import com.cookingplastic.triskeledu.usuarios.exception.Errores.NoEncontrado;
import com.cookingplastic.triskeledu.usuarios.model.Preferencias;
import com.cookingplastic.triskeledu.usuarios.model.Usuario;
import com.cookingplastic.triskeledu.usuarios.repository.PreferenciasRepository;
import com.cookingplastic.triskeledu.usuarios.repository.UsuarioRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// PER-01 (preferencias) y PER-02 (perfil). Cada operación actúa sobre el usuario del token: nadie edita a otro
@Service
public class PerfilService {

    public static final String CLAVE_INCORRECTA = "La contraseña actual no es correcta";

    private final UsuarioRepository usuarios;
    private final PreferenciasRepository preferencias;
    private final PasswordEncoder claves;

    public PerfilService(UsuarioRepository usuarios, PreferenciasRepository preferencias, PasswordEncoder claves) {
        this.usuarios = usuarios;
        this.preferencias = preferencias;
        this.claves = claves;
    }

    @Transactional(readOnly = true)
    public UsuarioRespuesta perfil(String usuarioId) {
        return UsuarioRespuesta.desde(buscar(usuarioId));
    }

    // PER-02: mismas reglas del registro y único (sin contar al propio usuario)
    @Transactional
    public UsuarioRespuesta cambiarUsername(String usuarioId, String username) {
        Usuario u = buscar(usuarioId);
        if (usuarios.existsByUsernameIgnoreCaseAndIdNot(username, usuarioId)) {
            throw ErrorDeCampo.enUso("username", "Ese nombre ya está en uso");
        }
        u.setUsername(username);
        return UsuarioRespuesta.desde(usuarios.save(u));
    }

    // PER-02: pide la contraseña actual antes de guardar la nueva
    @Transactional
    public void cambiarClave(String usuarioId, CambioClaveSolicitud s) {
        Usuario u = buscar(usuarioId);
        if (!claves.matches(s.claveActual(), u.getClaveHash())) {
            throw ErrorDeCampo.invalido("claveActual", CLAVE_INCORRECTA);
        }
        u.setClaveHash(claves.encode(s.claveNueva()));
        usuarios.save(u);
    }

    @Transactional
    public PreferenciasDto preferencias(String usuarioId) {
        return PreferenciasDto.desde(filaPreferencias(usuarioId));
    }

    @Transactional
    public PreferenciasDto guardarPreferencias(String usuarioId, PreferenciasDto d) {
        Preferencias p = filaPreferencias(usuarioId);
        p.setTemaNoche(d.temaNoche());
        p.setNotifLugaresCercanos(d.notifLugaresCercanos());
        p.setNotifNuevasCapsulas(d.notifNuevasCapsulas());
        p.setSeguirUbicacion(d.seguirUbicacion());
        p.setMostrarBloqueados(d.mostrarBloqueados());
        p.setNotifSolicitudes(d.notifSolicitudes());
        p.setNotifPuntosListos(d.notifPuntosListos());
        p.setMostrarInactivos(d.mostrarInactivos());
        p.setTema(d.tema());
        // RN-33: el nivel máximo alcanzado nunca baja, aunque el teléfono mande uno menor
        p.setNivelMaximoAlcanzado(Math.max(p.getNivelMaximoAlcanzado(), d.nivelMaximoAlcanzado()));
        return PreferenciasDto.desde(preferencias.save(p));
    }

    // Para ms-progreso (ranking y comentarios): solo id y nombre público, nunca el correo
    @Transactional(readOnly = true)
    public Map<String, String> nombres(List<String> ids) {
        Map<String, String> resultado = new LinkedHashMap<>();
        usuarios.findAllById(ids).forEach(u -> resultado.put(u.getId(), u.getUsername()));
        return resultado;
    }

    private Usuario buscar(String usuarioId) {
        return usuarios.findById(usuarioId).orElseThrow(() -> new NoEncontrado("La cuenta no existe"));
    }

    // si por algún motivo falta la fila, se crea con los valores por defecto
    private Preferencias filaPreferencias(String usuarioId) {
        buscar(usuarioId);
        return preferencias.findById(usuarioId).orElseGet(() -> preferencias.save(new Preferencias(usuarioId)));
    }
}
