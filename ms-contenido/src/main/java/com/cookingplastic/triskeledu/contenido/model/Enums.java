package com.cookingplastic.triskeledu.contenido.model;

// Los mismos enums que la app (data/model). Se guardan como texto con su nombre, igual que en Room.
public final class Enums {
    private Enums() {
    }

    public enum TipoPuntoInteres { MONUMENTO, ICH, ZCH, AIPC, ARYP, AR, AIME, AT }

    // RN-25: lista cerrada de categorías
    public enum CategoriaCapsula { QUE_ES_IA, IA_VIDA_DIARIA, IA_CIUDAD, IA_RESPONSABLE, HISTORIA_PATRIMONIO }

    public enum EstadoCapsula { BORRADOR, PUBLICADA }

    // RN-27: estado que ve el administrador. No se guarda: se calcula desde el punto y su cápsula
    public enum EstadoAdminPunto { ACTIVO, INACTIVO, SIN_CAPSULA }

    // Viene en el token que firma ms-usuarios (claim "rol")
    public enum Rol { CLIENTE, CREADOR, ADMINISTRADOR }
}
