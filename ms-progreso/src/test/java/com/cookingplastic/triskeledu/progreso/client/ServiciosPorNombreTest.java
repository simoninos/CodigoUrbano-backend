package com.cookingplastic.triskeledu.progreso.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cookingplastic.triskeledu.progreso.exception.Errores.ServicioNoDisponible;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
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
        propiedades.add("spring.cloud.discovery.client.simple.instances.ms-contenido[0].uri", () -> base);
        propiedades.add("spring.cloud.discovery.client.simple.instances.ms-usuarios[0].uri", () -> base);
        propiedades.add("triskeledu.contenido.url", () -> "lb://ms-contenido");
        propiedades.add("triskeledu.usuarios.url", () -> "lb://ms-usuarios");
        responder("/api/puntos/p1", """
                {"id":"p1","nombre":"La Moneda","latitud":-33.4,"longitud":-70.6,"codigoQr":"TRISKEL-PI-001"}""");
        responder("/api/usuarios/nombres", """
                {"u1":"camila_explora"}""");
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
    ContenidoCliente contenido;

    @Autowired
    UsuariosCliente usuarios;

    @Autowired
    ClientePorNombre clientes;

    @Test
    void pideElLugarAMsContenidoPorSuNombre() {
        assertThat(contenido.punto("p1", "token")).get()
                .satisfies(p -> assertThat(p.nombre()).isEqualTo("La Moneda"));
    }

    @Test
    void pideLosNombresAMsUsuariosPorSuNombre() {
        assertThat(usuarios.nombres(List.of("u1"), "token")).containsEntry("u1", "camila_explora");
    }

    @Test
    void sinInstanciasRegistradas_responde503_yLosNombresQuedanVacios() {
        var sinContenido = new ContenidoCliente(clientes, "lb://ms-apagado");
        assertThatThrownBy(() -> sinContenido.punto("p1", "token")).isInstanceOf(ServicioNoDisponible.class);
        assertThat(new UsuariosCliente(clientes, "lb://ms-apagado").nombres(List.of("u1"), "token")).isEmpty();
    }

    @Test
    void conDireccionFija_noUsaElRegistro() {
        String fija = "http://127.0.0.1:" + otro.getAddress().getPort();
        assertThat(new ContenidoCliente(clientes, fija).punto("p1", "token")).isPresent();
    }
}
