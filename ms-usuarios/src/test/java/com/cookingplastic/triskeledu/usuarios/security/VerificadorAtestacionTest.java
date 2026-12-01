package com.cookingplastic.triskeledu.usuarios.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import org.bouncycastle.asn1.ASN1Encodable;
import org.bouncycastle.asn1.ASN1ObjectIdentifier;
import org.bouncycastle.asn1.ASN1Boolean;
import org.bouncycastle.asn1.ASN1Enumerated;
import org.bouncycastle.asn1.ASN1Integer;
import org.bouncycastle.asn1.DEROctetString;
import org.bouncycastle.asn1.DERSequence;
import org.bouncycastle.asn1.DERSet;
import org.bouncycastle.asn1.DERTaggedObject;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

// SEG-05: cadenas de Key Attestation armadas en la prueba, con una raíz propia en lugar de la de Google.
// Cada prueba cambia un solo dato para ver que ese rechazo funciona
class VerificadorAtestacionTest {

    private static final String PAQUETE = "com.cookingplastic.triskeledu";
    private static final byte[] FIRMA_APK = HexFormat.of().parseHex("2b04a4bca44b3e90d149b1546194a2fc536ee56f1d8aaadcb375860cd9bb705d");
    private static final String DESAFIO = "desafio-de-prueba";

    private final KeyPair raiz = claves();
    private final KeyPair telefono = claves();
    private final X509Certificate certRaiz = certificado("CN=Raiz de prueba", raiz, raiz, null);
    private final VerificadorAtestacion verificador = new VerificadorAtestacion(List.of(certRaiz), PAQUETE, List.of(FIRMA_APK));

    // los datos que describe el certificado de la clave; cada prueba cambia uno
    private record Datos(int nivel, String desafio, boolean bloqueado, int arranque, String paquete, byte[] firma) {
        static Datos buenos() {
            return new Datos(1, DESAFIO, true, 0, PAQUETE, FIRMA_APK);
        }
    }

