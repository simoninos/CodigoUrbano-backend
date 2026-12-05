package com.cookingplastic.triskeledu.contenido.controller;

import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cookingplastic.triskeledu.contenido.client.ProgresoCliente;
import com.cookingplastic.triskeledu.contenido.service.ImagenService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

// ADM-03: subir una imagen de punto (solo administrador) y verla sin token
@SpringBootTest
@AutoConfigureMockMvc
class ImagenesApiTest {

    // la cabecera de un WebP: "RIFF", 4 bytes de largo, "WEBP" y un trozo VP8
    private static final byte[] WEBP = {'R', 'I', 'F', 'F', 26, 0, 0, 0, 'W', 'E', 'B', 'P', 'V', 'P', '8', ' ', 1, 2, 3};
    private static final byte[] JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16};

    @Autowired
    MockMvc mvc;

    @Autowired
    ImagenService imagenes;

    @MockitoBean
    ProgresoCliente progreso;

    private static JwtRequestPostProcessor como(String rol) {
        return jwt().jwt(j -> j.subject("u-" + rol).claim("rol", rol));
    }

    private static MockMultipartFile archivo(byte[] bytes, String tipo) {
        return new MockMultipartFile("archivo", "foto", tipo, bytes);
    }

    @Test
    void elAdministradorSubeUnWebp_yCualquieraLoVeSinToken() throws Exception {
        String cuerpo = mvc.perform(multipart("/api/puntos/imagenes").file(archivo(WEBP, "image/webp")).with(como("ADMINISTRADOR")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ruta").value(matchesPattern("/api/puntos/imagenes/[0-9a-f-]{36}\\.webp")))
                .andReturn().getResponse().getContentAsString();
        String ruta = JsonPath.read(cuerpo, "$.ruta");

        mvc.perform(get(ruta))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/webp"))
                .andExpect(content().bytes(WEBP))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("max-age")));
    }

    @Test
    void unJpg_seGuardaConSuExtension_aunqueElClienteDigaOtroTipo() throws Exception {
        mvc.perform(multipart("/api/puntos/imagenes").file(archivo(JPG, "image/png")).with(como("ADMINISTRADOR")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ruta").value(matchesPattern(".*\\.jpg")));
    }

    @Test
    void subirComoCreador_responde403() throws Exception {
        mvc.perform(multipart("/api/puntos/imagenes").file(archivo(WEBP, "image/webp")).with(como("CREADOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void subirSinToken_responde401() throws Exception {
        mvc.perform(multipart("/api/puntos/imagenes").file(archivo(WEBP, "image/webp")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unArchivoQueNoEsImagen_responde400() throws Exception {
        mvc.perform(multipart("/api/puntos/imagenes").file(archivo("<html>".getBytes(), "image/jpeg")).with(como("ADMINISTRADOR")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("La imagen debe ser JPG, PNG o WebP"));
    }

    @Test
    void sinArchivo_responde400() throws Exception {
        mvc.perform(multipart("/api/puntos/imagenes").with(como("ADMINISTRADOR")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Falta la imagen"));
    }

    @Test
    void unNombreInventado_oFueraDeLaCarpeta_responde404() throws Exception {
        mvc.perform(get("/api/puntos/imagenes/no-existe.webp")).andExpect(status().isNotFound());
        mvc.perform(get("/api/puntos/imagenes/00000000-0000-0000-0000-000000000000.webp")).andExpect(status().isNotFound());
        // con "../" codificado: el firewall de Spring Security o el servicio lo rechazan (400 o 404), nunca lo sirven
        mvc.perform(get("/api/puntos/imagenes/..%2Fapplication.properties")).andExpect(status().is4xxClientError());
    }

    @Test
    void borrar_quitaElArchivo_eIgnoraLoQueNoEsDelServidor() throws Exception {
        String cuerpo = mvc.perform(multipart("/api/puntos/imagenes").file(archivo(WEBP, "image/webp")).with(como("ADMINISTRADOR")))
                .andReturn().getResponse().getContentAsString();
        String ruta = JsonPath.read(cuerpo, "$.ruta");

        imagenes.borrar("android.resource://com.cookingplastic.triskeledu/drawable/punto_placeholder");
        imagenes.borrar("/api/puntos/imagenes/../application.properties");
        mvc.perform(get(ruta)).andExpect(status().isOk());

        imagenes.borrar(ruta);
        mvc.perform(get(ruta)).andExpect(status().isNotFound());
    }
}
