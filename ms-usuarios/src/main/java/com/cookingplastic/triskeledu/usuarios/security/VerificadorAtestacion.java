package com.cookingplastic.triskeledu.usuarios.security;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import org.bouncycastle.asn1.ASN1Boolean;
import org.bouncycastle.asn1.ASN1Encodable;
import org.bouncycastle.asn1.ASN1Enumerated;
import org.bouncycastle.asn1.ASN1OctetString;
import org.bouncycastle.asn1.ASN1Primitive;
import org.bouncycastle.asn1.ASN1Sequence;
import org.bouncycastle.asn1.ASN1Set;
import org.bouncycastle.asn1.ASN1TaggedObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

// SEG-05: Key Attestation. Al iniciar sesión, la app crea una clave en el chip de seguridad del teléfono, atada al
// desafío que le dio este servicio, y manda la cadena de certificados de esa clave. Android la firma desde el chip
// hasta una raíz de Google, y el primer certificado describe la clave: quién la pidió (paquete y certificado de firma
// del APK) y en qué estado estaba el teléfono (arranque verificado, bootloader bloqueado).
// Se revisa todo eso; si cuadra, la clave pública del teléfono va en el token y ms-progreso revisa con ella la
// firma de cada escaneo. Formato de la extensión: https://source.android.com/docs/security/features/keystore/attestation
@Component
public class VerificadorAtestacion {

    // Resultado: si pasó, la clave pública del teléfono (Base64 de X.509); si no, el motivo
    public record Resultado(boolean verificada, String clavePublica, String motivo) {
        static Resultado rechazo(String motivo) {
            return new Resultado(false, null, motivo);
        }
    }

    static final String OID_ATESTACION = "1.3.6.1.4.1.11129.2.1.17";
    // etiquetas de AuthorizationList
    private static final int ROOT_OF_TRUST = 704;
    private static final int ATTESTATION_APPLICATION_ID = 709;
    // SecurityLevel: 0 = Software (sin chip), 1 = TrustedEnvironment, 2 = StrongBox
    private static final int NIVEL_SOFTWARE = 0;
    private static final int ARRANQUE_VERIFICADO = 0;

    private final List<X509Certificate> raices;
    private final String paquete;
    private final List<byte[]> firmasApp;

    @Autowired
    public VerificadorAtestacion(@Value("${triskeledu.integridad.raices:classpath:atestacion/raices-google.pem}") Resource raices,
                                 @Value("${triskeledu.integridad.paquete:com.cookingplastic.triskeledu}") String paquete,
                                 @Value("${triskeledu.integridad.firma-app}") String firmasApp) throws IOException {
        try (InputStream entrada = raices.getInputStream()) {
            this.raices = leerRaices(entrada);
        }
        this.paquete = paquete;
        this.firmasApp = Arrays.stream(firmasApp.split(",")).map(String::trim).filter(s -> !s.isEmpty())
                .map(s -> HexFormat.of().parseHex(s.replace(":", "").toLowerCase())).toList();
    }

    // Para las pruebas: raíces de prueba en vez de las de Google
    VerificadorAtestacion(List<X509Certificate> raices, String paquete, List<byte[]> firmasApp) {
        this.raices = raices;
        this.paquete = paquete;
        this.firmasApp = firmasApp;
    }

    private static List<X509Certificate> leerRaices(InputStream entrada) throws IOException {
        try {
            List<X509Certificate> lista = new ArrayList<>();
            CertificateFactory.getInstance("X.509").generateCertificates(entrada).forEach(c -> lista.add((X509Certificate) c));
            return lista;
        } catch (GeneralSecurityException e) {
            throw new IOException("No se pudieron leer las raíces de Key Attestation", e);
        }
    }

