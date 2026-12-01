package com.cookingplastic.triskeledu.contenido.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cookingplastic.triskeledu.contenido.client.ProgresoCliente;
import com.cookingplastic.triskeledu.contenido.evento.VisitasPorPunto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

// BKD-09: GET /api/puntos/visitas muestra lo contado con los eventos de Kafka (aquí se entregan a mano)
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class VisitasApiTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    VisitasPorPunto visitas;

    @MockitoBean
    ProgresoCliente progreso;

    @Test
    void conToken_muestraLasVisitasPorPunto() throws Exception {
        visitas.escaneoAceptado("{\"puntoId\":\"TRISKEL-PI-003\"}");
        visitas.escaneoAceptado("{\"puntoId\":\"TRISKEL-PI-003\"}");

        mvc.perform(get("/api/puntos/visitas").with(jwt().jwt(j -> j.subject("admin").claim("rol", "ADMINISTRADOR"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$['TRISKEL-PI-003']").value(2));
    }

    @Test
    void sinToken_responde401() throws Exception {
        mvc.perform(get("/api/puntos/visitas")).andExpect(status().isUnauthorized());
    }
}
