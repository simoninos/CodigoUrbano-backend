package com.cookingplastic.triskeledu.contenido.dto;

import com.cookingplastic.triskeledu.contenido.model.Enums.EstadoAdminPunto;
import com.cookingplastic.triskeledu.contenido.model.Enums.TipoPuntoInteres;
import com.cookingplastic.triskeledu.contenido.model.PuntoInteres;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// DTO: lo que viaja por la red. Separa el contrato de la API de la entidad JPA (no expone la relación con Capsula).
public final class PuntoDtos {
    private PuntoDtos() {
    }

    // Lo que envía la app al crear o editar un punto (P10). Mismas reglas que Validaciones.kt (RN-18):
    // el backend vuelve a validar porque no puede confiar solo en el cliente
    public record PuntoSolicitud(
            // opcional al crear: el teléfono suele enviar su UUID para que lo creado sin conexión no se duplique
            @Size(max = 36) String id,
            @NotBlank(message = "El nombre es obligatorio") @Size(min = 3, max = 80, message = "El nombre es obligatorio") String nombre,
            @Size(max = 500, message = "Máximo 500 caracteres") String descripcion,
            @NotNull(message = "Elige un tipo") TipoPuntoInteres tipo,
            @NotNull(message = "Elige la ubicación del punto") @DecimalMin(value = "-90", message = "Latitud fuera de rango") @DecimalMax(value = "90", message = "Latitud fuera de rango") Double latitud,
            @NotNull(message = "Elige la ubicación del punto") @DecimalMin(value = "-180", message = "Longitud fuera de rango") @DecimalMax(value = "180", message = "Longitud fuera de rango") Double longitud,
            @NotNull(message = "La altitud debe ser un número") Double altitud,
            @NotBlank(message = "Agrega una imagen del punto") @Size(max = 500) String imagenUri,
            @Pattern(regexp = "^$|^https://.+", message = "Ingresa un enlace válido") @Size(max = 500) String descubreMasUrl,
            // opcional: si no viene, el servidor genera el siguiente TRISKEL-PI-NNN
            @Size(max = 40) String codigoQr,
            // ADM-07: cápsula publicada y libre; null = Sin cápsula (RN-22)
            @Size(max = 36) String capsulaId
    ) {
    }

    // ADM-09: el interruptor Activo
    public record ActivoSolicitud(@NotNull Boolean activo) {
    }

    // CRE-08 y ADM-07: asociar una cápsula a un punto
    public record AsociarSolicitud(@NotBlank String capsulaId) {
    }

    // Lo que responde el servicio: los campos de PuntoInteres.kt más el estado calculado (RN-27)
    public record PuntoRespuesta(
            String id,
            String nombre,
            String descripcion,
            TipoPuntoInteres tipo,
            double latitud,
            double longitud,
            double altitud,
            String imagenUri,
            String descubreMasUrl,
            String codigoQr,
            String capsulaId,
            boolean activo,
            long actualizadoEn,
            EstadoAdminPunto estado
    ) {
        public static PuntoRespuesta desde(PuntoInteres p) {
            return desde(p, p.getCodigoQr());
        }

        // SEG-03: codigoQr es el que ve quien pregunta: firmado (el que se imprime) o solo el código
        public static PuntoRespuesta desde(PuntoInteres p, String codigoQr) {
            return new PuntoRespuesta(p.getId(), p.getNombre(), p.getDescripcion(), p.getTipo(), p.getLatitud(),
                    p.getLongitud(), p.getAltitud(), p.getImagenUri(), p.getDescubreMasUrl(), codigoQr,
                    p.getCapsula() == null ? null : p.getCapsula().getId(), p.isActivo(), p.getActualizadoEn(), p.estado());
        }
    }
}
