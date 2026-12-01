package com.cookingplastic.triskeledu.progreso.client;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

// Los nombres de usuario son de ms-usuarios. Se piden para el ranking y los comentarios.
// Si ms-usuarios no responde, se sigue sin nombres: el ranking y los comentarios no dependen de ellos (RNF-11)
@Component
public class UsuariosCliente {

    private static final Logger log = LoggerFactory.getLogger(UsuariosCliente.class);

    private final RestClient cliente;

    public UsuariosCliente(ClientePorNombre clientes, @Value("${triskeledu.usuarios.url}") String url) {
        this.cliente = clientes.crear(url);
    }

    public Map<String, String> nombres(Collection<String> ids, String token) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        try {
            Map<String, String> respuesta = cliente.post()
                    .uri("/api/usuarios/nombres")
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("ids", List.copyOf(ids)))
                    .retrieve()
                    .body(new ParameterizedTypeReference<Map<String, String>>() { });
            return respuesta == null ? Map.of() : respuesta;
        } catch (RestClientException | IllegalStateException e) {
            // IllegalStateException: Eureka no tiene ninguna instancia de ese servicio
            log.warn("ms-usuarios no respondió; se sigue sin nombres: {}", e.getMessage());
            return Map.of();
        }
    }
}
