package com.cookingplastic.triskeledu.contenido.controller;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cookingplastic.triskeledu.contenido.client.ProgresoCliente;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

// Prueba de la API completa: controller + service + JPA sobre H2, con la carga inicial de DatosPrueba.
// Solo se simula ms-progreso. El token se arma con jwt() de Spring Security Test
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ContenidoApiTest {

    // ids de DatosPrueba.kt
    private static final String LA_MONEDA = "4e2a401d-572c-52e2-a9d5-bb847e2fedf5";
    private static final String CREADOR_ID = "3da6e8de-43cb-54c7-bf54-934bf4e5bc2d";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    ProgresoCliente progreso;

    private static JwtRequestPostProcessor como(String id, String rol) {
        return jwt().jwt(j -> j.subject(id).claim("rol", rol));
    }

    private static final String PUNTO_NUEVO = """
            {"nombre":"Biblioteca Nacional","tipo":"AIPC","latitud":-33.4418,"longitud":-70.6459,"altitud":560,
             "imagenUri":"content://imagen/1","descubreMasUrl":"https://es.wikipedia.org/wiki/Biblioteca_Nacional_de_Chile"}
            """;

    @Test
    void sinToken_responde401() throws Exception {
        mvc.perform(get("/api/puntos")).andExpect(status().isUnauthorized());
    }

    @Test
    void elClienteVeLosPuntosActivosDeLaCargaInicial() throws Exception {
        mvc.perform(get("/api/puntos").with(como("cliente", "CLIENTE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + LA_MONEDA + "')].estado").value("ACTIVO"))
                .andExpect(jsonPath("$[?(@.estado != 'ACTIVO')]").isEmpty());
    }

    @Test
    void buscarPorQr_unCodigoAjeno_responde404ConElMensajeDeLaApp() throws Exception {
        mvc.perform(get("/api/puntos/qr/OTRA-COSA").with(como("cliente", "CLIENTE")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Este código no es de Aprendo IA"));
    }

    @Test
    void crearPunto_comoCliente_responde403_BKD05() throws Exception {
        mvc.perform(post("/api/puntos").with(como("cliente", "CLIENTE"))
                        .contentType(MediaType.APPLICATION_JSON).content(PUNTO_NUEVO))
                .andExpect(status().isForbidden());
    }

    @Test
    void crearPunto_comoAdmin_responde201_conQrGeneradoYSinCapsula() throws Exception {
        mvc.perform(post("/api/puntos").with(como("admin", "ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(PUNTO_NUEVO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigoQr").value(org.hamcrest.Matchers.startsWith("TRISKEL-PI-017.")))
                .andExpect(jsonPath("$.estado").value("SIN_CAPSULA"));
    }

    @Test
    void crearPunto_conDatosInvalidos_responde400_conElErrorDeCadaCampo() throws Exception {
        String invalido = """
                {"nombre":"","tipo":"AIPC","latitud":-120,"longitud":-70.6,"altitud":560,"imagenUri":"x"}
                """;
        mvc.perform(post("/api/puntos").with(como("admin", "ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(invalido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.nombre").value("El nombre es obligatorio"))
                .andExpect(jsonPath("$.campos.latitud").value("Latitud fuera de rango"));
    }

    @Test
    void desactivarYEliminar_conProgreso_responde409_RN30() throws Exception {
        when(progreso.tieneEscaneos(anyString(), anyString())).thenReturn(true);

        mvc.perform(patch("/api/puntos/" + LA_MONEDA + "/activo").with(como("admin", "ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"activo\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("INACTIVO"));
        mvc.perform(delete("/api/puntos/" + LA_MONEDA).with(como("admin", "ADMINISTRADOR")))
                .andExpect(status().isConflict());
    }

    @Test
    void eliminar_sinProgreso_responde204_yLuego404() throws Exception {
        when(progreso.tieneEscaneos(anyString(), anyString())).thenReturn(false);

        mvc.perform(delete("/api/puntos/" + LA_MONEDA).with(como("admin", "ADMINISTRADOR")))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/puntos/" + LA_MONEDA).with(como("admin", "ADMINISTRADOR")))
                .andExpect(status().isNotFound());
    }

    @Test
    void elCreadorCreaYPublicaUnaCapsula() throws Exception {
        String capsula = """
                {"titulo":"Datos abiertos de Santiago","categoria":"IA_CIUDAD","duracionSegundos":150,
                 "urlStream":"https://drive.google.com/file/d/1abcDEF/view?usp=sharing"}
                """;
        String respuesta = mvc.perform(post("/api/capsulas").with(como(CREADOR_ID, "CREADOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(capsula))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("BORRADOR"))
                .andReturn().getResponse().getContentAsString();
        String id = respuesta.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1");

        mvc.perform(post("/api/capsulas/" + id + "/publicar").with(como(CREADOR_ID, "CREADOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("PUBLICADA"));
        mvc.perform(post("/api/capsulas/" + id + "/publicar").with(como("otro", "CREADOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void capsula_conEnlaceQueNoEsDeDrive_responde400() throws Exception {
        String capsula = """
                {"titulo":"Video","categoria":"IA_CIUDAD","duracionSegundos":60,"urlStream":"https://youtube.com/x"}
                """;
        mvc.perform(post("/api/capsulas").with(como(CREADOR_ID, "CREADOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(capsula))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.urlStream").value("Pega un enlace de Google Drive"));
    }
}
