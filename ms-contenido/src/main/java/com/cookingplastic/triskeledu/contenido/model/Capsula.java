package com.cookingplastic.triskeledu.contenido.model;

import com.cookingplastic.triskeledu.contenido.model.Enums.CategoriaCapsula;
import com.cookingplastic.triskeledu.contenido.model.Enums.EstadoCapsula;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// Cápsula de video (tabla capsulas). Mismos campos que Capsula.kt de la app.
// El id es un UUID generado en el teléfono: así lo creado sin conexión conserva su id al sincronizar.
@Entity
@Table(name = "capsulas")
public class Capsula {

    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false, length = 80)
    private String titulo;

    @Column(length = 300)
    private String descripcion;

    // enlace de Google Drive (RN-26); null solo en los datos de prueba (RN-35)
    @Column(length = 500)
    private String urlStream;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CategoriaCapsula categoria;

    @Column(nullable = false)
    private int duracionSegundos;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoCapsula estado = EstadoCapsula.BORRADOR;

    // id del usuario creador (vive en ms-usuarios: no hay clave foránea entre servicios)
    @Column(nullable = false, length = 36)
    private String creadorId;

    @Column(nullable = false)
    private long creadaEn;

    private Long publicadaEn;

    // RN-35: las cápsulas de la carga inicial sirven para activar un punto aunque no tengan enlace
    @Column(nullable = false)
    private boolean dePrueba = false;

    public boolean tieneEnlace() {
        return urlStream != null && !urlStream.isBlank();
    }

    // RN-14: para activar un punto, su cápsula debe estar PUBLICADA y tener enlace
    public boolean sirveParaActivar() {
        return estado == EstadoCapsula.PUBLICADA && (tieneEnlace() || dePrueba);
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public String getUrlStream() { return urlStream; }
    public void setUrlStream(String urlStream) { this.urlStream = urlStream; }
    public CategoriaCapsula getCategoria() { return categoria; }
    public void setCategoria(CategoriaCapsula categoria) { this.categoria = categoria; }
    public int getDuracionSegundos() { return duracionSegundos; }
    public void setDuracionSegundos(int duracionSegundos) { this.duracionSegundos = duracionSegundos; }
    public EstadoCapsula getEstado() { return estado; }
    public void setEstado(EstadoCapsula estado) { this.estado = estado; }
    public String getCreadorId() { return creadorId; }
    public void setCreadorId(String creadorId) { this.creadorId = creadorId; }
    public long getCreadaEn() { return creadaEn; }
    public void setCreadaEn(long creadaEn) { this.creadaEn = creadaEn; }
    public Long getPublicadaEn() { return publicadaEn; }
    public void setPublicadaEn(Long publicadaEn) { this.publicadaEn = publicadaEn; }
    public boolean isDePrueba() { return dePrueba; }
    public void setDePrueba(boolean dePrueba) { this.dePrueba = dePrueba; }
}
