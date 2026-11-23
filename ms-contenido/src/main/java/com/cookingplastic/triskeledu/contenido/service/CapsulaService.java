package com.cookingplastic.triskeledu.contenido.service;

import com.cookingplastic.triskeledu.contenido.dto.CapsulaDtos.CapsulaRespuesta;
import com.cookingplastic.triskeledu.contenido.dto.CapsulaDtos.CapsulaSolicitud;
import com.cookingplastic.triskeledu.contenido.exception.Errores.NoEncontrado;
import com.cookingplastic.triskeledu.contenido.exception.Errores.ReglaNegocio;
import com.cookingplastic.triskeledu.contenido.exception.Errores.SinPermiso;
import com.cookingplastic.triskeledu.contenido.model.Capsula;
import com.cookingplastic.triskeledu.contenido.model.Enums.EstadoAdminPunto;
import com.cookingplastic.triskeledu.contenido.model.Enums.EstadoCapsula;
import com.cookingplastic.triskeledu.contenido.model.PuntoInteres;
import com.cookingplastic.triskeledu.contenido.repository.CapsulaRepository;
import com.cookingplastic.triskeledu.contenido.repository.PuntoInteresRepository;
import com.cookingplastic.triskeledu.contenido.security.UsuarioActual;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// CRE-02 a CRE-06: las cápsulas del creador y sus reglas (RN-21, RN-25, RN-26, RN-28)
@Service
public class CapsulaService {

    private final CapsulaRepository capsulas;
    private final PuntoInteresRepository puntos;

    // Inyección por constructor: Spring entrega los repositorios y las pruebas pueden pasar dobles
    public CapsulaService(CapsulaRepository capsulas, PuntoInteresRepository puntos) {
        this.capsulas = capsulas;
        this.puntos = puntos;
    }

    // CRE-04: el creador ve las suyas; el administrador, todas; el cliente, solo las publicadas
    @Transactional(readOnly = true)
    public List<CapsulaRespuesta> listar(UsuarioActual u) {
        List<Capsula> lista;
        if (u.esAdministrador()) {
            lista = capsulas.findAll();
        } else if (u.esCreador()) {
            lista = capsulas.findByCreadorIdOrderByCreadaEnDesc(u.id());
        } else {
            lista = capsulas.findByEstadoOrderByTituloAsc(EstadoCapsula.PUBLICADA);
        }
        return lista.stream().map(this::respuesta).toList();
    }

    @Transactional(readOnly = true)
    public CapsulaRespuesta obtener(String id, UsuarioActual u) {
        Capsula c = buscar(id);
        boolean puedeVerla = u.esAdministrador() || c.getCreadorId().equals(u.id()) || c.getEstado() == EstadoCapsula.PUBLICADA;
        if (!puedeVerla) {
            throw new NoEncontrado("No existe la cápsula " + id);
        }
        return respuesta(c);
    }

    // CRE-02: se guarda como BORRADOR y su dueño es quien la crea
    @Transactional
    public CapsulaRespuesta crear(CapsulaSolicitud s, UsuarioActual u) {
        u.exigirCreador();
        String id = s.id() == null || s.id().isBlank() ? UUID.randomUUID().toString() : s.id();
        if (capsulas.existsById(id)) {
            throw new ReglaNegocio("Ya existe una cápsula con el id " + id);
        }
        Capsula c = new Capsula();
        c.setId(id);
        copiar(s, c);
        c.setEstado(EstadoCapsula.BORRADOR);
        c.setCreadorId(u.id());
        c.setCreadaEn(System.currentTimeMillis());
        return respuesta(capsulas.save(c));
    }

    // CRE-06: solo se edita un borrador propio
    @Transactional
    public CapsulaRespuesta actualizar(String id, CapsulaSolicitud s, UsuarioActual u) {
        Capsula c = propia(id, u);
        if (c.getEstado() != EstadoCapsula.BORRADOR) {
            throw new ReglaNegocio("Solo se puede editar una cápsula en borrador");
        }
        copiar(s, c);
        return respuesta(capsulas.save(c));
    }

    // CRE-05: un borrador pasa a PUBLICADA y queda disponible para asociarla a un punto
    @Transactional
    public CapsulaRespuesta publicar(String id, UsuarioActual u) {
        Capsula c = propia(id, u);
        if (c.getEstado() == EstadoCapsula.PUBLICADA) {
            throw new ReglaNegocio("La cápsula ya está publicada");
        }
        if (!c.tieneEnlace()) {
            throw new ReglaNegocio("Pega un enlace de Google Drive");
        }
        c.setEstado(EstadoCapsula.PUBLICADA);
        c.setPublicadaEn(System.currentTimeMillis());
        return respuesta(capsulas.save(c));
    }

    // CRE-05 y RN-21: no se retira si está en un punto Activo; si está en uno Inactivo, se desasocia
    // y el punto queda Sin cápsula
    @Transactional
    public CapsulaRespuesta retirar(String id, UsuarioActual u) {
        Capsula c = propia(id, u);
        if (c.getEstado() != EstadoCapsula.PUBLICADA) {
            throw new ReglaNegocio("La cápsula no está publicada");
        }
        puntos.findByCapsulaId(id).ifPresent(p -> {
            if (p.estado() == EstadoAdminPunto.ACTIVO) {
                throw new ReglaNegocio("Pide al administrador que lo desactive");
            }
            p.setCapsula(null);
            p.setActivo(false);
            p.setActualizadoEn(System.currentTimeMillis());
            puntos.save(p);
        });
        c.setEstado(EstadoCapsula.BORRADOR);
        c.setPublicadaEn(null);
        return respuesta(capsulas.save(c));
    }

    // CRE-06: solo se elimina un borrador propio (un borrador nunca está asociado a un punto)
    @Transactional
    public void eliminar(String id, UsuarioActual u) {
        Capsula c = propia(id, u);
        if (c.getEstado() != EstadoCapsula.BORRADOR) {
            throw new ReglaNegocio("Retira la publicación antes de eliminar la cápsula");
        }
        capsulas.delete(c);
    }

    // BKD-05 y RN-28: solo el creador dueño la modifica; un administrador no publica ni edita cápsulas
    private Capsula propia(String id, UsuarioActual u) {
        u.exigirCreador();
        Capsula c = buscar(id);
        if (!c.getCreadorId().equals(u.id())) {
            throw new SinPermiso("Esta cápsula es de otro creador");
        }
        return c;
    }

    private Capsula buscar(String id) {
        return capsulas.findById(id).orElseThrow(() -> new NoEncontrado("No existe la cápsula " + id));
    }

    private void copiar(CapsulaSolicitud s, Capsula c) {
        c.setTitulo(s.titulo().trim());
        c.setDescripcion(s.descripcion() == null || s.descripcion().isBlank() ? null : s.descripcion().trim());
        c.setUrlStream(s.urlStream().trim());
        c.setCategoria(s.categoria());
        c.setDuracionSegundos(s.duracionSegundos());
    }

    private CapsulaRespuesta respuesta(Capsula c) {
        String puntoId = puntos.findByCapsulaId(c.getId()).map(PuntoInteres::getId).orElse(null);
        return CapsulaRespuesta.desde(c, puntoId);
    }
}
