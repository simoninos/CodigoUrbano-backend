package com.cookingplastic.triskeledu.contenido.config;

import com.cookingplastic.triskeledu.contenido.model.Capsula;
import com.cookingplastic.triskeledu.contenido.model.Enums.CategoriaCapsula;
import com.cookingplastic.triskeledu.contenido.model.Enums.EstadoCapsula;
import com.cookingplastic.triskeledu.contenido.model.Enums.TipoPuntoInteres;
import com.cookingplastic.triskeledu.contenido.model.PuntoInteres;
import com.cookingplastic.triskeledu.contenido.repository.CapsulaRepository;
import com.cookingplastic.triskeledu.contenido.repository.PuntoInteresRepository;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

// La primera vez (base vacía) carga los mismos puntos y cápsulas que DatosPrueba.kt de la app,
// con los mismos UUID: así lo que el teléfono ya tiene en Room calza con lo del servidor
@Component
@ConditionalOnProperty(name = "triskeledu.carga-inicial", havingValue = "true")
public class CargaInicial implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CargaInicial.class);

    record Datos(List<CapsulaJson> capsulas, List<PuntoJson> puntos) {
    }

    record CapsulaJson(String id, String titulo, String descripcion, String urlStream, CategoriaCapsula categoria,
                       int duracionSegundos, EstadoCapsula estado, String creadorId, long creadaEn, Long publicadaEn) {
    }

    record PuntoJson(String id, String nombre, String descripcion, TipoPuntoInteres tipo, double latitud,
                     double longitud, double altitud, String imagenUri, String descubreMasUrl, String codigoQr,
                     String capsulaId, boolean activo, long actualizadoEn) {
    }

    private final CapsulaRepository capsulas;
    private final PuntoInteresRepository puntos;
    private final ObjectMapper json;

    public CargaInicial(CapsulaRepository capsulas, PuntoInteresRepository puntos, ObjectMapper json) {
        this.capsulas = capsulas;
        this.puntos = puntos;
        this.json = json;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws IOException {
        if (puntos.count() > 0 || capsulas.count() > 0) {
            return;
        }
        Datos datos;
        try (InputStream entrada = new ClassPathResource("datos-iniciales.json").getInputStream()) {
            datos = json.readValue(entrada, Datos.class);
        }
        Map<String, Capsula> porId = new java.util.HashMap<>();
        for (CapsulaJson c : datos.capsulas()) {
            Capsula capsula = new Capsula();
            capsula.setId(c.id());
            capsula.setTitulo(c.titulo());
            capsula.setDescripcion(c.descripcion());
            capsula.setUrlStream(c.urlStream());
            capsula.setCategoria(c.categoria());
            capsula.setDuracionSegundos(c.duracionSegundos());
            capsula.setEstado(c.estado());
            capsula.setCreadorId(c.creadorId());
            capsula.setCreadaEn(c.creadaEn());
            capsula.setPublicadaEn(c.publicadaEn());
            capsula.setDePrueba(true);
            porId.put(c.id(), capsulas.save(capsula));
        }
        for (PuntoJson p : datos.puntos()) {
            PuntoInteres punto = new PuntoInteres();
            punto.setId(p.id());
            punto.setNombre(p.nombre());
            punto.setDescripcion(p.descripcion());
            punto.setTipo(p.tipo());
            punto.setLatitud(p.latitud());
            punto.setLongitud(p.longitud());
            punto.setAltitud(p.altitud());
            punto.setImagenUri(p.imagenUri());
            punto.setDescubreMasUrl(p.descubreMasUrl());
            punto.setCodigoQr(p.codigoQr());
            punto.setCapsula(p.capsulaId() == null ? null : porId.get(p.capsulaId()));
            punto.setActivo(p.activo());
            punto.setActualizadoEn(p.actualizadoEn());
            puntos.save(punto);
        }
        log.info("Carga inicial: {} cápsulas y {} puntos", datos.capsulas().size(), datos.puntos().size());
    }
}
