package com.cookingplastic.triskeledu.gateway;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.filter.OncePerRequestFilter;

// EXC-06: si el microservicio de la ruta está apagado o no responde, el gateway contesta 503 con el mismo
// formato de error de los servicios, en vez de un 500. Así la app muestra "intenta más tarde" y no un error genérico
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ServicioCaidoFiltro extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(ServicioCaidoFiltro.class);
    static final String CUERPO = "{\"error\":\"El servicio no está disponible; intenta más tarde\",\"campos\":{}}";

    @Override
    protected void doFilterInternal(HttpServletRequest peticion, HttpServletResponse respuesta, FilterChain cadena)
            throws ServletException, IOException {
        try {
            cadena.doFilter(peticion, respuesta);
        } catch (ServletException | IOException e) {
            if (!servicioNoResponde(e) || respuesta.isCommitted()) {
                throw e;
            }
            log.warn("{} {}: el servicio de destino no respondió", peticion.getMethod(), peticion.getRequestURI());
            respuesta.resetBuffer();
            respuesta.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
            respuesta.setContentType(MediaType.APPLICATION_JSON_VALUE);
            respuesta.setCharacterEncoding(StandardCharsets.UTF_8.name());
            respuesta.getWriter().write(CUERPO);
        }
    }

    // La falla de conexión llega envuelta (ServletException -> ResourceAccessException -> IOException)
    static boolean servicioNoResponde(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof ResourceAccessException) {
                return true;
            }
        }
        return false;
    }
}
