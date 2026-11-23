package com.cookingplastic.triskeledu.usuarios.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// Tabla preferencias (PER-01): una fila por usuario, con los mismos valores por defecto que Preferencias.kt
@Entity
@Table(name = "preferencias")
public class Preferencias {

    @Id
    @Column(length = 36)
    private String usuarioId;

    private boolean temaNoche = false;
    private boolean notifLugaresCercanos = true;
    private boolean notifNuevasCapsulas = false;
    private boolean seguirUbicacion = true;
    private boolean mostrarBloqueados = true;
    // solo las usa el administrador (P08-Admin)
    private boolean notifSolicitudes = true;
    private boolean notifPuntosListos = true;
    private boolean mostrarInactivos = true;

    @Column(nullable = false, length = 30)
    private String tema = "CLASICO";

    // RN-33: el nivel más alto alcanzado; los temas desbloqueados no se pierden
    private int nivelMaximoAlcanzado = 1;

    protected Preferencias() {
    }

    public Preferencias(String usuarioId) {
        this.usuarioId = usuarioId;
    }

    public String getUsuarioId() { return usuarioId; }
    public boolean isTemaNoche() { return temaNoche; }
    public void setTemaNoche(boolean v) { this.temaNoche = v; }
    public boolean isNotifLugaresCercanos() { return notifLugaresCercanos; }
    public void setNotifLugaresCercanos(boolean v) { this.notifLugaresCercanos = v; }
    public boolean isNotifNuevasCapsulas() { return notifNuevasCapsulas; }
    public void setNotifNuevasCapsulas(boolean v) { this.notifNuevasCapsulas = v; }
    public boolean isSeguirUbicacion() { return seguirUbicacion; }
    public void setSeguirUbicacion(boolean v) { this.seguirUbicacion = v; }
    public boolean isMostrarBloqueados() { return mostrarBloqueados; }
    public void setMostrarBloqueados(boolean v) { this.mostrarBloqueados = v; }
    public boolean isNotifSolicitudes() { return notifSolicitudes; }
    public void setNotifSolicitudes(boolean v) { this.notifSolicitudes = v; }
    public boolean isNotifPuntosListos() { return notifPuntosListos; }
    public void setNotifPuntosListos(boolean v) { this.notifPuntosListos = v; }
    public boolean isMostrarInactivos() { return mostrarInactivos; }
    public void setMostrarInactivos(boolean v) { this.mostrarInactivos = v; }
    public String getTema() { return tema; }
    public void setTema(String tema) { this.tema = tema; }
    public int getNivelMaximoAlcanzado() { return nivelMaximoAlcanzado; }
    public void setNivelMaximoAlcanzado(int v) { this.nivelMaximoAlcanzado = v; }
}
