package com.cookingplastic.triskeledu.contenido.dto;

import com.cookingplastic.triskeledu.contenido.model.Capsula;
import com.cookingplastic.triskeledu.contenido.model.Enums.CategoriaCapsula;
import com.cookingplastic.triskeledu.contenido.model.Enums.EstadoCapsula;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class CapsulaDtos {
    private CapsulaDtos() {
    }

    // P18: lo que envía el creador. Mismas reglas que ValidacionCapsula de la app (RN-18, RN-25, RN-26)
    public record CapsulaSolicitud(
            @Size(max = 36) String id,
            @NotBlank(message = "El título es obligatorio") @Size(min = 3, max = 80, message = "El título es obligatorio") String titulo,
            @Size(max = 300, message = "Máximo 300 caracteres") String descripcion,
            @NotBlank(message = "Pega un enlace de Google Drive")
            // las dos formas que acepta EnlaceVideo.kt: /file/d/ID/... o ?id=ID
            @Pattern(regexp = "^https://drive\\.google\\.com/(file/d/[\\w-]+|(open|uc)\\?([^#]*&)?id=[\\w-]+).*$",
                    message = "Pega un enlace de Google Drive")
            @Size(max = 500) String urlStream,
            @NotNull(message = "Elige una categoría") CategoriaCapsula categoria,
            @NotNull @Min(value = 1, message = "La cápsula debe durar 3 minutos como máximo")
            @Max(value = 180, message = "La cápsula debe durar 3 minutos como máximo") Integer duracionSegundos
    ) {
    }

    public record CapsulaRespuesta(
            String id,
            String titulo,
            String descripcion,
            String urlStream,
            CategoriaCapsula categoria,
            int duracionSegundos,
            EstadoCapsula estado,
            String creadorId,
            long creadaEn,
            Long publicadaEn,
            // CRE-04: a qué punto está asociada, o null
            String puntoId
    ) {
        public static CapsulaRespuesta desde(Capsula c, String puntoId) {
            return new CapsulaRespuesta(c.getId(), c.getTitulo(), c.getDescripcion(), c.getUrlStream(), c.getCategoria(),
                    c.getDuracionSegundos(), c.getEstado(), c.getCreadorId(), c.getCreadaEn(), c.getPublicadaEn(), puntoId);
        }
    }
}
