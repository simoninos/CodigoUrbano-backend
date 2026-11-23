package com.cookingplastic.triskeledu.usuarios.exception;

import com.cookingplastic.triskeledu.usuarios.exception.Errores.ErrorDeCampo;
import com.cookingplastic.triskeledu.usuarios.exception.Errores.NoAutorizado;
import com.cookingplastic.triskeledu.usuarios.exception.Errores.NoEncontrado;
import org.springframework.dao.OptimisticLockingFailureException;
import com.cookingplastic.triskeledu.usuarios.exception.Errores.ReglaNegocio;
import com.cookingplastic.triskeledu.usuarios.exception.Errores.ServicioNoDisponible;
import com.cookingplastic.triskeledu.usuarios.exception.Errores.SinPermiso;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// Convierte cada error en una respuesta JSON con su código HTTP, para que la app muestre el mensaje (RNF-11)
@RestControllerAdvice
public class ManejadorErrores {

    @ExceptionHandler(NoAutorizado.class)
    ResponseEntity<RespuestaError> noAutorizado(NoAutorizado e) {
        return responder(HttpStatus.UNAUTHORIZED, e.getMessage(), Map.of());
    }

    @ExceptionHandler(ErrorDeCampo.class)
    ResponseEntity<RespuestaError> campo(ErrorDeCampo e) {
        HttpStatus estado = e.conflicto() ? HttpStatus.CONFLICT : HttpStatus.BAD_REQUEST;
        return responder(estado, e.getMessage(), Map.of(e.campo(), e.getMessage()));
    }

    // EXC-09: otro administrador respondió la misma solicitud un instante antes
    @ExceptionHandler(OptimisticLockingFailureException.class)
    ResponseEntity<RespuestaError> concurrencia(OptimisticLockingFailureException e) {
        return responder(HttpStatus.CONFLICT, "Esta solicitud ya fue respondida", Map.of());
    }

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
