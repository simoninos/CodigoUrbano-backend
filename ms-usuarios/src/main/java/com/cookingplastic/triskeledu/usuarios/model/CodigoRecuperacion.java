package com.cookingplastic.triskeledu.usuarios.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

// ACC-05: código de 6 dígitos para crear una contraseña nueva. Se guarda con hash (como una contraseña),
// vence en 15 minutos, sirve una sola vez y acepta 5 intentos
@Entity
@Table(name = "codigos_recuperacion", indexes = @Index(columnList = "usuarioId"))
public class CodigoRecuperacion {

    public static final int MAXIMO_INTENTOS = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 36)
    private String usuarioId;

    @Column(nullable = false, length = 72)
    private String codigoHash;

    private long expiraEn;
    private int intentos;
    private boolean usado;

    protected CodigoRecuperacion() {
    }

    public CodigoRecuperacion(String usuarioId, String codigoHash, long expiraEn) {
        this.usuarioId = usuarioId;
        this.codigoHash = codigoHash;
        this.expiraEn = expiraEn;
    }

    public boolean vigente(long ahora) {
        return !usado && ahora <= expiraEn && intentos < MAXIMO_INTENTOS;
    }

    public void sumarIntento() { intentos++; }
    public void marcarUsado() { usado = true; }

    public Long getId() { return id; }
    public String getUsuarioId() { return usuarioId; }
    public String getCodigoHash() { return codigoHash; }
    public long getExpiraEn() { return expiraEn; }
    public int getIntentos() { return intentos; }
    public boolean isUsado() { return usado; }
}
