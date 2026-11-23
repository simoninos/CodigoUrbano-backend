package com.cookingplastic.triskeledu.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.servlet.ServletException;
import java.io.IOException;
import java.nio.channels.ClosedChannelException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.client.ResourceAccessException;

// EXC-06: un servicio apagado se responde como 503 con el formato de error común
class ServicioCaidoFiltroTest {

    private final ServicioCaidoFiltro filtro = new ServicioCaidoFiltro();

    @Test
    void siElServicioNoResponde_contesta503ConElFormatoComun() throws Exception {
        MockHttpServletResponse respuesta = new MockHttpServletResponse();

        filtro.doFilter(new MockHttpServletRequest("GET", "/api/ranking"), respuesta, (req, res) -> {
            throw new ServletException(new ResourceAccessException("I/O error", new ClosedChannelException()));
        });

        assertThat(respuesta.getStatus()).isEqualTo(503);
        assertThat(respuesta.getContentAsString()).isEqualTo(ServicioCaidoFiltro.CUERPO);
    }

    @Test
    void otroError_seDejaPasar() {
        assertThatThrownBy(() -> filtro.doFilter(new MockHttpServletRequest("GET", "/api/puntos"),
                new MockHttpServletResponse(), (req, res) -> {
                    throw new IOException("otro problema");
                })).isInstanceOf(IOException.class);
    }
}
