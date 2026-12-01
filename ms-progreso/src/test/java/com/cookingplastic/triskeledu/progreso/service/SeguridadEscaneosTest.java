package com.cookingplastic.triskeledu.progreso.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.cookingplastic.triskeledu.progreso.client.ContenidoCliente;
import com.cookingplastic.triskeledu.progreso.client.ContenidoCliente.UbicacionPunto;
import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.EscaneoEnvio;
import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.RespuestaRegistro;
import com.cookingplastic.triskeledu.progreso.exception.Errores.SinPermiso;
import com.cookingplastic.triskeledu.progreso.model.Enums.MotivoRechazo;
import com.cookingplastic.triskeledu.progreso.model.Enums.Rol;
import com.cookingplastic.triskeledu.progreso.model.ProgresoPunto;
import com.cookingplastic.triskeledu.progreso.repository.ProgresoRepository;
import com.cookingplastic.triskeledu.progreso.security.FirmaEscaneo;
import com.cookingplastic.triskeledu.progreso.security.FirmaQr;
import com.cookingplastic.triskeledu.progreso.security.PoliticaEscaneos;
import com.cookingplastic.triskeledu.progreso.security.UsuarioActual;
import com.cookingplastic.triskeledu.progreso.service.ReglasAntifraude.Lectura;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.assertj.core.api.Assertions;

// SEG-01 a SEG-05: ubicación simulada, salto imposible, señales de sospecha, QR firmado y firma de la app
@ExtendWith(MockitoExtension.class)
class SeguridadEscaneosTest {

    private static final long AHORA = 1_795_000_000_000L;
    private static final double LAT = -33.44294;
    private static final double LON = -70.65388;
    private static final UbicacionPunto MONEDA = new UbicacionPunto("p-moneda", "Palacio de La Moneda", LAT, LON, "TRISKEL-PI-001");
    private static final FirmaQr FIRMA = new FirmaQr("clave-qr-pruebas");
    private static final String QR = FIRMA.firmar("TRISKEL-PI-001");

    @Mock
    ProgresoRepository progreso;
    @Mock
    ContenidoCliente contenido;

    private EscaneoService servicio(String modo) {
        return new EscaneoService(progreso, contenido, Clock.fixed(Instant.ofEpochMilli(AHORA), ZoneOffset.UTC),
                new PoliticaEscaneos("clave-qr-pruebas", modo));
    }

    @BeforeEach
    void preparar() {
        lenient().when(progreso.findById(anyString())).thenReturn(Optional.empty());
        lenient().when(progreso.findByUsuarioIdAndPuntoId(anyString(), anyString())).thenReturn(Optional.empty());
        lenient().when(contenido.punto("p-moneda", "token")).thenReturn(Optional.of(MONEDA));
    }

    private static EscaneoEnvio escaneo(Boolean simulada, String qr, String firma) {
        return new EscaneoEnvio("e1", "p-moneda", AHORA - 60_000, LAT, LON, 537.0, null, null, null, simulada, 9.0, qr, firma);
    }

    private ProgresoPunto guardado() {
        ArgumentCaptor<ProgresoPunto> c = ArgumentCaptor.forClass(ProgresoPunto.class);
        verify(progreso).save(c.capture());
        return c.getValue();
    }

    // ---------- SEG-01: ubicación simulada ----------

    @Test
    void ubicacionSimulada_seRechaza() {
        var r = servicio("registrar").sincronizar(List.of(escaneo(true, QR, null)), new UsuarioActual("camila", Rol.CLIENTE), "token");

        assertThat(r).containsExactly(RespuestaRegistro.rechazado("e1", MotivoRechazo.UBICACION_SIMULADA));
        verify(progreso, never()).save(any());
    }

    // ---------- SEG-02: salto imposible y señales ----------

    @Test
    void venirDeValparaisoEnDiezMinutos_esVelocidadImposible() {
        ProgresoPunto valparaiso = new ProgresoPunto();
        valparaiso.setEscaneadoEn(AHORA - 70_000 - 600_000);
        valparaiso.setEscaneoLatitud(-33.0472);
        valparaiso.setEscaneoLongitud(-71.6127);
        when(progreso.findByUsuarioIdOrderByEscaneadoEnDesc("camila")).thenReturn(List.of(valparaiso));

        var r = servicio("registrar").sincronizar(List.of(escaneo(false, QR, null)), new UsuarioActual("camila", Rol.CLIENTE), "token");

        assertThat(r).containsExactly(RespuestaRegistro.rechazado("e1", MotivoRechazo.VELOCIDAD_IMPOSIBLE));
    }

    @Test
    void dosLugaresDeLaMismaPlaza_seguidos_noEsSalto() {
        Lectura plaza = new Lectura(AHORA, LAT, LON, 8.0, 540.0);
        Lectura catedral = new Lectura(AHORA + 30_000, -33.43750, -70.65060, 7.0, 541.0);

        assertThat(ReglasAntifraude.saltoImposible(catedral, List.of(plaza))).isFalse();
    }

    @Test
    void cincoEscaneosConLaMismaPrecisionYAltitudCero_quedanSospechosos() {
        List<Lectura> antes = new ArrayList<>();
        for (int i = 1; i <= 4; i++) {
            antes.add(new Lectura(AHORA - i * 3_600_000L, LAT, LON, 5.0, 0.0));
        }

        assertThat(ReglasAntifraude.sospecha(new Lectura(AHORA, LAT, LON, 5.0, 0.0), antes)).isEqualTo("PRECISION_FIJA,ALTITUD_CERO");
        // con datos que cambian, nada raro
        assertThat(ReglasAntifraude.sospecha(new Lectura(AHORA, LAT, LON, 7.5, 538.0), antes)).isNull();
    }

