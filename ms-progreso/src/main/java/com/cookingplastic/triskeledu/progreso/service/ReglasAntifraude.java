package com.cookingplastic.triskeledu.progreso.service;

import java.util.ArrayList;
import java.util.List;

// SEG-02: lo que delata un GPS simulado aunque la app no lo detecte. El salto imposible rechaza el escaneo;
// las otras señales solo lo marcan como sospechoso para que el administrador lo revise
public final class ReglasAntifraude {
    private ReglasAntifraude() {
    }

    // más rápido que un auto en carretera
    public static final double VELOCIDAD_MAXIMA_KMH = 150.0;
    // dos lugares a menos de 1 km se pueden escanear casi seguidos (están en la misma plaza o calle)
    public static final double DISTANCIA_MINIMA_SALTO_METROS = 1_000.0;
    // el GPS real cambia de precisión y de altitud; uno simulado suele mandar siempre lo mismo
    public static final int ESCANEOS_IGUALES = 5;
    // más de 6 escaneos en 10 minutos
    public static final int ESCANEOS_EN_VENTANA = 6;
    public static final long VENTANA_MS = 10 * 60_000L;

    // Un escaneo ya guardado de la misma cuenta: dónde y cuándo, con la precisión y la altitud que mandó el teléfono
    public record Lectura(long en, double latitud, double longitud, Double precision, Double altitud) {
    }

    public static double kmPorHora(Lectura a, Lectura b) {
        double metros = ReglaDistancia.metros(a.latitud(), a.longitud(), b.latitud(), b.longitud());
        double horas = Math.abs(a.en() - b.en()) / 3_600_000.0;
        return horas == 0 ? Double.POSITIVE_INFINITY : (metros / 1000.0) / horas;
    }

    // true si para llegar de alguno de los otros escaneos a este hubo que ir a más de 150 km/h
    public static boolean saltoImposible(Lectura nueva, List<Lectura> otras) {
        return otras.stream().anyMatch(o ->
                ReglaDistancia.metros(o.latitud(), o.longitud(), nueva.latitud(), nueva.longitud()) > DISTANCIA_MINIMA_SALTO_METROS
                        && kmPorHora(o, nueva) > VELOCIDAD_MAXIMA_KMH);
    }

    // Los motivos de sospecha separados por coma, o null si no hay ninguno.
    // otras: los demás escaneos de la cuenta, en cualquier orden
    public static String sospecha(Lectura nueva, List<Lectura> otras) {
        List<String> motivos = new ArrayList<>();
        List<Lectura> ultimas = new ArrayList<>(otras.stream().filter(o -> o.en() <= nueva.en())
                .sorted((a, b) -> Long.compare(b.en(), a.en())).limit(ESCANEOS_IGUALES - 1).toList());
        ultimas.add(0, nueva);
        if (ultimas.size() == ESCANEOS_IGUALES) {
            if (nueva.precision() != null && ultimas.stream().allMatch(l -> nueva.precision().equals(l.precision()))) {
                motivos.add("PRECISION_FIJA");
            }
            if (ultimas.stream().allMatch(l -> l.altitud() == null || l.altitud() == 0.0)) {
                motivos.add("ALTITUD_CERO");
            }
        }
        long cercanos = otras.stream().filter(o -> Math.abs(o.en() - nueva.en()) <= VENTANA_MS).count();
        if (cercanos + 1 > ESCANEOS_EN_VENTANA) {
            motivos.add("RITMO");
        }
        return motivos.isEmpty() ? null : String.join(",", motivos);
    }
}
