package com.cookingplastic.triskeledu.progreso.security;

import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.EscaneoEnvio;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

// SEG-05: al iniciar sesión, ms-usuarios revisó con Key Attestation que la clave del teléfono vive en su chip de
// seguridad y pertenece a la app original, y la dejó en el token (claim "dispositivo"). La app firma cada escaneo
// con esa clave en el momento de hacerlo (también sin conexión); aquí se comprueba la firma.
// El texto firmado es el mismo que arma FirmaEscaneo.kt en la app
public final class FirmaEscaneo {
    private FirmaEscaneo() {
    }

    public static String textoFirmado(EscaneoEnvio e) {
        return String.join("|", e.id(), e.puntoId(), Long.toString(e.escaneadoEn()), Double.toString(e.latitud()),
                Double.toString(e.longitud()), e.codigoQr() == null ? "" : e.codigoQr(),
                Boolean.toString(Boolean.TRUE.equals(e.simulada())));
    }

    // dispositivo: la clave pública en Base64 (X.509); firma: ECDSA con SHA-256 en Base64
    public static boolean valida(EscaneoEnvio e, String dispositivo) {
        if (dispositivo == null || e.firma() == null) {
            return false;
        }
        try {
            PublicKey clave = KeyFactory.getInstance("EC")
                    .generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(dispositivo)));
            Signature verificador = Signature.getInstance("SHA256withECDSA");
            verificador.initVerify(clave);
            verificador.update(textoFirmado(e).getBytes(StandardCharsets.UTF_8));
            return verificador.verify(Base64.getDecoder().decode(e.firma()));
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            return false;
        }
    }
}
