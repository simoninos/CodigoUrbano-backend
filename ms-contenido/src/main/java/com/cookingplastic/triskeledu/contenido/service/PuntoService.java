package com.cookingplastic.triskeledu.contenido.service;

import com.cookingplastic.triskeledu.contenido.client.ProgresoCliente;
import com.cookingplastic.triskeledu.contenido.dto.PuntoDtos.PuntoRespuesta;
import com.cookingplastic.triskeledu.contenido.dto.PuntoDtos.PuntoSolicitud;
import com.cookingplastic.triskeledu.contenido.exception.Errores.NoEncontrado;
import com.cookingplastic.triskeledu.contenido.exception.Errores.ReglaNegocio;
import com.cookingplastic.triskeledu.contenido.exception.Errores.SinPermiso;
import com.cookingplastic.triskeledu.contenido.model.Capsula;
import com.cookingplastic.triskeledu.contenido.model.Enums.EstadoAdminPunto;
import com.cookingplastic.triskeledu.contenido.model.Enums.EstadoCapsula;
import com.cookingplastic.triskeledu.contenido.model.PuntoInteres;
import com.cookingplastic.triskeledu.contenido.repository.CapsulaRepository;
import com.cookingplastic.triskeledu.contenido.repository.PuntoInteresRepository;
import com.cookingplastic.triskeledu.contenido.security.FirmaQr;
import com.cookingplastic.triskeledu.contenido.security.UsuarioActual;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

// LUG-05 y ADM-02 a ADM-09: los puntos de interés y sus reglas (RN-14, RN-15, RN-20, RN-22, RN-27, RN-28, RN-30)
@Service
public class PuntoService {

    private static final Pattern PATRON_QR = Pattern.compile("^TRISKEL-PI-(\\d+)$");

    private final PuntoInteresRepository puntos;
    private final CapsulaRepository capsulas;
    private final ProgresoCliente progreso;
    private final FirmaQr firmaQr;
    private final ImagenService imagenes;

    public PuntoService(PuntoInteresRepository puntos, CapsulaRepository capsulas, ProgresoCliente progreso,
                        FirmaQr firmaQr, ImagenService imagenes) {
        this.puntos = puntos;
        this.capsulas = capsulas;
        this.progreso = progreso;
        this.firmaQr = firmaQr;
        this.imagenes = imagenes;
    }

