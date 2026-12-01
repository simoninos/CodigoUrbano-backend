package com.cookingplastic.triskeledu.progreso.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

// SEG-03: el QR impreso es "TRISKEL-PI-001.<firma>". La firma es HMAC-SHA256 del código con una clave que solo
// tienen ms-contenido (que la genera) y ms-progreso (que la revisa); sin ella no se puede inventar el QR de un lugar.
// La misma clase está en ms-contenido: si se cambia una, hay que cambiar la otra
public final class FirmaQr {

    // 16 caracteres de Base64 son 96 bits: imposible de adivinar y el QR sigue siendo chico
    static final int LARGO_FIRMA = 16;
    private final SecretKeySpec clave;

    public FirmaQr(String secreto) {
        this.clave = new SecretKeySpec(secreto.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    public String firmar(String codigo) {
        return codigo + "." + firma(codigo);
    }

    // el código sin la firma si la firma es correcta; vacío si falta o no coincide
    public Optional<String> verificar(String leido) {
        if (leido == null) {
            return Optional.empty();
        }
        int punto = leido.lastIndexOf('.');
        if (punto <= 0) {
            return Optional.empty();
        }
        String codigo = leido.substring(0, punto);
        byte[] esperada = firma(codigo).getBytes(StandardCharsets.UTF_8);
        byte[] recibida = leido.substring(punto + 1).getBytes(StandardCharsets.UTF_8);
        // comparación de tiempo constante: no revela cuántos caracteres acertó
        return MessageDigest.isEqual(esperada, recibida) ? Optional.of(codigo) : Optional.empty();
    }

    // el código del lugar sin la firma, haya o no firma (lo que guarda la base)
    public static String sinFirma(String codigo) {
        if (codigo == null) {
            return null;
        }
        int punto = codigo.lastIndexOf('.');
        return punto > 0 ? codigo.substring(0, punto) : codigo;
    }

    private String firma(String codigo) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(clave);
            byte[] hmac = mac.doFinal(codigo.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hmac).substring(0, LARGO_FIRMA);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 no disponible", e);
        }
    }
}
