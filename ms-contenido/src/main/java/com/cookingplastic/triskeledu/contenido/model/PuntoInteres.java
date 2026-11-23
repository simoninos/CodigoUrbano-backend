package com.cookingplastic.triskeledu.contenido.model;

import com.cookingplastic.triskeledu.contenido.model.Enums.EstadoAdminPunto;
import com.cookingplastic.triskeledu.contenido.model.Enums.EstadoCapsula;
import com.cookingplastic.triskeledu.contenido.model.Enums.TipoPuntoInteres;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

// Punto de interés (tabla puntos_interes). Mismos campos que PuntoInteres.kt de la app;
// la ubicación va en tres columnas, igual que el @Embedded de Room.
@Entity
@Table(name = "puntos_interes")
public class PuntoInteres {

    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false, length = 80)
    private String nombre;

    @Column(length = 500)
    private String descripcion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TipoPuntoInteres tipo;

    @Column(nullable = false)
    private double latitud;

    @Column(nullable = false)
    private double longitud;

    @Column(nullable = false)
    private double altitud;

    @Column(nullable = false, length = 500)
    private String imagenUri;

    @Column(length = 500)
    private String descubreMasUrl;

    // RN-11: el QR solo lleva el identificador del punto (TRISKEL-PI-NNN). Único
    @Column(nullable = false, unique = true, length = 40)
    private String codigoQr;

    // RN-20: una cápsula pertenece a un solo punto (relación 1 a 1, columna única)
    @OneToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "capsula_id", unique = true)
    private Capsula capsula;

    @Column(nullable = false)
    private boolean activo = false;

    @Column(nullable = false)
    private long actualizadoEn;

    // RN-27: Sin cápsula si no tiene una cápsula publicada; si la tiene, según el campo activo
    public EstadoAdminPunto estado() {
        if (capsula == null || capsula.getEstado() != EstadoCapsula.PUBLICADA) {
            return EstadoAdminPunto.SIN_CAPSULA;
        }
        return activo ? EstadoAdminPunto.ACTIVO : EstadoAdminPunto.INACTIVO;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public TipoPuntoInteres getTipo() { return tipo; }
    public void setTipo(TipoPuntoInteres tipo) { this.tipo = tipo; }
    public double getLatitud() { return latitud; }
    public void setLatitud(double latitud) { this.latitud = latitud; }
    public double getLongitud() { return longitud; }
    public void setLongitud(double longitud) { this.longitud = longitud; }
    public double getAltitud() { return altitud; }
    public void setAltitud(double altitud) { this.altitud = altitud; }
    public String getImagenUri() { return imagenUri; }
    public void setImagenUri(String imagenUri) { this.imagenUri = imagenUri; }
    public String getDescubreMasUrl() { return descubreMasUrl; }
    public void setDescubreMasUrl(String descubreMasUrl) { this.descubreMasUrl = descubreMasUrl; }
    public String getCodigoQr() { return codigoQr; }
    public void setCodigoQr(String codigoQr) { this.codigoQr = codigoQr; }
    public Capsula getCapsula() { return capsula; }
    public void setCapsula(Capsula capsula) { this.capsula = capsula; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
    public long getActualizadoEn() { return actualizadoEn; }
    public void setActualizadoEn(long actualizadoEn) { this.actualizadoEn = actualizadoEn; }
}
