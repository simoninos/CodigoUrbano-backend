package com.cookingplastic.triskeledu.progreso.evento;

import com.cookingplastic.triskeledu.progreso.model.ProgresoPunto;
import jakarta.persistence.PostPersist;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

// BKD-09: cada escaneo nuevo que se guarda (ya revalidado por EscaneoService) sale como evento a Kafka.
// Es un listener de JPA (@PostPersist): EscaneoService no cambia. Si Kafka está apagado o no responde, el
// escaneo se guarda igual: el evento es un aviso para otros servicios, no parte del registro
@Component
public class PublicadorEscaneos {

    private static final Logger log = LoggerFactory.getLogger(PublicadorEscaneos.class);

    private final ObjectProvider<KafkaTemplate<String, String>> kafka;
    private final boolean habilitado;
    private final String topico;

    public PublicadorEscaneos(ObjectProvider<KafkaTemplate<String, String>> kafka,
                              @Value("${triskeledu.kafka.habilitado:false}") boolean habilitado,
                              @Value("${triskeledu.kafka.topico-escaneos:codigourbano.escaneos}") String topico) {
        this.kafka = kafka;
        this.habilitado = habilitado;
        this.topico = topico;
    }

    @PostPersist
    public void escaneoGuardado(ProgresoPunto fila) {
        publicar(fila.getId(), fila.getUsuarioId(), fila.getPuntoId(), fila.getEscaneadoEn());
    }

    // la llave es el punto: los eventos de un mismo lugar quedan en orden en la misma partición
    void publicar(String escaneoId, String usuarioId, String puntoId, long escaneadoEn) {
        KafkaTemplate<String, String> plantilla = kafka.getIfAvailable();
        if (!habilitado || plantilla == null) {
            return;
        }
        try {
            plantilla.send(topico, puntoId, json(escaneoId, usuarioId, puntoId, escaneadoEn));
        } catch (RuntimeException e) {
            log.warn("No se pudo publicar el escaneo {} en Kafka: {}", escaneoId, e.getMessage());
        }
    }

    static String json(String escaneoId, String usuarioId, String puntoId, long escaneadoEn) {
        return "{\"escaneoId\":\"" + limpio(escaneoId) + "\",\"usuarioId\":\"" + limpio(usuarioId)
                + "\",\"puntoId\":\"" + limpio(puntoId) + "\",\"escaneadoEn\":" + escaneadoEn + "}";
    }

    // los id no traen comillas ni barras, pero así el JSON nunca queda roto
    private static String limpio(String texto) {
        return texto == null ? "" : texto.replace("\\", "").replace("\"", "");
    }
}
