package com.cookingplastic.triskeledu.contenido.controller;

import com.cookingplastic.triskeledu.contenido.evento.VisitasPorPunto;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

// BKD-09: visitas por punto contadas con los eventos de Kafka (pasa por el gateway: /api/puntos/**)
@RestController
public class VisitasController {

    private final VisitasPorPunto visitas;

    public VisitasController(VisitasPorPunto visitas) {
        this.visitas = visitas;
    }

    @GetMapping("/api/puntos/visitas")
    public Map<String, Long> visitas() {
        return visitas.conteo();
    }
}
