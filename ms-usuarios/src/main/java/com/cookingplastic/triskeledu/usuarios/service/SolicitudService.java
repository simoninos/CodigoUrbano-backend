package com.cookingplastic.triskeledu.usuarios.service;

import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.UsuarioRespuesta;
import com.cookingplastic.triskeledu.usuarios.exception.Errores.NoEncontrado;
import com.cookingplastic.triskeledu.usuarios.exception.Errores.ReglaNegocio;
import com.cookingplastic.triskeledu.usuarios.model.Enums.EstadoSolicitud;
import com.cookingplastic.triskeledu.usuarios.model.Enums.Rol;
import com.cookingplastic.triskeledu.usuarios.model.Usuario;
import com.cookingplastic.triskeledu.usuarios.repository.UsuarioRepository;
import com.cookingplastic.triskeledu.usuarios.security.UsuarioActual;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// ADM-10 y RN-29: solo un administrador ve y responde las solicitudes de creador.
// Aprobar deja la cuenta como CREADOR; rechazar, como CLIENTE. En ambos casos se desbloquea
@Service
public class SolicitudService {

    public static final String YA_RESPONDIDA = "Esta solicitud ya fue respondida";

    private final UsuarioRepository usuarios;
    private final Clock reloj;

    public SolicitudService(UsuarioRepository usuarios, Clock reloj) {
        this.usuarios = usuarios;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public List<UsuarioRespuesta> pendientes(UsuarioActual quien) {
        quien.exigirAdministrador();
        return usuarios.findBySolicitudCreadorOrderBySolicitadoEnAsc(EstadoSolicitud.PENDIENTE).stream()
                .map(UsuarioRespuesta::desde)
                .toList();
    }

    // EXC-09: si ya no está pendiente (otro administrador la respondió), 409 con el mensaje de la app.
    // Si los dos responden a la vez, @Version en Usuario hace fallar al segundo con el mismo mensaje
    @Transactional
    public UsuarioRespuesta responder(String usuarioId, boolean aprobar, UsuarioActual quien) {
        quien.exigirAdministrador();
        Usuario u = usuarios.findById(usuarioId).orElseThrow(() -> new NoEncontrado("La cuenta no existe"));
        if (!u.enRevision()) {
            throw new ReglaNegocio(YA_RESPONDIDA);
        }
        u.setSolicitudCreador(aprobar ? EstadoSolicitud.APROBADA : EstadoSolicitud.RECHAZADA);
        u.setRol(aprobar ? Rol.CREADOR : Rol.CLIENTE);
        u.setSolicitudResueltaEn(reloj.millis());
        u.setSolicitudResueltaPor(quien.id());
        return UsuarioRespuesta.desde(usuarios.saveAndFlush(u));
    }
}
