package com.cookingplastic.triskeledu.progreso.service;

import com.cookingplastic.triskeledu.progreso.client.ContenidoCliente;
import com.cookingplastic.triskeledu.progreso.client.UsuariosCliente;
import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.ComentarioEnvio;
import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.ComentarioRespuesta;
import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.RespuestaRegistro;
import com.cookingplastic.triskeledu.progreso.exception.Errores.NoEncontrado;
import com.cookingplastic.triskeledu.progreso.exception.Errores.SinPermiso;
import com.cookingplastic.triskeledu.progreso.model.Comentario;
import com.cookingplastic.triskeledu.progreso.model.Enums.MotivoRechazo;
import com.cookingplastic.triskeledu.progreso.repository.ComentarioRepository;
import com.cookingplastic.triskeledu.progreso.security.UsuarioActual;
import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// ACT-04, RN-17 y BKD-06: comentarios de los lugares, también los escritos sin conexión
@Service
public class ComentarioService {

    private final ComentarioRepository comentarios;
    private final ContenidoCliente contenido;
    private final UsuariosCliente usuarios;
    private final Clock reloj;

    public ComentarioService(ComentarioRepository comentarios, ContenidoCliente contenido, UsuariosCliente usuarios, Clock reloj) {
        this.comentarios = comentarios;
        this.contenido = contenido;
        this.usuarios = usuarios;
        this.reloj = reloj;
    }

    // Mismas revisiones de ReglaSincronizacion.revisarComentarios: texto válido (RN-18) y lugar existente.
    // Reenviar el mismo comentario no lo duplica: se responde aceptado
    @Transactional
    public List<RespuestaRegistro> sincronizar(List<ComentarioEnvio> envios, UsuarioActual quien, String token) {
        Map<String, Boolean> lugarExiste = new HashMap<>();
        return envios.stream().map(e -> {
            Optional<Comentario> existente = comentarios.findById(e.id());
            if (existente.isPresent()) {
                return existente.get().getUsuarioId().equals(quien.id())
                        ? RespuestaRegistro.aceptado(e.id())
                        : RespuestaRegistro.rechazado(e.id(), MotivoRechazo.DUPLICADO);
            }
            if (!Comentario.textoValido(e.texto())) {
                return RespuestaRegistro.rechazado(e.id(), MotivoRechazo.TEXTO_INVALIDO);
            }
            boolean existe = lugarExiste.computeIfAbsent(e.puntoId(), id -> contenido.punto(id, token).isPresent());
            if (!existe) {
                return RespuestaRegistro.rechazado(e.id(), MotivoRechazo.LUGAR_DESCONOCIDO);
            }
            Comentario c = new Comentario();
            c.setId(e.id());
            c.setUsuarioId(quien.id());
            c.setPuntoId(e.puntoId());
            c.setTexto(e.texto().trim());
            c.setCreadoEn(Math.min(e.creadoEn(), reloj.millis()));
            comentarios.save(c);
            return RespuestaRegistro.aceptado(e.id());
        }).toList();
    }

    // D-16: los comentarios del lugar, del más nuevo al más antiguo, con el nombre de quien escribió
    @Transactional(readOnly = true)
    public List<ComentarioRespuesta> dePunto(String puntoId, String token) {
        List<Comentario> lista = comentarios.findByPuntoIdOrderByCreadoEnDesc(puntoId);
        Set<String> ids = lista.stream().map(Comentario::getUsuarioId).collect(Collectors.toSet());
        Map<String, String> nombres = usuarios.nombres(ids, token);
        return lista.stream().map(c -> ComentarioRespuesta.desde(c, nombres.get(c.getUsuarioId()))).toList();
    }

    // Lo borra quien lo escribió o un administrador (moderación); los demás reciben 403 (BKD-05)
    @Transactional
    public void eliminar(String id, UsuarioActual quien) {
        Comentario c = comentarios.findById(id).orElseThrow(() -> new NoEncontrado("El comentario no existe"));
        if (!c.getUsuarioId().equals(quien.id()) && !quien.esAdministrador()) {
            throw new SinPermiso("Solo puedes eliminar tus comentarios");
        }
        comentarios.delete(c);
    }
}
