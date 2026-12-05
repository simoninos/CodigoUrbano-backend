package com.cookingplastic.triskeledu.contenido.exception;

import com.cookingplastic.triskeledu.contenido.exception.Errores.DatoInvalido;
import com.cookingplastic.triskeledu.contenido.exception.Errores.NoEncontrado;
import com.cookingplastic.triskeledu.contenido.exception.Errores.ReglaNegocio;
import com.cookingplastic.triskeledu.contenido.exception.Errores.ServicioNoDisponible;
import com.cookingplastic.triskeledu.contenido.exception.Errores.SinPermiso;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

// Convierte cada error en una respuesta JSON con su código HTTP, para que la app muestre el mensaje (RNF-11)
@RestControllerAdvice
public class ManejadorErrores {

    // Formato de todos los errores: {"error": "...", "campos": {"nombre": "El nombre es obligatorio"}}
    public record RespuestaError(String error, Map<String, String> campos) {
    }

    // 400: el cuerpo no cumple las validaciones (@Valid). Devuelve el mensaje de cada campo, como la app (RN-18)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<RespuestaError> validacion(MethodArgumentNotValidException e) {
        Map<String, String> campos = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors().forEach(f -> campos.putIfAbsent(f.getField(), f.getDefaultMessage()));
        return responder(HttpStatus.BAD_REQUEST, "Revisa los datos enviados", campos);
    }

    // 400: JSON mal formado o con un tipo incompatible (por ejemplo, un tipo de punto que no existe)
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<RespuestaError> jsonInvalido(HttpMessageNotReadableException e) {
        return responder(HttpStatus.BAD_REQUEST, "El cuerpo de la petición no es un JSON válido", Map.of());
    }

    @ExceptionHandler(DatoInvalido.class)
    ResponseEntity<RespuestaError> datoInvalido(DatoInvalido e) {
        return responder(HttpStatus.BAD_REQUEST, e.getMessage(), Map.of());
    }

    // 400: la subida de imagen no trae la parte "archivo"
    @ExceptionHandler(MissingServletRequestPartException.class)
    ResponseEntity<RespuestaError> faltaArchivo(MissingServletRequestPartException e) {
        return responder(HttpStatus.BAD_REQUEST, "Falta la imagen", Map.of());
    }

    // 413: la imagen supera spring.servlet.multipart.max-file-size
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<RespuestaError> muyGrande(MaxUploadSizeExceededException e) {
        return responder(HttpStatus.CONTENT_TOO_LARGE, "La imagen pesa más de 5 MB", Map.of());
    }

    @ExceptionHandler(NoEncontrado.class)
    ResponseEntity<RespuestaError> noEncontrado(NoEncontrado e) {
        return responder(HttpStatus.NOT_FOUND, e.getMessage(), Map.of());
    }

    @ExceptionHandler(SinPermiso.class)
    ResponseEntity<RespuestaError> sinPermiso(SinPermiso e) {
        return responder(HttpStatus.FORBIDDEN, e.getMessage(), Map.of());
    }

    @ExceptionHandler(ReglaNegocio.class)
    ResponseEntity<RespuestaError> regla(ReglaNegocio e) {
        return responder(HttpStatus.CONFLICT, e.getMessage(), Map.of());
    }

    // 409: una restricción UNIQUE de la base (por ejemplo, dos administradores guardando el mismo QR a la vez)
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<RespuestaError> integridad(DataIntegrityViolationException e) {
        return responder(HttpStatus.CONFLICT, "El dato ya existe o choca con otro registro", Map.of());
    }

    @ExceptionHandler(ServicioNoDisponible.class)
    ResponseEntity<RespuestaError> noDisponible(ServicioNoDisponible e) {
        return responder(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage(), Map.of());
    }

    private ResponseEntity<RespuestaError> responder(HttpStatus estado, String mensaje, Map<String, String> campos) {
        return ResponseEntity.status(estado).body(new RespuestaError(mensaje, campos));
    }
}
