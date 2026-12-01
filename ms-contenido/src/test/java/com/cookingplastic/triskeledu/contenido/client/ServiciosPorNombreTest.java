package com.cookingplastic.triskeledu.contenido.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cookingplastic.triskeledu.contenido.exception.Errores.ServicioNoDisponible;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

// BKD-08: un microservicio llama a otro por su nombre. El registro se reemplaza por una lista fija
// (spring.cloud.discovery.client.simple), así se prueba el balanceador de verdad sin encender Eureka
@SpringBootTest
class ServiciosPorNombreTest {

    private static HttpServer otro;

    @DynamicPropertySource
    static void registro(DynamicPropertyRegistry propiedades) throws IOException {
        otro = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        otro.start();
        String base = "http://127.0.0.1:" + otro.getAddress().getPort();
        propiedades.add("spring.cloud.discovery.client.simple.instances.ms-progreso[0].uri", () -> base);
        propiedades.add("triskeledu.progreso.url", () -> "lb://ms-progreso");
        responder("/api/escaneos/existe", """
                {"existe":true}""");
    }

    private static void responder(String ruta, String json) {
        otro.createContext(ruta, pedido -> {
            byte[] cuerpo = json.getBytes(StandardCharsets.UTF_8);
            pedido.getResponseHeaders().add("Content-Type", "application/json");
            pedido.sendResponseHeaders(200, cuerpo.length);
            pedido.getResponseBody().write(cuerpo);
            pedido.close();
        });
    }

    @AfterAll
    static void apagar() {
        otro.stop(0);
    }

    @Autowired
    ProgresoCliente progreso;

    @Autowired
    ClientePorNombre clientes;

    @Test
    void preguntaAMsProgresoPorSuNombre() {
        assertThat(progreso.tieneEscaneos("p1", "token")).isTrue();
    }

    @Test
    void sinInstanciasRegistradas_responde503() {
        var apagado = new ProgresoCliente(clientes, "lb://ms-apagado");
        assertThatThrownBy(() -> apagado.tieneEscaneos("p1", "token")).isInstanceOf(ServicioNoDisponible.class);
    }
}
