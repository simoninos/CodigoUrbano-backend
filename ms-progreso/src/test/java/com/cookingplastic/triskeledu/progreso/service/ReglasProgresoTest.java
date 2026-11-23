package com.cookingplastic.triskeledu.progreso.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.FilaRanking;
import com.cookingplastic.triskeledu.progreso.model.Comentario;
import com.cookingplastic.triskeledu.progreso.model.Enums.Periodo;
import com.cookingplastic.triskeledu.progreso.model.ProgresoPunto;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

// Reglas puras (sin Spring ni base de datos): distancia, texto del comentario y ranking
class ReglasProgresoTest {

    @Test
    void distancia_entreDosPuntosConocidos() {
        // La Moneda a la Plaza de Armas: unos 650 m en línea recta
        double metros = ReglaDistancia.metros(-33.44294, -70.65388, -33.43778, -70.65056);
        assertThat(metros).isBetween(600.0, 700.0);
        assertThat(ReglaDistancia.dentroDelRadio(-33.44294, -70.65388, -33.44294, -70.65388)).isTrue();
    }

    @Test
    void comentario_de1a280Caracteres_sinContarEspacios() {
        assertThat(Comentario.textoValido("   ")).isFalse();
        assertThat(Comentario.textoValido(null)).isFalse();
        assertThat(Comentario.textoValido("  Muy bueno  ")).isTrue();
        assertThat(Comentario.textoValido("a".repeat(280))).isTrue();
        assertThat(Comentario.textoValido("a".repeat(281))).isFalse();
    }

    @Test
    void ranking_conEmpates_compartenPosicion() {
        List<FilaRanking> filas = RankingService.ordenar(Map.of("ana", 80, "beto", 60, "caro", 80, "dani", 10));

        assertThat(filas).extracting(FilaRanking::usuarioId).containsExactly("ana", "caro", "beto", "dani");
        assertThat(filas).extracting(FilaRanking::posicion).containsExactly(1, 1, 3, 4);
    }

    @Test
    void rankingDelMes_soloCuentaLasActividadesDeEseMes() {
        YearMonth noviembre = YearMonth.of(2026, 11);
        ProgresoPunto p = new ProgresoPunto();
        p.setUsuarioId("ana");
        // escaneó en octubre y vio la cápsula en noviembre
        p.setEscaneadoEn(milis(2026, 10, 20));
        p.marcarCapsulaVista(milis(2026, 11, 2));

        assertThat(RankingService.puntosPorUsuario(List.of(p), Periodo.MES, noviembre)).containsEntry("ana", 50);
        assertThat(RankingService.puntosPorUsuario(List.of(p), Periodo.SIEMPRE, noviembre)).containsEntry("ana", 60);
        assertThat(RankingService.puntosPorUsuario(List.of(p), Periodo.MES, YearMonth.of(2026, 12))).isEmpty();
    }

    private static long milis(int anio, int mes, int dia) {
        return LocalDateTime.of(anio, mes, dia, 12, 0).atZone(RankingService.SANTIAGO).toInstant().toEpochMilli();
    }
}
