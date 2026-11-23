package com.cookingplastic.triskeledu.usuarios.model;

// Mismos nombres que los enums de la app (RolUsuario y EstadoSolicitud): se guardan como texto
public final class Enums {
    private Enums() {
    }

    public enum Rol { CLIENTE, CREADOR, ADMINISTRADOR }

    // RN-29: PENDIENTE bloquea la cuenta hasta que un administrador la resuelva
    public enum EstadoSolicitud { PENDIENTE, APROBADA, RECHAZADA }
}
