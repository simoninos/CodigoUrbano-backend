package com.cookingplastic.triskeledu.progreso.model;

import com.cookingplastic.triskeledu.progreso.evento.PublicadorEscaneos;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

// Tabla progreso_puntos (ProgresoPunto.kt): una fila por usuario y lugar, creada al escanear.
// El índice único impide sumar dos veces los 10 puntos del mismo lugar (RN-01)
@Entity
// BKD-09: al guardar un escaneo nuevo se publica el evento en Kafka
@EntityListeners(PublicadorEscaneos.class)
@Table(name = "progreso_puntos",
        uniqueConstraints = @UniqueConstraint(columnNames = {"usuarioId", "puntoId"}),
        indexes = @Index(columnList = "puntoId"))
public class ProgresoPunto {

    // RN-01 a RN-03: puntos de cada actividad; el máximo de un lugar es 80
    public static final int PUNTOS_ESCANEO = 10;
    public static final int PUNTOS_CAPSULA = 50;
    public static final int PUNTOS_SELFIE = 20;

    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false, length = 36)
    private String usuarioId;

    @Column(nullable = false, length = 36)
    private String puntoId;

    private long escaneadoEn;

    // dónde estaba el teléfono al escanear (RNF-06); con esto se revalidan los 100 m
    private double escaneoLatitud;
    private double escaneoLongitud;
    private double escaneoAltitud;
    // SEG-02: precisión del GPS en metros, como la mandó el teléfono (null en los escaneos de antes)
    private Double escaneoPrecision;
    // SEG-02 y SEG-05: por qué el escaneo se aceptó pero quedó para revisión; null si no hay nada raro
    @Column(length = 200)
    private String sospecha;

    private int puntosEscaneo = PUNTOS_ESCANEO;

    private Long capsulaVistaEn;
    private int puntosCapsula;

    // RN-10 y BKD-04: de la selfie solo se guarda la referencia; la foto queda en el teléfono
    @Column(length = 500)
    private String selfieUri;
    private Long selfieEn;
    private int puntosSelfie;

    public int puntosTotales() {
        return puntosEscaneo + puntosCapsula + puntosSelfie;
    }

    // RN-02 y RN-03: cada actividad suma una sola vez; una fecha que ya está no se reemplaza
    public void marcarCapsulaVista(Long en) {
        if (en != null && capsulaVistaEn == null) {
            capsulaVistaEn = en;
            puntosCapsula = PUNTOS_CAPSULA;
        }
    }

    public void marcarSelfie(Long en, String uri) {
        if (en != null && selfieEn == null) {
            selfieEn = en;
            selfieUri = uri;
            puntosSelfie = PUNTOS_SELFIE;
        }
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getUsuarioId() { return usuarioId; }
    public void setUsuarioId(String usuarioId) { this.usuarioId = usuarioId; }
    public String getPuntoId() { return puntoId; }
    public void setPuntoId(String puntoId) { this.puntoId = puntoId; }
    public long getEscaneadoEn() { return escaneadoEn; }
    public void setEscaneadoEn(long escaneadoEn) { this.escaneadoEn = escaneadoEn; }
    public double getEscaneoLatitud() { return escaneoLatitud; }
    public void setEscaneoLatitud(double v) { this.escaneoLatitud = v; }
    public double getEscaneoLongitud() { return escaneoLongitud; }
    public void setEscaneoLongitud(double v) { this.escaneoLongitud = v; }
    public double getEscaneoAltitud() { return escaneoAltitud; }
    public void setEscaneoAltitud(double v) { this.escaneoAltitud = v; }
    public Double getEscaneoPrecision() { return escaneoPrecision; }
    public void setEscaneoPrecision(Double v) { this.escaneoPrecision = v; }
    public String getSospecha() { return sospecha; }
    public void setSospecha(String sospecha) { this.sospecha = sospecha; }
    public int getPuntosEscaneo() { return puntosEscaneo; }
    public Long getCapsulaVistaEn() { return capsulaVistaEn; }
    public int getPuntosCapsula() { return puntosCapsula; }
    public String getSelfieUri() { return selfieUri; }
    public Long getSelfieEn() { return selfieEn; }
    public int getPuntosSelfie() { return puntosSelfie; }
}