    @Test
    void sieteEscaneosEnDiezMinutos_esRitmoSospechoso() {
        List<Lectura> antes = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            antes.add(new Lectura(AHORA - i * 60_000L, LAT, LON, 5.0 + i, 530.0 + i));
        }

        assertThat(ReglasAntifraude.sospecha(new Lectura(AHORA, LAT, LON, 4.0, 530.0), antes)).isEqualTo("RITMO");
        assertThat(ReglasAntifraude.sospecha(new Lectura(AHORA, LAT, LON, 4.0, 530.0), antes.subList(0, 5))).isNull();
    }

    @Test
    void soloElAdministrador_veLosSospechosos() {
        Assertions.assertThatThrownBy(() -> servicio("registrar").sospechosos(new UsuarioActual("camila", Rol.CLIENTE)))
                .isInstanceOf(SinPermiso.class);
        assertThat(servicio("registrar").sospechosos(new UsuarioActual("admin", Rol.ADMINISTRADOR))).isEmpty();
    }

    // ---------- SEG-03: QR firmado ----------

    @Test
    void qrSinFirma_conFirmaInventada_oDeOtroLugar_seRechaza() {
        var camila = new UsuarioActual("camila", Rol.CLIENTE);
        for (String qr : new String[]{"TRISKEL-PI-001", "TRISKEL-PI-001.AAAAAAAAAAAAAAAA", FIRMA.firmar("TRISKEL-PI-002"), null}) {
            assertThat(servicio("registrar").sincronizar(List.of(escaneo(false, qr, null)), camila, "token"))
                    .as(String.valueOf(qr))
                    .containsExactly(RespuestaRegistro.rechazado("e1", MotivoRechazo.QR_INVALIDO));
        }
        verify(progreso, never()).save(any());
    }

    @Test
    void laFirmaDelQr_soloLaAceptaConLaMismaClave() {
        assertThat(FIRMA.verificar(QR)).contains("TRISKEL-PI-001");
        assertThat(new FirmaQr("otra-clave").verificar(QR)).isEmpty();
        assertThat(FirmaQr.sinFirma(QR)).isEqualTo("TRISKEL-PI-001");
    }

    // ---------- SEG-05: firma de la app verificada ----------

    private static KeyPair clavesDelTelefono() throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
        g.initialize(new ECGenParameterSpec("secp256r1"));
        return g.generateKeyPair();
    }

    private static String firmar(EscaneoEnvio e, KeyPair claves) throws Exception {
        Signature s = Signature.getInstance("SHA256withECDSA");
        s.initSign(claves.getPrivate());
        s.update(FirmaEscaneo.textoFirmado(e).getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(s.sign());
    }

    @Test
    void firmadoPorElTelefonoVerificado_seAcepta_sinSospecha() throws Exception {
        KeyPair claves = clavesDelTelefono();
        String dispositivo = Base64.getEncoder().encodeToString(claves.getPublic().getEncoded());
        EscaneoEnvio sinFirma = escaneo(false, QR, null);
        EscaneoEnvio e = escaneo(false, QR, firmar(sinFirma, claves));

        var r = servicio("estricto").sincronizar(List.of(e), new UsuarioActual("camila", Rol.CLIENTE, dispositivo), "token");

        assertThat(r).containsExactly(RespuestaRegistro.aceptado("e1"));
        assertThat(guardado().getSospecha()).isNull();
    }

    @Test
    void estricto_sinFirmaOConLaFirmaDeOtroTelefono_seRechaza() throws Exception {
        String dispositivo = Base64.getEncoder().encodeToString(clavesDelTelefono().getPublic().getEncoded());
        EscaneoEnvio ajeno = escaneo(false, QR, firmar(escaneo(false, QR, null), clavesDelTelefono()));

        for (EscaneoEnvio e : List.of(escaneo(false, QR, null), ajeno)) {
            assertThat(servicio("estricto").sincronizar(List.of(e), new UsuarioActual("camila", Rol.CLIENTE, dispositivo), "token"))
                    .containsExactly(RespuestaRegistro.rechazado("e1", MotivoRechazo.APP_NO_VERIFICADA));
        }
    }

    @Test
    void registrar_sinFirma_seAcepta_peroQuedaSospechoso() {
        var r = servicio("registrar").sincronizar(List.of(escaneo(false, QR, null)), new UsuarioActual("camila", Rol.CLIENTE), "token");

        assertThat(r).containsExactly(RespuestaRegistro.aceptado("e1"));
        assertThat(guardado().getSospecha()).isEqualTo("APP_NO_VERIFICADA");
    }

    @Test
    void cambiarUnDatoDespuesDeFirmar_rompeLaFirma() throws Exception {
        KeyPair claves = clavesDelTelefono();
        String dispositivo = Base64.getEncoder().encodeToString(claves.getPublic().getEncoded());
        String firma = firmar(escaneo(true, QR, null), claves);

        // se firmó como simulada y se envía como si no lo fuera
        assertThat(FirmaEscaneo.valida(escaneo(false, QR, firma), dispositivo)).isFalse();
        assertThat(FirmaEscaneo.valida(escaneo(true, QR, firma), dispositivo)).isTrue();
    }
}
