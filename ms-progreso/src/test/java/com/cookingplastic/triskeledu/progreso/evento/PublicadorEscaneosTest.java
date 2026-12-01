package com.cookingplastic.triskeledu.progreso.evento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.cookingplastic.triskeledu.progreso.model.ProgresoPunto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.kafka.core.KafkaTemplate;

// BKD-09: el escaneo nuevo sale a Kafka con el punto como llave; sin Kafka no pasa nada
class PublicadorEscaneosTest {

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);

    @SuppressWarnings("unchecked")
    private PublicadorEscaneos publicador(boolean habilitado, KafkaTemplate<String, String> plantilla) {
        ObjectProvider<KafkaTemplate<String, String>> proveedor = mock(ObjectProvider.class);
        when(proveedor.getIfAvailable()).thenReturn(plantilla);
        return new PublicadorEscaneos(proveedor, habilitado, "codigourbano.escaneos");
    }

    private ProgresoPunto fila() {
        ProgresoPunto fila = new ProgresoPunto();
        fila.setId("ESC-1");
        fila.setUsuarioId("U-7");
        fila.setPuntoId("TRISKEL-PI-001");
        fila.setEscaneadoEn(1_700_000_000_000L);
        return fila;
    }

    @Test
    void habilitado_publicaElEscaneoEnElTopico_conElPuntoComoLlave() {
        publicador(true, kafka).escaneoGuardado(fila());

        verify(kafka).send("codigourbano.escaneos", "TRISKEL-PI-001",
                "{\"escaneoId\":\"ESC-1\",\"usuarioId\":\"U-7\",\"puntoId\":\"TRISKEL-PI-001\",\"escaneadoEn\":1700000000000}");
    }

    @Test
    void deshabilitado_noPublica() {
        publicador(false, kafka).escaneoGuardado(fila());

        verify(kafka, never()).send(anyString(), anyString(), anyString());
    }

    @Test
    void sinKafkaConfigurado_noFalla() {
        assertThatNoException().isThrownBy(() -> publicador(true, null).escaneoGuardado(fila()));
    }

    @Test
    void siKafkaNoResponde_elEscaneoNoFalla() {
        when(kafka.send(anyString(), anyString(), anyString())).thenThrow(new IllegalStateException("sin broker"));

        assertThatNoException().isThrownBy(() -> publicador(true, kafka).escaneoGuardado(fila()));
    }

    @Test
    void json_sinComillasQueRompan() {
        assertThat(PublicadorEscaneos.json("a\"b", null, "P\\1", 5))
                .isEqualTo("{\"escaneoId\":\"ab\",\"usuarioId\":\"\",\"puntoId\":\"P1\",\"escaneadoEn\":5}");
    }
}