    private static KeyPair claves() {
        try {
            KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
            g.initialize(new ECGenParameterSpec("secp256r1"));
            return g.generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static X509Certificate certificado(String nombre, KeyPair sujeto, KeyPair emisor, ASN1Encodable atestacion) {
        try {
            var c = new JcaX509v3CertificateBuilder(new X500Name("CN=Raiz de prueba"), BigInteger.valueOf(System.nanoTime()),
                    new Date(0), new Date(4_102_444_800_000L), new X500Name(nombre), sujeto.getPublic());
            if (atestacion != null) {
                c.addExtension(new ASN1ObjectIdentifier(VerificadorAtestacion.OID_ATESTACION), false, atestacion);
            }
            return new JcaX509CertificateConverter().getCertificate(
                    c.build(new JcaContentSignerBuilder("SHA256withECDSA").build(emisor.getPrivate())));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    // KeyDescription de https://source.android.com/docs/security/features/keystore/attestation
    private static ASN1Encodable descripcion(Datos d) throws Exception {
        var app = new DERSequence(new ASN1Encodable[]{
                new DERSet(new DERSequence(new ASN1Encodable[]{
                        new DEROctetString(d.paquete().getBytes(StandardCharsets.UTF_8)), new ASN1Integer(1)})),
                new DERSet(new DEROctetString(d.firma()))});
        var software = new DERSequence(new DERTaggedObject(true, 709, new DEROctetString(app.getEncoded())));
        var raizConfianza = new DERSequence(new ASN1Encodable[]{
                new DEROctetString(new byte[32]), ASN1Boolean.getInstance(d.bloqueado()),
                new ASN1Enumerated(d.arranque()), new DEROctetString(new byte[32])});
        var hardware = new DERSequence(new DERTaggedObject(true, 704, raizConfianza));
        return new DERSequence(new ASN1Encodable[]{
                new ASN1Integer(200), new ASN1Enumerated(d.nivel()), new ASN1Integer(200), new ASN1Enumerated(d.nivel()),
                new DEROctetString(d.desafio().getBytes(StandardCharsets.UTF_8)), new DEROctetString(new byte[0]),
                software, hardware});
    }

    private List<String> cadena(Datos d) throws Exception {
        X509Certificate hoja = certificado("CN=Clave del telefono", telefono, raiz, descripcion(d));
        return List.of(Base64.getEncoder().encodeToString(hoja.getEncoded()), Base64.getEncoder().encodeToString(certRaiz.getEncoded()));
    }

    private String motivo(Datos d) throws Exception {
        VerificadorAtestacion.Resultado r = verificador.verificar(cadena(d), DESAFIO);
        assertThat(r.verificada()).isFalse();
        return r.motivo();
    }

    @Test
    void laAppOriginal_enUnTelefonoSinRoot_pasa_yDevuelveSuClave() throws Exception {
        VerificadorAtestacion.Resultado r = verificador.verificar(cadena(Datos.buenos()), DESAFIO);

        assertThat(r.verificada()).isTrue();
        assertThat(r.clavePublica()).isEqualTo(Base64.getEncoder().encodeToString(telefono.getPublic().getEncoded()));
    }

    @Test
    void otroDesafio_noPasa() throws Exception {
        assertThat(motivo(new Datos(1, "otro", true, 0, PAQUETE, FIRMA_APK))).isEqualTo("El desafío no coincide");
    }

    @Test
    void unaClaveSinChipDeSeguridad_noPasa() throws Exception {
        assertThat(motivo(new Datos(0, DESAFIO, true, 0, PAQUETE, FIRMA_APK))).isEqualTo("La clave no está en un chip de seguridad");
    }

    @Test
    void unTelefonoConElBootloaderAbierto_oSinArranqueVerificado_noPasa() throws Exception {
        assertThat(motivo(new Datos(1, DESAFIO, false, 0, PAQUETE, FIRMA_APK))).isEqualTo("El teléfono no tiene el arranque verificado");
        assertThat(motivo(new Datos(1, DESAFIO, true, 2, PAQUETE, FIRMA_APK))).isEqualTo("El teléfono no tiene el arranque verificado");
    }

    @Test
    void otraApp_oLaAppFirmadaConOtroCertificado_noPasa() throws Exception {
        assertThat(motivo(new Datos(1, DESAFIO, true, 0, "com.otra.app", FIRMA_APK))).isEqualTo("La clave no es de esta app");
        assertThat(motivo(new Datos(1, DESAFIO, true, 0, PAQUETE, new byte[32])))
                .isEqualTo("La app no está firmada con el certificado original");
    }

    @Test
    void unaCadenaQueNoTerminaEnLaRaiz_noPasa() throws Exception {
        KeyPair falsa = claves();
        X509Certificate raizFalsa = certificado("CN=Raiz de prueba", falsa, falsa, null);
        X509Certificate hoja = certificado("CN=Clave", telefono, falsa, descripcion(Datos.buenos()));

        var r = verificador.verificar(List.of(Base64.getEncoder().encodeToString(hoja.getEncoded()),
                Base64.getEncoder().encodeToString(raizFalsa.getEncoded())), DESAFIO);

        assertThat(r.motivo()).isEqualTo("La cadena no termina en una raíz de Google");
    }

    @Test
    void sinAtestacion_oConCertificadosIlegibles_noPasa() {
        assertThat(verificador.verificar(null, DESAFIO).motivo()).isEqualTo("Sin atestación");
        assertThat(verificador.verificar(List.of("no-es-base64!", "x"), DESAFIO).motivo()).isEqualTo("Certificados ilegibles");
    }

    @Test
    void lasRaicesDeGoogle_seLeenDelArchivo() throws Exception {
        var deGoogle = new VerificadorAtestacion(new ClassPathResource("atestacion/raices-google.pem"), PAQUETE,
                "2b04a4bca44b3e90d149b1546194a2fc536ee56f1d8aaadcb375860cd9bb705d");

        // una cadena de prueba no termina en una raíz de Google
        assertThat(deGoogle.verificar(cadena(Datos.buenos()), DESAFIO).motivo()).isEqualTo("La cadena no termina en una raíz de Google");
    }
}
