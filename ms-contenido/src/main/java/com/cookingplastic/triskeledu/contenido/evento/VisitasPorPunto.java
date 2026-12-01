package com.cookingplastic.triskeledu.contenido.evento;

import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

// BKD-09: ms-contenido escucha en Kafka los escaneos que acepta ms-progreso y cuenta las visitas de cada punto.
// ms-progreso no llama a ms-contenido para avisar: publica el evento y quien lo necesite lo escucha.
// El conteo es en memoria (desde que se encendió el servicio); la fuente de verdad siguen siendo los escaneos
@Component
public class VisitasPorPunto {

    private static final Logger log = LoggerFactory.getLogger(VisitasPorPunto.class);
    private static final Pattern PUNTO = Pattern.compile("\"puntoId\"\\s*:\\s*\"([^\"]+)\"");

    private final Map<String, AtomicLong> visitas = new ConcurrentHashMap<>();

    // sin KAFKA_HABILITADO=true el listener no se conecta (pruebas, o backend sin broker)
    @KafkaListener(topics = "${triskeledu.kafka.topico-escaneos:codigourbano.escaneos}",
            autoStartup = "${triskeledu.kafka.habilitado:false}")
    public void escaneoAceptado(String evento) {
        Matcher m = PUNTO.matcher(evento == null ? "" : evento);
        if (!m.find()) {
            log.warn("Evento de escaneo sin puntoId: {}", evento);
            return;
        }
        long total = visitas.computeIfAbsent(m.group(1), id -> new AtomicLong()).incrementAndGet();
        log.info("Visita al punto {} (total desde el inicio: {})", m.group(1), total);
    }

    // ordenado por id del punto, para leerlo fácil
    public Map<String, Long> conteo() {
        Map<String, Long> copia = new TreeMap<>();
        visitas.forEach((punto, total) -> copia.put(punto, total.get()));
        return copia;
    }
}
