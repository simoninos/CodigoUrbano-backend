package com.cookingplastic.triskeledu.progreso.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cookingplastic.triskeledu.progreso.client.ContenidoCliente;
import com.cookingplastic.triskeledu.progreso.client.ContenidoCliente.UbicacionPunto;
import com.cookingplastic.triskeledu.progreso.security.FirmaQr;
import com.cookingplastic.triskeledu.progreso.client.UsuariosCliente;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

// API completa sobre H2 con el progreso y los comentarios de DatosPrueba. ms-contenido y ms-usuarios se simulan
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ProgresoApiTest {

    private static final String LA_MONEDA = "4e2a401d-572c-52e2-a9d5-bb847e2fedf5";
    // SEG-03: firmado con la clave de src/test/resources/application.properties
    private static final String QR_MONEDA =
            new FirmaQr("clave-qr-de-pruebas").firmar("TRISKEL-PI-001");
    private static final String USUARIA_NUEVA = "161ab0d1-c8a3-5449-9ac4-843a6b73d9bc";
    private static final String CAMILA = "0b649aaf-8a45-5034-88ad-d6afaa6a408f";
    private static final String TOMAS = "b7dc5930-5783-5b18-bc33-0522a4babdae";
    private static final String COMENTARIO_DE_TOMAS = "fc7bcb4f-226f-5ff6-9a11-1d4cd134f4c5";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    ContenidoCliente contenido;
    @MockitoBean
    UsuariosCliente usuarios;

    @BeforeEach
    void preparar() {
        when(contenido.punto(eq(LA_MONEDA), anyString()))
                .thenReturn(Optional.of(new UbicacionPunto(LA_MONEDA, "Palacio de La Moneda", -33.44294, -70.65388, "TRISKEL-PI-001")));
        when(contenido.punto(eq("no-existe"), anyString())).thenReturn(Optional.empty());
        when(usuarios.nombres(any(), anyString())).thenReturn(Map.of(TOMAS, "tomas_ruta", CAMILA, "camila_explora"));
    }

    private static JwtRequestPostProcessor como(String id, String rol) {
        return jwt().jwt(j -> j.subject(id).claim("rol", rol));
    }

    private static String escaneo(String id, String puntoId, double latitud) {
        return """
                {"id":"%s","puntoId":"%s","escaneadoEn":1795000000000,"latitud":%s,"longitud":-70.65388,"altitud":537,
                 "simulada":false,"precision":8.5,"codigoQr":"%s"}
                """.formatted(id, puntoId, latitud, QR_MONEDA);
    }

    @Test
    void sinToken_responde401() throws Exception {
        mvc.perform(get("/api/progreso/yo")).andExpect(status().isUnauthorized());
    }

    @Test
    void sincronizar_respondeUnaFilaPorEscaneo_conSuMotivo_EXC08() throws Exception {
        String lote = "[" + escaneo("e-cerca", LA_MONEDA, -33.44300) + "," + escaneo("e-lejos", LA_MONEDA, -33.45000)
                + "," + escaneo("e-borrado", "no-existe", -33.4) + "]";
        mvc.perform(post("/api/escaneos/sincronizar").with(como(USUARIA_NUEVA, "CLIENTE"))
                        .contentType(MediaType.APPLICATION_JSON).content(lote))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].aceptado").value(true))
                .andExpect(jsonPath("$[1].aceptado").value(false))
                // el más cercano ya se aceptó: el segundo del mismo lugar es duplicado aunque esté lejos
                .andExpect(jsonPath("$[1].motivo").value("DUPLICADO"))
                .andExpect(jsonPath("$[2].motivo").value("LUGAR_DESCONOCIDO"));

        mvc.perform(get("/api/progreso/yo").with(como(USUARIA_NUEVA, "CLIENTE")))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].puntosTotales").value(10));
    }

    @Test
    void sincronizar_unEscaneoLejano_seRechaza() throws Exception {
        mvc.perform(post("/api/escaneos/sincronizar").with(como(USUARIA_NUEVA, "CLIENTE"))
                        .contentType(MediaType.APPLICATION_JSON).content("[" + escaneo("e1", LA_MONEDA, -33.45000) + "]"))
                .andExpect(jsonPath("$[0].motivo").value("LEJOS"));
    }

    @Test
    void sincronizar_conUnEscaneoSinLatitud_responde400() throws Exception {
        mvc.perform(post("/api/escaneos/sincronizar").with(como(USUARIA_NUEVA, "CLIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"id\":\"e1\",\"puntoId\":\"" + LA_MONEDA + "\",\"escaneadoEn\":1,\"longitud\":-70.6}]"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void existe_respondeLoQueNecesitaMsContenido_RN30() throws Exception {
        mvc.perform(get("/api/escaneos/existe").param("puntoId", LA_MONEDA).with(como("admin", "ADMINISTRADOR")))
                .andExpect(jsonPath("$.existe").value(true));
        mvc.perform(get("/api/escaneos/existe").param("puntoId", "sin-escaneos").with(como("admin", "ADMINISTRADOR")))
                .andExpect(jsonPath("$.existe").value(false));
    }

    @Test
    void comentarios_delLugar_conElNombreDeQuienEscribio() throws Exception {
        mvc.perform(get("/api/comentarios").param("puntoId", LA_MONEDA).with(como(CAMILA, "CLIENTE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(COMENTARIO_DE_TOMAS))
                .andExpect(jsonPath("$[0].username").value("tomas_ruta"));
    }

    @Test
    void comentarios_sincronizar_rechazaElTextoVacio_yNoDuplicaAlReenviar() throws Exception {
        String lote = """
                [{"id":"c-nuevo","puntoId":"%s","texto":"  Buen lugar  ","creadoEn":1795000000000},
                 {"id":"c-vacio","puntoId":"%s","texto":"   ","creadoEn":1795000000000}]
                """.formatted(LA_MONEDA, LA_MONEDA);
        for (int vez = 0; vez < 2; vez++) {
            mvc.perform(post("/api/comentarios/sincronizar").with(como(CAMILA, "CLIENTE"))
                            .contentType(MediaType.APPLICATION_JSON).content(lote))
                    .andExpect(jsonPath("$[0].aceptado").value(true))
                    .andExpect(jsonPath("$[1].motivo").value("TEXTO_INVALIDO"));
        }
        mvc.perform(get("/api/comentarios").param("puntoId", LA_MONEDA).with(como(CAMILA, "CLIENTE")))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.id == 'c-nuevo')].texto").value("Buen lugar"));
    }

    @Test
    void eliminarComentario_ajeno_da403_yElAdministradorPuede() throws Exception {
        mvc.perform(delete("/api/comentarios/" + COMENTARIO_DE_TOMAS).with(como(CAMILA, "CLIENTE")))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/comentarios/" + COMENTARIO_DE_TOMAS).with(como("admin", "ADMINISTRADOR")))
                .andExpect(status().isNoContent());
    }

    @Test
    void vistasDeLaCapsula_unClienteRecibe403_yElCreadorLasVe() throws Exception {
        mvc.perform(get("/api/progreso/vistas").param("puntoId", LA_MONEDA).with(como(CAMILA, "CLIENTE")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/progreso/vistas").param("puntoId", LA_MONEDA).with(como("creador", "CREADOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vistas").value(4));
    }

    @Test
    void ranking_deSiempre_destacaAlUsuarioAunqueNoEsteArriba_LUG06() throws Exception {
        mvc.perform(get("/api/ranking").with(como(CAMILA, "CLIENTE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.periodo").value("SIEMPRE"))
                .andExpect(jsonPath("$.filas[0].posicion").value(1))
                .andExpect(jsonPath("$.miPosicion.usuarioId").value(CAMILA))
                .andExpect(jsonPath("$.miPosicion.username").value("camila_explora"));
    }

    @Test
    void ranking_sinPuntos_noTienePosicion() throws Exception {
        mvc.perform(get("/api/ranking").param("periodo", "MES").with(como(USUARIA_NUEVA, "CLIENTE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.miPosicion").doesNotExist());
    }
}