    // cadena: los certificados en Base64 (DER), del de la clave hasta la raíz, como los entrega Android
    public Resultado verificar(List<String> cadenaBase64, String desafio) {
        if (cadenaBase64 == null || cadenaBase64.size() < 2 || desafio == null) {
            return Resultado.rechazo("Sin atestación");
        }
        List<X509Certificate> cadena;
        try {
            CertificateFactory fabrica = CertificateFactory.getInstance("X.509");
            cadena = new ArrayList<>();
            for (String c : cadenaBase64) {
                cadena.add((X509Certificate) fabrica.generateCertificate(new ByteArrayInputStream(Base64.getDecoder().decode(c))));
            }
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            return Resultado.rechazo("Certificados ilegibles");
        }

        // 1. cada certificado firmado por el siguiente, y el último por una raíz de Google
        try {
            for (int i = 0; i < cadena.size() - 1; i++) {
                cadena.get(i).verify(cadena.get(i + 1).getPublicKey());
            }
        } catch (GeneralSecurityException e) {
            return Resultado.rechazo("La cadena no está bien firmada");
        }
        X509Certificate ultimo = cadena.get(cadena.size() - 1);
        boolean deGoogle = raices.stream().anyMatch(r -> Arrays.equals(r.getPublicKey().getEncoded(), ultimo.getPublicKey().getEncoded()));
        if (!deGoogle) {
            return Resultado.rechazo("La cadena no termina en una raíz de Google");
        }

        // 2. la descripción de la clave, en el primer certificado
        X509Certificate hoja = cadena.get(0);
        byte[] extension = hoja.getExtensionValue(OID_ATESTACION);
        if (extension == null) {
            return Resultado.rechazo("El certificado no trae la extensión de atestación");
        }
        try {
            ASN1Sequence descripcion = ASN1Sequence.getInstance(ASN1OctetString.getInstance(extension).getOctets());
            int nivel = ASN1Enumerated.getInstance(descripcion.getObjectAt(1)).intValueExact();
            byte[] desafioFirmado = ASN1OctetString.getInstance(descripcion.getObjectAt(4)).getOctets();
            ASN1Sequence software = ASN1Sequence.getInstance(descripcion.getObjectAt(6));
            ASN1Sequence hardware = ASN1Sequence.getInstance(descripcion.getObjectAt(7));

            if (!Arrays.equals(desafioFirmado, desafio.getBytes(StandardCharsets.UTF_8))) {
                return Resultado.rechazo("El desafío no coincide");
            }
            if (nivel == NIVEL_SOFTWARE) {
                return Resultado.rechazo("La clave no está en un chip de seguridad");
            }
            // 3. teléfono con el arranque verificado y el bootloader bloqueado (sin root)
            Optional<ASN1Encodable> raizConfianza = etiqueta(hardware, ROOT_OF_TRUST);
            if (raizConfianza.isEmpty()) {
                return Resultado.rechazo("Falta el estado del arranque");
            }
            ASN1Sequence rot = ASN1Sequence.getInstance(raizConfianza.get());
            boolean bloqueado = ASN1Boolean.getInstance(rot.getObjectAt(1)).isTrue();
            int arranque = ASN1Enumerated.getInstance(rot.getObjectAt(2)).intValueExact();
            if (!bloqueado || arranque != ARRANQUE_VERIFICADO) {
                return Resultado.rechazo("El teléfono no tiene el arranque verificado");
            }
            // 4. la app que pidió la clave: este paquete, firmado con el certificado del APK de la entrega
            Optional<ASN1Encodable> app = etiqueta(software, ATTESTATION_APPLICATION_ID).or(() -> etiqueta(hardware, ATTESTATION_APPLICATION_ID));
            if (app.isEmpty()) {
                return Resultado.rechazo("Falta la app que pidió la clave");
            }
            ASN1Sequence idApp = ASN1Sequence.getInstance(ASN1OctetString.getInstance(app.get()).getOctets());
            boolean paqueteCorrecto = false;
            for (ASN1Encodable info : ASN1Set.getInstance(idApp.getObjectAt(0))) {
                String nombre = new String(ASN1OctetString.getInstance(ASN1Sequence.getInstance(info).getObjectAt(0)).getOctets(), StandardCharsets.UTF_8);
                paqueteCorrecto |= nombre.equals(paquete);
            }
            if (!paqueteCorrecto) {
                return Resultado.rechazo("La clave no es de esta app");
            }
            boolean firmaCorrecta = false;
            for (ASN1Encodable digest : ASN1Set.getInstance(idApp.getObjectAt(1))) {
                byte[] d = ASN1OctetString.getInstance(digest).getOctets();
                firmaCorrecta |= firmasApp.stream().anyMatch(f -> Arrays.equals(f, d));
            }
            if (!firmaCorrecta) {
                return Resultado.rechazo("La app no está firmada con el certificado original");
            }
        } catch (RuntimeException e) {
            return Resultado.rechazo("La extensión de atestación no se pudo leer");
        }
        return new Resultado(true, Base64.getEncoder().encodeToString(hoja.getPublicKey().getEncoded()), null);
    }

    // el valor de [etiqueta] EXPLICIT dentro de una AuthorizationList
    private static Optional<ASN1Encodable> etiqueta(ASN1Sequence lista, int numero) {
        for (ASN1Encodable e : lista) {
            ASN1Primitive p = e.toASN1Primitive();
            if (p instanceof ASN1TaggedObject t && t.getTagNo() == numero) {
                return Optional.of(t.getExplicitBaseObject());
            }
        }
        return Optional.empty();
    }
}
