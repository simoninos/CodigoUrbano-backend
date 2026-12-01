package com.cookingplastic.triskeledu.usuarios.security;

import com.cookingplastic.triskeledu.usuarios.model.Usuario;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

// Arma el token del contrato (Backend/README.md, sección Token): sub = id, rol, username y vencimiento.
// EXC-07: al vencer, la app pide iniciar sesión de nuevo
@Component
public class GeneradorToken {

    public record TokenEmitido(String valor, long expiraEn) {
    }

    private final JwtEncoder codificador;
    private final Duration vigencia;

    public GeneradorToken(JwtEncoder codificador, @Value("${triskeledu.jwt.horas:12}") long horas) {
        this.codificador = codificador;
        this.vigencia = Duration.ofHours(horas);
    }

    public TokenEmitido emitir(Usuario usuario) {
        return emitir(usuario, null);
    }

    // SEG-05: dispositivo es la clave pública del teléfono que pasó Key Attestation; ms-progreso revisa con ella
    // la firma de cada escaneo. null si el teléfono no se verificó
    public TokenEmitido emitir(Usuario usuario, String dispositivo) {
        Instant ahora = Instant.now();
        Instant expira = ahora.plus(vigencia);
        JwtClaimsSet.Builder constructor = JwtClaimsSet.builder()
                .issuer("ms-usuarios")
                .subject(usuario.getId())
                .claim("rol", usuario.getRol().name())
                .claim("username", usuario.getUsername())
                .issuedAt(ahora)
                .expiresAt(expira);
        if (dispositivo != null) {
            constructor.claim("dispositivo", dispositivo);
        }
        JwtClaimsSet datos = constructor.build();
        JwsHeader cabecera = JwsHeader.with(MacAlgorithm.HS256).build();
        String valor = codificador.encode(JwtEncoderParameters.from(cabecera, datos)).getTokenValue();
        return new TokenEmitido(valor, expira.toEpochMilli());
    }
}
