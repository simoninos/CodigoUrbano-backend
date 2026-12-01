package com.cookingplastic.triskeledu.contenido.client;

import java.time.Duration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cloud.client.loadbalancer.LoadBalancerInterceptor;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

// BKD-08: los microservicios se llaman entre ellos por su nombre. Con "lb://ms-contenido" la instancia se busca en
// Eureka en cada petición, así que ningún servicio conoce la IP ni el puerto de otro. Una dirección "http://..." se
// usa tal cual (para ejecutar un servicio desde el IDE sin Eureka)
@Component
public class ClientePorNombre {

    private static final String PREFIJO = "lb://";

    private final ObjectProvider<LoadBalancerInterceptor> balanceador;

    public ClientePorNombre(ObjectProvider<LoadBalancerInterceptor> balanceador) {
        this.balanceador = balanceador;
    }

    public RestClient crear(String url) {
        // EXC-06: si el otro servicio no responde en 10 s, se corta
        var fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(10));
        fabrica.setReadTimeout(Duration.ofSeconds(10));
        RestClient.Builder constructor = RestClient.builder().requestFactory(fabrica);
        if (!url.startsWith(PREFIJO)) {
            return constructor.baseUrl(url).build();
        }
        return constructor
                .baseUrl("http://" + url.substring(PREFIJO.length()))
                .requestInterceptor(balanceador.getObject())
                .build();
    }
}
