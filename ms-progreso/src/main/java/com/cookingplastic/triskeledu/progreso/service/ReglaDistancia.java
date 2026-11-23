package com.cookingplastic.triskeledu.progreso.service;

// RN-04: el escaneo solo vale a 100 m o menos del punto (RADIO_ESCANEO_METROS en ReglaEscaneo.kt).
// Distancia sobre la superficie de la Tierra con la fórmula de Haversine, igual que la app
public final class ReglaDistancia {
    private ReglaDistancia() {
    }

    public static final double RADIO_ESCANEO_METROS = 100.0;
    private static final double RADIO_TIERRA_METROS = 6_371_000.0;

    public static double metros(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * RADIO_TIERRA_METROS * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    public static boolean dentroDelRadio(double lat1, double lon1, double lat2, double lon2) {
        return metros(lat1, lon1, lat2, lon2) <= RADIO_ESCANEO_METROS;
    }
}
