package com.cookingplastic.triskeledu.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

// BKD-08: el gateway reconoce los servicios por su nombre en el registro y responde /api/descubrimiento.
// En vez de Eureka se usa el registro "simple" de Spring Cloud (la misma interfaz DiscoveryClient):
// ms-usuarios apunta a un servidor HTTP de mentira y la ruta lb://ms-usuarios tiene que llegar a él
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DescubrimientoYRutasTest {

    static final HttpServer MS_USUARIOS = iniciarMsUsuarios();

    @LocalServerPort
    int puerto;

    static HttpServer iniciarMsUsuarios() {
        try {
            HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            servidor.createContext("/api/usuarios/yo", intercambio -> {
                byte[] cuerpo = "{\"alias\":\"explorador_demo\"}".getBytes(StandardCharsets.UTF_8);
                intercambio.getResponseHeaders().add("Content-Type", "application/json");
                intercambio.sendResponseHeaders(200, cuerpo.length);
                intercambio.getResponseBody().write(cuerpo);
                intercambio.close();
            });
            servidor.start();
            return servidor;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void registro(DynamicPropertyRegistry propiedades) {
        propiedades.add("eureka.client.enabled", () -> "false");
        propiedades.add("spring.cloud.discovery.client.simple.instances.ms-usuarios[0].uri",
                () -> "http://127.0.0.1:" + MS_USUARIOS.getAddress().getPort());
        propiedades.add("spring.cloud.discovery.client.simple.instances.ms-contenido[0].uri", () -> "http://127.0.0.1:1");
    }

    @AfterAll
    static void apagar() {
        MS_USUARIOS.stop(0);
    }

    private RestClient cliente() {
        return RestClient.create("http://localhost:" + puerto);
    }

    @Test
    void descubrimiento_seIdentifica_yListaLosServiciosRegistrados() {
        String respuesta = cliente().get().uri("/api/descubrimiento").retrieve().body(String.class);

        assertThat(respuesta).contains("\"servicio\":\"codigourbano-gateway\"");
        assertThat(respuesta).contains("ms-usuarios").contains("ms-contenido");
        assertThat(respuesta).contains("\"registro\":\"eureka\"");
    }

    @Test
    void rutaLbMsUsuarios_llegaALaInstanciaRegistrada() {
        String respuesta = cliente().get().uri("/api/usuarios/yo").retrieve().body(String.class);

        assertThat(respuesta).contains("explorador_demo");
    }

    @Test
    void salud_up() {
        assertThat(cliente().get().uri("/actuator/health").retrieve().body(String.class)).contains("UP");
    }
}
