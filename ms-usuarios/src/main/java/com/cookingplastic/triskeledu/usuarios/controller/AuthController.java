package com.cookingplastic.triskeledu.usuarios.controller;

import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.DesafioRespuesta;
import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.LoginSolicitud;
import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.MensajeRespuesta;
import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.RecuperarSolicitud;
import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.RegistroSolicitud;
import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.RestablecerSolicitud;
import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.SesionRespuesta;
import com.cookingplastic.triskeledu.usuarios.service.CuentaService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Rutas públicas (sin token): crear cuenta, iniciar sesión y recuperar la contraseña
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final CuentaService cuentas;

    public AuthController(CuentaService cuentas) {
        this.cuentas = cuentas;
    }

    // ACC-02 y ACC-07: 201 con el token, o sin token si pidió ser creador (cuentaEnRevision = true)
    @PostMapping("/registro")
    public ResponseEntity<SesionRespuesta> registrar(@Valid @RequestBody RegistroSolicitud solicitud) {
        SesionRespuesta sesion = cuentas.registrar(solicitud);
        return ResponseEntity.created(URI.create("/api/usuarios/" + sesion.usuario().id())).body(sesion);
    }

    // ACC-04: 200 con el token; 401 "Correo o contraseña incorrectos" (RN-19).
    // También sirve para consultar la solicitud de creador: mientras siga pendiente vuelve sin token (RN-29)
    @PostMapping("/login")
    public SesionRespuesta iniciarSesion(@Valid @RequestBody LoginSolicitud solicitud) {
        return cuentas.iniciarSesion(solicitud);
    }

    // SEG-05: desafío de un solo uso (5 minutos) para la Key Attestation del inicio de sesión
    @GetMapping("/desafio")
    public DesafioRespuesta desafio() {
        var d = cuentas.nuevoDesafio();
        return new DesafioRespuesta(d.desafio(), d.expiraEn());
    }

    // ACC-05 paso 1: siempre 202, exista o no la cuenta
    @PostMapping("/recuperar")
    public ResponseEntity<MensajeRespuesta> recuperar(@Valid @RequestBody RecuperarSolicitud solicitud) {
        cuentas.pedirCodigo(solicitud.correo());
        return ResponseEntity.accepted().body(new MensajeRespuesta("Si el correo está registrado, te enviamos un código de 6 dígitos"));
    }

    // ACC-05 paso 2: 204, o 400 "El código no es válido o ya venció"
    @PostMapping("/restablecer")
    public ResponseEntity<Void> restablecer(@Valid @RequestBody RestablecerSolicitud solicitud) {
        cuentas.restablecer(solicitud);
        return ResponseEntity.noContent().build();
    }
}
