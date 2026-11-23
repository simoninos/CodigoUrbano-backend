package com.cookingplastic.triskeledu.usuarios.model;

import com.cookingplastic.triskeledu.usuarios.model.Enums.EstadoSolicitud;
import com.cookingplastic.triskeledu.usuarios.model.Enums.Rol;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

// Tabla usuarios del ERS (diccionario de datos), con los mismos campos que Usuario.kt.
// Diferencia: el backend guarda su propio hash bcrypt; el hash PBKDF2 y la sal del teléfono no se copian
@Entity
@Table(name = "usuarios")
public class Usuario {

    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false, unique = true, length = 20)
    private String username;

    @Column(nullable = false, unique = true, length = 120)
    private String correo;

    @Column(nullable = false, length = 72)
    private String claveHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Rol rol = Rol.CLIENTE;

    @Column(nullable = false, length = 10)
    private String terminosVersion;

    private long terminosAceptadosEn;

    private long creadoEn;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private EstadoSolicitud solicitudCreador;

    private Long solicitadoEn;
    private Long solicitudResueltaEn;

    @Column(length = 36)
    private String solicitudResueltaPor;

    // EXC-09: si dos administradores responden la misma solicitud a la vez, el segundo choca con la versión
    @Version
    private long version;

    public boolean enRevision() {
        return solicitudCreador == EstadoSolicitud.PENDIENTE;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getCorreo() { return correo; }
    public void setCorreo(String correo) { this.correo = correo; }
    public String getClaveHash() { return claveHash; }
    public void setClaveHash(String claveHash) { this.claveHash = claveHash; }
    public Rol getRol() { return rol; }
    public void setRol(Rol rol) { this.rol = rol; }
    public String getTerminosVersion() { return terminosVersion; }
    public void setTerminosVersion(String terminosVersion) { this.terminosVersion = terminosVersion; }
    public long getTerminosAceptadosEn() { return terminosAceptadosEn; }
    public void setTerminosAceptadosEn(long terminosAceptadosEn) { this.terminosAceptadosEn = terminosAceptadosEn; }
    public long getCreadoEn() { return creadoEn; }
    public void setCreadoEn(long creadoEn) { this.creadoEn = creadoEn; }
    public EstadoSolicitud getSolicitudCreador() { return solicitudCreador; }
    public void setSolicitudCreador(EstadoSolicitud solicitudCreador) { this.solicitudCreador = solicitudCreador; }
    public Long getSolicitadoEn() { return solicitadoEn; }
    public void setSolicitadoEn(Long solicitadoEn) { this.solicitadoEn = solicitadoEn; }
    public Long getSolicitudResueltaEn() { return solicitudResueltaEn; }
    public void setSolicitudResueltaEn(Long solicitudResueltaEn) { this.solicitudResueltaEn = solicitudResueltaEn; }
    public String getSolicitudResueltaPor() { return solicitudResueltaPor; }
    public void setSolicitudResueltaPor(String solicitudResueltaPor) { this.solicitudResueltaPor = solicitudResueltaPor; }
    public long getVersion() { return version; }
}
