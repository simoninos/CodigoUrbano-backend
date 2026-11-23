package com.cookingplastic.triskeledu.progreso.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

// Tabla comentarios (Comentario.kt). RN-17: quedan asociados al usuario y al punto, con su fecha, y los ven todos
@Entity
@Table(name = "comentarios", indexes = @Index(columnList = "puntoId"))
public class Comentario {

    public static final int MAXIMO_CARACTERES = 280;

    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false, length = 36)
    private String usuarioId;

    @Column(nullable = false, length = 36)
    private String puntoId;

    @Column(nullable = false, length = MAXIMO_CARACTERES)
    private String texto;

    private long creadoEn;

    // RN-18: de 1 a 280 caracteres sin contar los espacios de los extremos (ValidacionComentario.kt)
    public static boolean textoValido(String texto) {
        String limpio = texto == null ? "" : texto.trim();
        return !limpio.isEmpty() && limpio.length() <= MAXIMO_CARACTERES;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getUsuarioId() { return usuarioId; }
    public void setUsuarioId(String usuarioId) { this.usuarioId = usuarioId; }
    public String getPuntoId() { return puntoId; }
    public void setPuntoId(String puntoId) { this.puntoId = puntoId; }
    public String getTexto() { return texto; }
    public void setTexto(String texto) { this.texto = texto; }
    public long getCreadoEn() { return creadoEn; }
    public void setCreadoEn(long creadoEn) { this.creadoEn = creadoEn; }
}
