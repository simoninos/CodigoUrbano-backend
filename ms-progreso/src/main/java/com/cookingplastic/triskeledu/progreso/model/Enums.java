package com.cookingplastic.triskeledu.progreso.model;

// Mismos nombres que los enums de la app, para que la sincronización no tenga que traducir
public final class Enums {
    private Enums() {
    }

    public enum Rol { CLIENTE, CREADOR, ADMINISTRADOR }

    // EXC-08: por qué el servidor no aceptó un registro (MotivoRechazo de ServidorApi.kt)
    // SEG-01 a SEG-05: UBICACION_SIMULADA, VELOCIDAD_IMPOSIBLE, QR_INVALIDO y APP_NO_VERIFICADA
    public enum MotivoRechazo {
        LEJOS, DUPLICADO, LUGAR_DESCONOCIDO, TEXTO_INVALIDO,
        UBICACION_SIMULADA, VELOCIDAD_IMPOSIBLE, QR_INVALIDO, APP_NO_VERIFICADA
    }

    // LUG-06 (P20): ranking del mes en curso o de siempre
    public enum Periodo { MES, SIEMPRE }
}