    // ADM-03: la imagen anterior se borra solo si el cambio quedó guardado en la base; si la transacción
    // falla, el punto sigue apuntando a su imagen y el archivo no se toca
    private void borrarImagenAlConfirmar(String ruta) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    imagenes.borrar(ruta);
                }
            });
        } else {
            imagenes.borrar(ruta);
        }
    }

    // SEG-03: el QR firmado (el que se imprime) solo lo reciben el administrador y el creador dueño de la cápsula
    // del lugar. El explorador recibe solo el código: si recibiera la firma, podría escanear sin ir al lugar
    private PuntoRespuesta respuesta(PuntoInteres p, UsuarioActual u) {
        boolean dueno = u.esCreador() && p.getCapsula() != null && u.id().equals(p.getCapsula().getCreadorId());
        String codigo = p.getCodigoQr() == null ? null : (u.esAdministrador() || dueno ? firmaQr.firmar(p.getCodigoQr()) : p.getCodigoQr());
        return PuntoRespuesta.desde(p, codigo);
    }

    // RN-15: el cliente ve los Activos; el creador, además los Sin cápsula; el administrador, todos
    @Transactional(readOnly = true)
    public List<PuntoRespuesta> listar(UsuarioActual u) {
        return puntos.findAllByOrderByNombreAsc().stream()
                .filter(p -> puedeVer(p, u))
                .map(p -> respuesta(p, u))
                .toList();
    }

    @Transactional(readOnly = true)
    public PuntoRespuesta obtener(String id, UsuarioActual u) {
        return respuesta(visible(buscar(id), u), u);
    }

    // ESC-01: el QR solo trae el código del punto (RN-11), con su firma desde la EP4 (SEG-03)
    @Transactional(readOnly = true)
    public PuntoRespuesta porCodigoQr(String codigo, UsuarioActual u) {
        PuntoInteres p = puntos.findByCodigoQr(FirmaQr.sinFirma(codigo))
                .orElseThrow(() -> new NoEncontrado("Este código no es de Aprendo IA"));
        return respuesta(visible(p, u), u);
    }

    // ADM-02: un punto nuevo nace Inactivo, o Sin cápsula si no trae una publicada (RN-22). El QR se genera al guardar
    @Transactional
    public PuntoRespuesta crear(PuntoSolicitud s, UsuarioActual u) {
        u.exigirAdministrador();
        String id = s.id() == null || s.id().isBlank() ? UUID.randomUUID().toString() : s.id();
        if (puntos.existsById(id)) {
            throw new ReglaNegocio("Ya existe un punto con el id " + id);
        }
        PuntoInteres p = new PuntoInteres();
        p.setId(id);
        copiar(s, p);
        p.setCodigoQr(codigoQrPara(s.codigoQr(), null));
        p.setCapsula(capsulaParaAsociar(s.capsulaId(), id));
        p.setActivo(false);
        p.setActualizadoEn(System.currentTimeMillis());
        return respuesta(puntos.save(p), u);
    }

    // ADM-05: editar un punto. Si se queda sin cápsula publicada, deja de estar activo (RN-22)
    @Transactional
    public PuntoRespuesta actualizar(String id, PuntoSolicitud s, UsuarioActual u) {
        u.exigirAdministrador();
        PuntoInteres p = buscar(id);
        String imagenAnterior = p.getImagenUri();
        copiar(s, p);
        p.setCodigoQr(codigoQrPara(s.codigoQr(), p));
        p.setCapsula(capsulaParaAsociar(s.capsulaId(), id));
        if (p.estado() == EstadoAdminPunto.SIN_CAPSULA) {
            p.setActivo(false);
        }
        p.setActualizadoEn(System.currentTimeMillis());
        PuntoRespuesta guardado = respuesta(puntos.save(p), u);
        if (!Objects.equals(imagenAnterior, p.getImagenUri())) {
            borrarImagenAlConfirmar(imagenAnterior);
        }
        return guardado;
    }

    // ADM-09 y RN-14: solo se activa un punto completo; desactivar no borra el progreso de nadie
    @Transactional
    public PuntoRespuesta cambiarActivo(String id, boolean activo, UsuarioActual u) {
        u.exigirAdministrador();
        PuntoInteres p = buscar(id);
        if (activo) {
            List<String> faltan = datosFaltantes(p);
            if (!faltan.isEmpty()) {
                throw new ReglaNegocio("Para activarlo falta: " + String.join(", ", faltan));
            }
        }
        p.setActivo(activo);
        p.setActualizadoEn(System.currentTimeMillis());
        return respuesta(puntos.save(p), u);
    }

    // CRE-08 y ADM-07: asociar una cápsula. El creador solo usa las suyas y solo en puntos Sin cápsula (RN-28);
    // el punto queda Inactivo hasta que un administrador lo active (RN-14)
    @Transactional
    public PuntoRespuesta asociarCapsula(String puntoId, String capsulaId, UsuarioActual u) {
        if (!u.esAdministrador() && !u.esCreador()) {
            throw new SinPermiso("Solo un creador o un administrador puede asociar cápsulas");
        }
        PuntoInteres p = buscar(puntoId);
        Capsula c = capsulas.findById(capsulaId).orElseThrow(() -> new NoEncontrado("No existe la cápsula " + capsulaId));
        if (u.esCreador()) {
            if (!c.getCreadorId().equals(u.id())) {
                throw new SinPermiso("Solo puedes asociar tus propias cápsulas");
            }
            if (p.estado() != EstadoAdminPunto.SIN_CAPSULA) {
                throw new ReglaNegocio("Este punto ya tiene una cápsula");
            }
        }
        p.setCapsula(capsulaParaAsociar(capsulaId, puntoId));
        p.setActivo(false);
        p.setActualizadoEn(System.currentTimeMillis());
        return respuesta(puntos.save(p), u);
    }

    // ADM-06 y RN-30: solo se elimina si nadie lo ha escaneado. Su cápsula queda libre para otro punto
    @Transactional
    public void eliminar(String id, UsuarioActual u, String token) {
        u.exigirAdministrador();
        PuntoInteres p = buscar(id);
        if (progreso.tieneEscaneos(id, token)) {
            throw new ReglaNegocio("Ya hay usuarios con progreso aquí: desactívalo en vez de eliminarlo");
        }
        puntos.delete(p);
        borrarImagenAlConfirmar(p.getImagenUri());
    }

    // RN-14: lo que le falta a un punto para activarse, en el mismo orden que la app (datosFaltantes)
    List<String> datosFaltantes(PuntoInteres p) {
        List<String> faltan = new ArrayList<>();
        if (p.getNombre() == null || p.getNombre().isBlank()) faltan.add("nombre");
        if (p.getImagenUri() == null || p.getImagenUri().isBlank()) faltan.add("imagen");
        if (p.getCapsula() == null || !p.getCapsula().sirveParaActivar()) faltan.add("cápsula");
        if (p.getCodigoQr() == null || p.getCodigoQr().isBlank()) faltan.add("QR");
        return faltan;
    }

    // RN-20 y RN-21: solo una cápsula PUBLICADA que no esté en otro punto. null = Sin cápsula
    private Capsula capsulaParaAsociar(String capsulaId, String puntoId) {
        if (capsulaId == null || capsulaId.isBlank()) {
            return null;
        }
        Capsula c = capsulas.findById(capsulaId).orElseThrow(() -> new NoEncontrado("No existe la cápsula " + capsulaId));
        if (c.getEstado() != EstadoCapsula.PUBLICADA) {
            throw new ReglaNegocio("Es un borrador: publícala primero");
        }
        puntos.findByCapsulaId(capsulaId)
                .filter(otro -> !otro.getId().equals(puntoId))
                .ifPresent(otro -> {
                    throw new ReglaNegocio("Ya está asociada a " + otro.getNombre());
                });
        return c;
    }

    // ADM-08: respeta el código pedido si está libre; si no viene, conserva el actual o genera el siguiente
    private String codigoQrPara(String conFirma, PuntoInteres actual) {
        // la app reenvía el código firmado que recibió; en la base se guarda sin la firma (SEG-03)
        String pedido = FirmaQr.sinFirma(conFirma);
        if (pedido == null || pedido.isBlank()) {
            return actual != null ? actual.getCodigoQr() : siguienteCodigoQr();
        }
        boolean esElMismo = actual != null && pedido.equals(actual.getCodigoQr());
        if (!esElMismo && puntos.existsByCodigoQr(pedido)) {
            throw new ReglaNegocio("El código QR " + pedido + " ya está en uso");
        }
        return pedido;
    }

    String siguienteCodigoQr() {
        int mayor = 0;
        for (String codigo : puntos.codigosQr()) {
            Matcher m = PATRON_QR.matcher(codigo);
            if (m.matches()) {
                mayor = Math.max(mayor, Integer.parseInt(m.group(1)));
            }
        }
        return String.format("TRISKEL-PI-%03d", mayor + 1);
    }

    private boolean puedeVer(PuntoInteres p, UsuarioActual u) {
        EstadoAdminPunto estado = p.estado();
        if (u.esAdministrador()) return true;
        if (u.esCreador()) return estado == EstadoAdminPunto.ACTIVO || estado == EstadoAdminPunto.SIN_CAPSULA;
        return estado == EstadoAdminPunto.ACTIVO;
    }

    // RN-15: un punto que el rol no puede ver responde como si no existiera
    private PuntoInteres visible(PuntoInteres p, UsuarioActual u) {
        if (!puedeVer(p, u)) {
            throw new NoEncontrado("Este lugar no está disponible");
        }
        return p;
    }

    private PuntoInteres buscar(String id) {
        return puntos.findById(id).orElseThrow(() -> new NoEncontrado("No existe el punto " + id));
    }

    private void copiar(PuntoSolicitud s, PuntoInteres p) {
        p.setNombre(s.nombre().trim());
        p.setDescripcion(s.descripcion() == null || s.descripcion().isBlank() ? null : s.descripcion().trim());
        p.setTipo(s.tipo());
        p.setLatitud(s.latitud());
        p.setLongitud(s.longitud());
        p.setAltitud(s.altitud());
        p.setImagenUri(s.imagenUri().trim());
        p.setDescubreMasUrl(s.descubreMasUrl() == null || s.descubreMasUrl().isBlank() ? null : s.descubreMasUrl().trim());
    }
}
