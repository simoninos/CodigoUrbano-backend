package com.cookingplastic.triskeledu.progreso.controller;

import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.ProgresoRespuesta;
import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.RankingRespuesta;
import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.VistasRespuesta;
import com.cookingplastic.triskeledu.progreso.model.Enums.Periodo;
import com.cookingplastic.triskeledu.progreso.security.UsuarioActual;
import com.cookingplastic.triskeledu.progreso.service.EscaneoService;
import com.cookingplastic.triskeledu.progreso.service.RankingService;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// Progreso del usuario, estadística de la cápsula (P17-B) y ranking (LUG-06)
@RestController
public class ProgresoController {

    private final EscaneoService escaneos;
    private final RankingService ranking;

    public ProgresoController(EscaneoService escaneos, RankingService ranking) {
        this.escaneos = escaneos;
        this.ranking = ranking;
    }

    // Todo el progreso confirmado del usuario del token, para cargarlo en otro teléfono
    @GetMapping("/api/progreso/yo")
    public List<ProgresoRespuesta> mio(@AuthenticationPrincipal Jwt jwt) {
        return escaneos.mios(UsuarioActual.desde(jwt));
    }

    // P17-B: veces que la cápsula de este punto se vio completa (solo creador y administrador)
    @GetMapping("/api/progreso/vistas")
    public VistasRespuesta vistas(@RequestParam String puntoId, @AuthenticationPrincipal Jwt jwt) {
        return new VistasRespuesta(puntoId, escaneos.vistasCompletas(puntoId, UsuarioActual.desde(jwt)));
    }

    // LUG-06 (P20): /api/ranking?periodo=MES o SIEMPRE (por defecto)
    @GetMapping("/api/ranking")
    public RankingRespuesta ranking(@RequestParam(defaultValue = "SIEMPRE") Periodo periodo, @AuthenticationPrincipal Jwt jwt) {
        return ranking.ranking(periodo, UsuarioActual.desde(jwt), jwt.getTokenValue());
    }
}
