package com.cookingplastic.triskeledu.usuarios.dto;

import com.cookingplastic.triskeledu.usuarios.model.Enums.EstadoSolicitud;
import com.cookingplastic.triskeledu.usuarios.model.Enums.Rol;
import com.cookingplastic.triskeledu.usuarios.model.Preferencias;
import com.cookingplastic.triskeledu.usuarios.model.Usuario;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

// Cuerpos de las peticiones y respuestas de ms-usuarios. Las validaciones y sus mensajes son los mismos
// de Validaciones.kt en la app (RN-18): así el error que devuelve el servidor se muestra tal cual bajo su campo
public final class UsuarioDtos {
    private UsuarioDtos() {
    }

    static final String PATRON_USERNAME = "^[A-Za-zÁÉÍÓÚÜÑáéíóúüñ0-9_]{3,20}$";
    static final String MSG_USERNAME = "Usa de 3 a 20 caracteres: letras, números o _";
    static final String PATRON_CORREO = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}$";
    static final String MSG_CORREO = "Ingresa un correo válido";
    static final String PATRON_CLAVE = "^(?=.*\\p{L})(?=.*\\d).{8,}$";
    static final String MSG_CLAVE = "Mínimo 8 caracteres, con letras y números";

    // ACC-02 y ACC-07. id es opcional: si la app ya creó la cuenta en Room, manda su UUID para que coincidan
    public record RegistroSolicitud(
            @Size(max = 36) String id,
            @NotNull(message = MSG_USERNAME) @Pattern(regexp = PATRON_USERNAME, message = MSG_USERNAME) String username,
            @NotBlank(message = MSG_CORREO) @Pattern(regexp = PATRON_CORREO, message = MSG_CORREO) String correo,
            @NotNull(message = MSG_CLAVE) @Pattern(regexp = PATRON_CLAVE, message = MSG_CLAVE) String clave,
            @NotNull(message = "Debes aceptar los términos") @AssertTrue(message = "Debes aceptar los términos") Boolean aceptaTerminos,
            @Size(max = 10) String terminosVersion,
            // Boolean y no boolean: Jackson 3 rechaza un primitivo que falta en el JSON
            Boolean quiereSerCreador) {

        public boolean pideSerCreador() {
            return Boolean.TRUE.equals(quiereSerCreador);
        }
    }

    // ACC-04: el login solo revisa que vengan los datos; si no calzan, responde 401 sin decir cuál falló (RN-19)
    // SEG-05: desafio y atestacion son opcionales; los manda la app para verificar el teléfono (Key Attestation)
    public record LoginSolicitud(
            @NotBlank(message = MSG_CORREO) String correo,
            @NotBlank(message = "Ingresa tu contraseña") String clave,
            @Size(max = 100) String desafio,
            @Size(max = 10) List<@Size(max = 8000) String> atestacion) {

        public LoginSolicitud(String correo, String clave) {
            this(correo, clave, null, null);
        }
    }

    // SEG-05: desafío de un solo uso para crear la clave del teléfono
    public record DesafioRespuesta(String desafio, long expiraEn) {
    }

    // ACC-05, paso 1
    public record RecuperarSolicitud(@NotBlank(message = MSG_CORREO) @Pattern(regexp = PATRON_CORREO, message = MSG_CORREO) String correo) {
    }

    // ACC-05, paso 2
    public record RestablecerSolicitud(
            @NotBlank(message = MSG_CORREO) String correo,
            @NotNull(message = "Código de 6 dígitos") @Pattern(regexp = "^\\d{6}$", message = "Código de 6 dígitos") String codigo,
            @NotNull(message = MSG_CLAVE) @Pattern(regexp = PATRON_CLAVE, message = MSG_CLAVE) String claveNueva) {
    }

    // PER-02
    public record PerfilSolicitud(
            @NotNull(message = MSG_USERNAME) @Pattern(regexp = PATRON_USERNAME, message = MSG_USERNAME) String username) {
    }

    // PER-02
    public record CambioClaveSolicitud(
            @NotBlank(message = "Ingresa tu contraseña actual") String claveActual,
            @NotNull(message = MSG_CLAVE) @Pattern(regexp = PATRON_CLAVE, message = MSG_CLAVE) String claveNueva) {
    }

    // ms-progreso pide los nombres para el ranking y los comentarios
    public record NombresSolicitud(@NotNull @Size(max = 500) List<String> ids) {
    }

    public record UsuarioRespuesta(String id, String username, String correo, Rol rol, String terminosVersion,
                                   long terminosAceptadosEn, long creadoEn, EstadoSolicitud solicitudCreador,
                                   Long solicitadoEn, Long solicitudResueltaEn) {
        public static UsuarioRespuesta desde(Usuario u) {
            return new UsuarioRespuesta(u.getId(), u.getUsername(), u.getCorreo(), u.getRol(), u.getTerminosVersion(),
                    u.getTerminosAceptadosEn(), u.getCreadoEn(), u.getSolicitudCreador(), u.getSolicitadoEn(),
                    u.getSolicitudResueltaEn());
        }
    }

    // Respuesta de registro e inicio de sesión. Con la cuenta en revisión (RN-29) no hay token: la app muestra P23
    public record SesionRespuesta(String token, Long expiraEn, boolean cuentaEnRevision, UsuarioRespuesta usuario) {
    }

    public record MensajeRespuesta(String mensaje) {
    }

    // PER-01. tema es el nombre de TemaApp (CLASICO, ...); nivelMaximoAlcanzado nunca baja (RN-33)
    public record PreferenciasDto(boolean temaNoche, boolean notifLugaresCercanos, boolean notifNuevasCapsulas,
                                  boolean seguirUbicacion, boolean mostrarBloqueados, boolean notifSolicitudes,
                                  boolean notifPuntosListos, boolean mostrarInactivos,
                                  @NotBlank @Size(max = 30) String tema,
                                  @Min(1) @Max(1000) int nivelMaximoAlcanzado) {
        public static PreferenciasDto desde(Preferencias p) {
            return new PreferenciasDto(p.isTemaNoche(), p.isNotifLugaresCercanos(), p.isNotifNuevasCapsulas(),
                    p.isSeguirUbicacion(), p.isMostrarBloqueados(), p.isNotifSolicitudes(), p.isNotifPuntosListos(),
                    p.isMostrarInactivos(), p.getTema(), p.getNivelMaximoAlcanzado());
        }
    }
}
