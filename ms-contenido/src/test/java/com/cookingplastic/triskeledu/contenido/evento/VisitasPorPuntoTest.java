package com.cookingplastic.triskeledu.contenido.evento;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// BKD-09: cada evento de escaneo de Kafka suma una visita al punto
class VisitasPorPuntoTest {

    private final VisitasPorPunto visitas = new VisitasPorPunto();

    @Test
    void cadaEventoSumaUnaVisitaAlPunto() {
        visitas.escaneoAceptado("{\"escaneoId\":\"E1\",\"usuarioId\":\"U1\",\"puntoId\":\"TRISKEL-PI-002\",\"escaneadoEn\":1}");
        visitas.escaneoAceptado("{\"escaneoId\":\"E2\",\"usuarioId\":\"U2\",\"puntoId\":\"TRISKEL-PI-002\",\"escaneadoEn\":2}");
        visitas.escaneoAceptado("{\"escaneoId\":\"E3\",\"usuarioId\":\"U1\",\"puntoId\":\"TRISKEL-PI-001\",\"escaneadoEn\":3}");

        assertThat(visitas.conteo()).containsExactly(
                org.assertj.core.api.Assertions.entry("TRISKEL-PI-001", 1L),
                org.assertj.core.api.Assertions.entry("TRISKEL-PI-002", 2L));
    }

    @Test
    void eventoSinPunto_seIgnora() {
        visitas.escaneoAceptado("{\"escaneoId\":\"E1\"}");
        visitas.escaneoAceptado(null);

        assertThat(visitas.conteo()).isEmpty();
    }
}
