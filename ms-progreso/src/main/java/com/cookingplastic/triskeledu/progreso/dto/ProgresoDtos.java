package com.cookingplastic.triskeledu.progreso.dto;

import com.cookingplastic.triskeledu.progreso.model.Comentario;
import com.cookingplastic.triskeledu.progreso.model.Enums.MotivoRechazo;
import com.cookingplastic.triskeledu.progreso.model.Enums.Periodo;
import com.cookingplastic.triskeledu.progreso.model.ProgresoPunto;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

// Cuerpos de las peticiones y respuestas de ms-progreso. Los nombres son los de ProgresoPunto.kt y Comentario.kt
public final class ProgresoDtos {
    private ProgresoDtos() {
    }

    // ESC-02: una fila de progreso_puntos enviada por el teléfono. El usuario sale del token, no del cuerpo,
    // y los puntos los calcula el servidor: no se confía en los que mande el teléfono (BKD-05)
    public record EscaneoEnvio(
            @NotBlank @Size(max = 36) String id,
            @NotBlank @Size(max = 36) String puntoId,
            @NotNull Long escaneadoEn,
            @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitud,
            @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitud,
            Double altitud,
            Long capsulaVistaEn,
            Long selfieEn,
            @Size(max = 500) String selfieUri) {
    }

    // BKD-06: un comentario escrito sin conexión
    public record ComentarioEnvio(
            @NotBlank @Size(max = 36) String id,
            @NotBlank @Size(max = 36) String puntoId,
            @NotNull @Size(max = 2000) String texto,
            @NotNull Long creadoEn) {
    }

    // RespuestaRegistro de ServidorApi.kt: aceptado, o rechazado con su motivo (EXC-08)
    public record RespuestaRegistro(String id, boolean aceptado, MotivoRechazo motivo) {
        public static RespuestaRegistro aceptado(String id) {
            return new RespuestaRegistro(id, true, null);
        }

        public static RespuestaRegistro rechazado(String id, MotivoRechazo motivo) {
            return new RespuestaRegistro(id, false, motivo);
        }
    }

    public record ProgresoRespuesta(String id, String usuarioId, String puntoId, long escaneadoEn, double latitud,
                                    double longitud, double altitud, int puntosEscaneo, Long capsulaVistaEn,
                                    int puntosCapsula, String selfieUri, Long selfieEn, int puntosSelfie,
                                    int puntosTotales) {
        public static ProgresoRespuesta desde(ProgresoPunto p) {
            return new ProgresoRespuesta(p.getId(), p.getUsuarioId(), p.getPuntoId(), p.getEscaneadoEn(),
                    p.getEscaneoLatitud(), p.getEscaneoLongitud(), p.getEscaneoAltitud(), p.getPuntosEscaneo(),
                    p.getCapsulaVistaEn(), p.getPuntosCapsula(), p.getSelfieUri(), p.getSelfieEn(),
                    p.getPuntosSelfie(), p.puntosTotales());
        }
    }

    public record ComentarioRespuesta(String id, String usuarioId, String username, String puntoId, String texto,
                                      long creadoEn) {
        public static ComentarioRespuesta desde(Comentario c, String username) {
            return new ComentarioRespuesta(c.getId(), c.getUsuarioId(), username, c.getPuntoId(), c.getTexto(),
                    c.getCreadoEn());
        }
    }

    public record ExisteRespuesta(boolean existe) {
    }

    public record VistasRespuesta(String puntoId, long vistas) {
    }

    // LUG-06 (P20): posición con empates (dos con los mismos puntos comparten posición)
    public record FilaRanking(int posicion, String usuarioId, String username, int puntos) {
    }

    // miPosicion aparece aunque el usuario no esté entre los primeros; null si todavía no suma puntos
    public record RankingRespuesta(Periodo periodo, List<FilaRanking> filas, FilaRanking miPosicion) {
    }
}
