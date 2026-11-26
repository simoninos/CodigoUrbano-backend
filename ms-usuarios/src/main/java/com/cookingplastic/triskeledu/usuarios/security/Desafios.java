package com.cookingplastic.triskeledu.usuarios.security;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

// SEG-05: el desafío de un solo uso para Key Attestation. La app lo pide justo antes de iniciar sesión y crea su
// clave atada a él; así una cadena de certificados vieja (copiada de otro inicio de sesión) no sirve.
// Vive en memoria 5 minutos: si el servicio se reinicia, la app pide otro
@Component
public class Desafios {

    private static final Duration VIGENCIA = Duration.ofMinutes(5);
    private final Map<String, Long> vigentes = new ConcurrentHashMap<>();
    private final SecureRandom azar = new SecureRandom();
    private final Clock reloj;

    public Desafios(Clock reloj) {
        this.reloj = reloj;
    }

    public record Emitido(String desafio, long expiraEn) {
    }

    public Emitido emitir() {
        long ahora = reloj.millis();
        vigentes.values().removeIf(expira -> expira < ahora);
        byte[] bytes = new byte[32];
        azar.nextBytes(bytes);
        String desafio = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        long expira = ahora + VIGENCIA.toMillis();
        vigentes.put(desafio, expira);
        return new Emitido(desafio, expira);
    }

    // true una sola vez por desafío, y solo si no venció
    public boolean consumir(String desafio) {
        if (desafio == null) {
            return false;
        }
        Long expira = vigentes.remove(desafio);
        return expira != null && expira >= reloj.millis();
    }
}
