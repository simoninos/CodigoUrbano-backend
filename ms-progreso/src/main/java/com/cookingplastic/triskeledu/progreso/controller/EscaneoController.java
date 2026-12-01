package com.cookingplastic.triskeledu.progreso.controller;

import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.EscaneoEnvio;
import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.EscaneoSospechoso;
import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.ExisteRespuesta;
import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.RespuestaRegistro;
import com.cookingplastic.triskeledu.progreso.security.UsuarioActual;
import com.cookingplastic.triskeledu.progreso.service.EscaneoService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// Escaneos: la sincronización del teléfono (ESC-02) y la consulta que hace ms-contenido (RN-30)
@RestController
@RequestMapping("/api/escaneos")
public class EscaneoController {

    private final EscaneoService escaneos;

    public EscaneoController(EscaneoService escaneos) {
        this.escaneos = escaneos;
    }

    // ESC-02: lista de filas pendientes -> una respuesta por fila (aceptada o con su motivo, EXC-08)
    @PostMapping("/sincronizar")
    public List<RespuestaRegistro> sincronizar(@RequestBody @Size(max = 200) List<@Valid EscaneoEnvio> envios,
                                               @AuthenticationPrincipal Jwt jwt) {
        return escaneos.sincronizar(envios, UsuarioActual.desde(jwt), jwt.getTokenValue());
    }

    // SEG-02: los escaneos aceptados que quedaron marcados como sospechosos. Solo el administrador
    @GetMapping("/sospechosos")
    public List<EscaneoSospechoso> sospechosos(@AuthenticationPrincipal Jwt jwt) {
        return escaneos.sospechosos(UsuarioActual.desde(jwt));
    }

    // RN-30: {"existe": true} si alguien escaneó el punto
    @GetMapping("/existe")
    public ExisteRespuesta existe(@RequestParam String puntoId) {
        return new ExisteRespuesta(escaneos.tieneEscaneos(puntoId));
    }
}
