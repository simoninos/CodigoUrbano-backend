package com.cookingplastic.triskeledu.progreso.client;

import com.cookingplastic.triskeledu.progreso.exception.Errores.ServicioNoDisponible;
import java.time.Duration;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

// ESC-02: para revalidar un escaneo hace falta la ubicación del punto, que es de ms-contenido.
// Cada servicio es dueño de sus tablas: se pide por HTTP con el mismo token del usuario
@Component
public class ContenidoCliente {

    // Solo los campos que se usan de la respuesta de GET /api/puntos/{id}. codigoQr (SEG-03): el código del lugar,
    // con o sin firma según el rol de quien pregunta; se compara sin la firma
    public record UbicacionPunto(String id, String nombre, double latitud, double longitud, String codigoQr) {
        public UbicacionPunto(String id, String nombre, double latitud, double longitud) {
            this(id, nombre, latitud, longitud, null);
        }
    }

    private final RestClient cliente;

    public ContenidoCliente(@Value("${triskeledu.contenido.url}") String url) {
        // EXC-06: si ms-contenido no responde en 10 s, se corta
        var fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(10));
        fabrica.setReadTimeout(Duration.ofSeconds(10));
        this.cliente = RestClient.builder().baseUrl(url).requestFactory(fabrica).build();
    }

    // vacío si el punto no existe o el usuario no lo puede ver (RN-15); 503 si ms-contenido está caído
    public Optional<UbicacionPunto> punto(String puntoId, String token) {
        try {
            return Optional.ofNullable(cliente.get()
                    .uri("/api/puntos/{id}", puntoId)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .body(UbicacionPunto.class));
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND) {
                return Optional.empty();
            }
            throw new ServicioNoDisponible("No se pudo consultar el lugar en ms-contenido");
        } catch (RestClientException e) {
            throw new ServicioNoDisponible("ms-contenido no responde: intenta más tarde");
        }
    }
}
