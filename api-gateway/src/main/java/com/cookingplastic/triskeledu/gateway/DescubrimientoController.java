package com.cookingplastic.triskeledu.gateway;

import java.util.List;
import java.util.Map;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

// BKD-08: la app busca el gateway en la red del celular sin que nadie escriba la IP (DetectorServidor) y lo
// reconoce por esta respuesta. Además informa qué microservicios tiene Eureka registrados en este momento
@RestController
public class DescubrimientoController {

    // la app compara este nombre: así no confunde el gateway con otro equipo que tenga el puerto abierto
    public static final String NOMBRE = "codigourbano-gateway";

    private final DiscoveryClient registro;

    public DescubrimientoController(DiscoveryClient registro) {
        this.registro = registro;
    }

    @GetMapping("/api/descubrimiento")
    public Map<String, Object> descubrimiento() {
        List<String> servicios = registro.getServices().stream()
                .filter(nombre -> !nombre.equalsIgnoreCase("api-gateway"))
                .map(String::toLowerCase)
                .sorted()
                .toList();
        return Map.of("servicio", NOMBRE, "registro", "eureka", "servicios", servicios);
    }
}
