package com.cookingplastic.triskeledu.progreso.config;

import com.cookingplastic.triskeledu.progreso.model.Comentario;
import com.cookingplastic.triskeledu.progreso.model.ProgresoPunto;
import com.cookingplastic.triskeledu.progreso.repository.ComentarioRepository;
import com.cookingplastic.triskeledu.progreso.repository.ProgresoRepository;
import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.ObjectMapper;

// La primera vez (base vacía) carga el progreso ya confirmado y los comentarios de DatosPrueba.kt,
// con los mismos UUID de usuarios y puntos que ms-usuarios y ms-contenido
@Configuration
public class CargaInicial {

    private static final Logger log = LoggerFactory.getLogger(CargaInicial.class);

    record Datos(List<FilaJson> progreso, List<ComentarioJson> comentarios) {
    }

    record FilaJson(String id, String usuarioId, String puntoId, long escaneadoEn, double latitud, double longitud,
                    double altitud, Long capsulaVistaEn, Long selfieEn) {
    }

    record ComentarioJson(String id, String usuarioId, String puntoId, String texto, long creadoEn) {
    }

    // El reloj se inyecta para poder fijar la fecha en las pruebas (ranking del mes)
    @Bean
    Clock reloj() {
        return Clock.systemUTC();
    }

    @Bean
    @ConditionalOnProperty(name = "triskeledu.carga-inicial", havingValue = "true")
    ApplicationRunner cargarProgreso(ProgresoRepository progreso, ComentarioRepository comentarios, ObjectMapper json) {
        return args -> {
            if (progreso.count() > 0 || comentarios.count() > 0) {
                return;
            }
            Datos datos;
            try (InputStream entrada = new ClassPathResource("progreso-inicial.json").getInputStream()) {
                datos = json.readValue(entrada, Datos.class);
            } catch (IOException e) {
                throw new IllegalStateException("No se pudo leer progreso-inicial.json", e);
            }
            for (FilaJson f : datos.progreso()) {
                ProgresoPunto p = new ProgresoPunto();
                p.setId(f.id());
                p.setUsuarioId(f.usuarioId());
                p.setPuntoId(f.puntoId());
                p.setEscaneadoEn(f.escaneadoEn());
                p.setEscaneoLatitud(f.latitud());
                p.setEscaneoLongitud(f.longitud());
                p.setEscaneoAltitud(f.altitud());
                // los puntos se calculan igual que al sincronizar: 10 + 50 + 20
                p.marcarCapsulaVista(f.capsulaVistaEn());
                p.marcarSelfie(f.selfieEn(), null);
                progreso.save(p);
            }
            for (ComentarioJson j : datos.comentarios()) {
                Comentario c = new Comentario();
                c.setId(j.id());
                c.setUsuarioId(j.usuarioId());
                c.setPuntoId(j.puntoId());
                c.setTexto(j.texto());
                c.setCreadoEn(j.creadoEn());
                comentarios.save(c);
            }
            log.info("Carga inicial: {} filas de progreso y {} comentarios", datos.progreso().size(), datos.comentarios().size());
        };
    }
}
