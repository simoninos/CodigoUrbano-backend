package com.cookingplastic.triskeledu.contenido.client;

import com.cookingplastic.triskeledu.contenido.exception.Errores.ServicioNoDisponible;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

// RN-30: antes de eliminar un punto se le pregunta a ms-progreso si alguien ya lo escaneó.
// Cada uno es dueño de sus datos y no lee la base del otro.
@Component
public class ProgresoCliente {

    // Contrato con ms-progreso: GET /api/escaneos/existe?puntoId=... -> {"existe": true|false}
    record RespuestaExiste(boolean existe) {
    }

    private final RestClient cliente;

    public ProgresoCliente(ClientePorNombre clientes, @Value("${triskeledu.progreso.url}") String url) {
        this.cliente = clientes.crear(url);
    }

    // Reenvía el token de quien hizo la petición, para que ms-progreso también lo verifique
    public boolean tieneEscaneos(String puntoId, String token) {
        try {
            RespuestaExiste r = cliente.get()
                    .uri(u -> u.path("/api/escaneos/existe").queryParam("puntoId", puntoId).build())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .retrieve()
                    .body(RespuestaExiste.class);
            return r != null && r.existe();
        } catch (RestClientException | IllegalStateException e) {
            // IllegalStateException: Eureka no tiene ninguna instancia de ese servicio
            // EXC-06: si ms-progreso no responde no se elimina nada; es más seguro que borrar a ciegas
            throw new ServicioNoDisponible("No se pudo comprobar si el punto tiene progreso; intenta más tarde");
        }
    }
}
