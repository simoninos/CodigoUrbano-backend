package com.cookingplastic.triskeledu.progreso.service;

import com.cookingplastic.triskeledu.progreso.client.UsuariosCliente;
import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.FilaRanking;
import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.RankingRespuesta;
import com.cookingplastic.triskeledu.progreso.model.Enums.Periodo;
import com.cookingplastic.triskeledu.progreso.model.ProgresoPunto;
import com.cookingplastic.triskeledu.progreso.repository.ProgresoRepository;
import com.cookingplastic.triskeledu.progreso.security.UsuarioActual;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// LUG-06 (P20, Podría): usuarios ordenados por puntos, del mes o de siempre, con el usuario actual destacado
@Service
public class RankingService {

    public static final int FILAS = 20;
    static final ZoneId SANTIAGO = ZoneId.of("America/Santiago");

    private final ProgresoRepository progreso;
    private final UsuariosCliente usuarios;
    private final Clock reloj;

    public RankingService(ProgresoRepository progreso, UsuariosCliente usuarios, Clock reloj) {
        this.progreso = progreso;
        this.usuarios = usuarios;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public RankingRespuesta ranking(Periodo periodo, UsuarioActual quien, String token) {
        Map<String, Integer> porUsuario = puntosPorUsuario(progreso.findAll(), periodo, YearMonth.now(reloj.withZone(SANTIAGO)));
        List<FilaRanking> todas = ordenar(porUsuario);
        List<FilaRanking> primeras = todas.subList(0, Math.min(FILAS, todas.size()));
        FilaRanking mia = todas.stream().filter(f -> f.usuarioId().equals(quien.id())).findFirst().orElse(null);

        List<String> ids = new ArrayList<>(primeras.stream().map(FilaRanking::usuarioId).toList());
        if (mia != null) {
            ids.add(mia.usuarioId());
        }
        Map<String, String> nombres = usuarios.nombres(ids, token);
        List<FilaRanking> conNombre = primeras.stream().map(f -> conNombre(f, nombres)).toList();
        return new RankingRespuesta(periodo, conNombre, mia == null ? null : conNombre(mia, nombres));
    }

    // MES: solo cuentan las actividades hechas en el mes en curso (hora de Chile); SIEMPRE: todas
    static Map<String, Integer> puntosPorUsuario(List<ProgresoPunto> filas, Periodo periodo, YearMonth mes) {
        Map<String, Integer> total = new HashMap<>();
        for (ProgresoPunto p : filas) {
            int puntos = periodo == Periodo.SIEMPRE ? p.puntosTotales()
                    : (enMes(p.getEscaneadoEn(), mes) ? p.getPuntosEscaneo() : 0)
                    + (enMes(p.getCapsulaVistaEn(), mes) ? p.getPuntosCapsula() : 0)
                    + (enMes(p.getSelfieEn(), mes) ? p.getPuntosSelfie() : 0);
            if (puntos > 0) {
                total.merge(p.getUsuarioId(), puntos, Integer::sum);
            }
        }
        return total;
    }

    // Empates: mismos puntos, misma posición (1, 2, 2, 4). Entre empatados, orden estable por id
    static List<FilaRanking> ordenar(Map<String, Integer> porUsuario) {
        List<Map.Entry<String, Integer>> entradas = porUsuario.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()).thenComparing(Map.Entry.comparingByKey()))
                .collect(Collectors.toList());
        List<FilaRanking> filas = new ArrayList<>();
        int posicion = 0;
        Integer anterior = null;
        for (int i = 0; i < entradas.size(); i++) {
            int puntos = entradas.get(i).getValue();
            if (anterior == null || puntos != anterior) {
                posicion = i + 1;
                anterior = puntos;
            }
            filas.add(new FilaRanking(posicion, entradas.get(i).getKey(), null, puntos));
        }
        return filas;
    }

    private static boolean enMes(Long fecha, YearMonth mes) {
        return fecha != null && YearMonth.from(Instant.ofEpochMilli(fecha).atZone(SANTIAGO)).equals(mes);
    }

    private static FilaRanking conNombre(FilaRanking f, Map<String, String> nombres) {
        return new FilaRanking(f.posicion(), f.usuarioId(), nombres.get(f.usuarioId()), f.puntos());
    }
}
