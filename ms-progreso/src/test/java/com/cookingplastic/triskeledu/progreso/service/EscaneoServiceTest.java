package com.cookingplastic.triskeledu.progreso.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.cookingplastic.triskeledu.progreso.client.ContenidoCliente;
import com.cookingplastic.triskeledu.progreso.client.ContenidoCliente.UbicacionPunto;
import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.EscaneoEnvio;
import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.RespuestaRegistro;
import com.cookingplastic.triskeledu.progreso.model.Enums.MotivoRechazo;
import com.cookingplastic.triskeledu.progreso.model.Enums.Rol;
import com.cookingplastic.triskeledu.progreso.model.ProgresoPunto;
import com.cookingplastic.triskeledu.progreso.repository.ProgresoRepository;
import com.cookingplastic.triskeledu.progreso.security.PoliticaEscaneos;
import com.cookingplastic.triskeledu.progreso.security.UsuarioActual;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

// ESC-02 y EXC-08: las revisiones de la sincronización, con el repositorio y ms-contenido simulados
@ExtendWith(MockitoExtension.class)
class EscaneoServiceTest {

    private static final long AHORA = 1_795_000_000_000L;
    private static final UsuarioActual CAMILA = new UsuarioActual("camila", Rol.CLIENTE);
    // La Moneda
    private static final UbicacionPunto MONEDA = new UbicacionPunto("p-moneda", "Palacio de La Moneda", -33.44294, -70.65388, "TRISKEL-PI-001");
    // SEG-03: el QR impreso de La Moneda, firmado con la clave de las pruebas
    static final PoliticaEscaneos POLITICA = new PoliticaEscaneos("clave-qr-pruebas", "registrar");
    static final String QR_MONEDA = POLITICA.firmaQr().firmar("TRISKEL-PI-001");

    @Mock
    ProgresoRepository progreso;
    @Mock
    ContenidoCliente contenido;

    EscaneoService servicio;

    @BeforeEach
    void preparar() {
        servicio = new EscaneoService(progreso, contenido, Clock.fixed(Instant.ofEpochMilli(AHORA), ZoneOffset.UTC), POLITICA);
        lenient().when(progreso.findById(anyString())).thenReturn(Optional.empty());
        lenient().when(progreso.findByUsuarioIdAndPuntoId(anyString(), anyString())).thenReturn(Optional.empty());
        lenient().when(contenido.punto("p-moneda", "token")).thenReturn(Optional.of(MONEDA));
    }

    private static EscaneoEnvio escaneo(String id, double lat, double lon, Long capsula, Long selfie) {
        return conQr(new EscaneoEnvio(id, "p-moneda", AHORA - 60_000, lat, lon, 537.0, capsula, selfie, null));
    }

    // el mismo escaneo, con el QR de La Moneda leído
    static EscaneoEnvio conQr(EscaneoEnvio e) {
        return new EscaneoEnvio(e.id(), e.puntoId(), e.escaneadoEn(), e.latitud(), e.longitud(), e.altitud(),
                e.capsulaVistaEn(), e.selfieEn(), e.selfieUri(), false, 12.0, QR_MONEDA, null);
    }

    @Test
    void aCincuentaMetros_seAcepta_yLosPuntosLosCalculaElServidor() {
        // 0,00045 grados de latitud son unos 50 m
        List<RespuestaRegistro> r = servicio.sincronizar(List.of(escaneo("e1", -33.44339, -70.65388, AHORA - 1000, null)), CAMILA, "token");

        assertThat(r).containsExactly(RespuestaRegistro.aceptado("e1"));
        ArgumentCaptor<ProgresoPunto> guardado = ArgumentCaptor.forClass(ProgresoPunto.class);
        verify(progreso).save(guardado.capture());
        assertThat(guardado.getValue().getUsuarioId()).isEqualTo("camila");
        assertThat(guardado.getValue().puntosTotales()).isEqualTo(10 + 50);
    }

    @Test
    void aMasDeCienMetros_seRechazaPorLejos() {
        // 0,0018 grados son unos 200 m
        List<RespuestaRegistro> r = servicio.sincronizar(List.of(escaneo("e1", -33.44474, -70.65388, null, null)), CAMILA, "token");

        assertThat(r).containsExactly(RespuestaRegistro.rechazado("e1", MotivoRechazo.LEJOS));
        verify(progreso, never()).save(any());
    }

    @Test
    void unLugarQueYaNoExiste_seRechaza() {
        when(contenido.punto("p-borrado", "token")).thenReturn(Optional.empty());
        EscaneoEnvio e = new EscaneoEnvio("e1", "p-borrado", AHORA, -33.4, -70.6, 0.0, null, null, null);

        assertThat(servicio.sincronizar(List.of(e), CAMILA, "token"))
                .containsExactly(RespuestaRegistro.rechazado("e1", MotivoRechazo.LUGAR_DESCONOCIDO));
    }

    @Test
    void dosEscaneosDelMismoLugar_ganaElMasAntiguo_yElOtroEsDuplicado() {
        EscaneoEnvio nuevo = conQr(new EscaneoEnvio("nuevo", "p-moneda", AHORA - 1000, -33.44294, -70.65388, 0.0, null, null, null));
        EscaneoEnvio antiguo = conQr(new EscaneoEnvio("antiguo", "p-moneda", AHORA - 9000, -33.44294, -70.65388, 0.0, null, null, null));

        List<RespuestaRegistro> r = servicio.sincronizar(List.of(nuevo, antiguo), CAMILA, "token");

        // las respuestas vuelven en el orden enviado
        assertThat(r).containsExactly(
                RespuestaRegistro.rechazado("nuevo", MotivoRechazo.DUPLICADO),
                RespuestaRegistro.aceptado("antiguo"));
        // se consulta ms-contenido una sola vez por lugar
        verify(contenido, times(1)).punto("p-moneda", "token");
    }

    @Test
    void siYaTieneElLugarConfirmado_esDuplicado() {
        when(progreso.findByUsuarioIdAndPuntoId("camila", "p-moneda")).thenReturn(Optional.of(new ProgresoPunto()));

        assertThat(servicio.sincronizar(List.of(escaneo("e2", -33.44294, -70.65388, null, null)), CAMILA, "token"))
                .containsExactly(RespuestaRegistro.rechazado("e2", MotivoRechazo.DUPLICADO));
    }

    @Test
    void reenviarLaMismaFilaConLaSelfie_sumaVeintePuntos_unaSolaVez() {
        ProgresoPunto fila = new ProgresoPunto();
        fila.setId("e1");
        fila.setUsuarioId("camila");
        fila.setPuntoId("p-moneda");
        when(progreso.findById("e1")).thenReturn(Optional.of(fila));

        servicio.sincronizar(List.of(escaneo("e1", -33.44294, -70.65388, null, AHORA - 500)), CAMILA, "token");
        servicio.sincronizar(List.of(escaneo("e1", -33.44294, -70.65388, null, AHORA - 100)), CAMILA, "token");

        assertThat(fila.puntosTotales()).isEqualTo(10 + 20);
        assertThat(fila.getSelfieEn()).isEqualTo(AHORA - 500);
    }

    @Test
    void unIdQueYaEsDeOtraCuenta_noSePuedeTomar() {
        ProgresoPunto ajena = new ProgresoPunto();
        ajena.setId("e1");
        ajena.setUsuarioId("tomas");
        ajena.setPuntoId("p-moneda");
        when(progreso.findById("e1")).thenReturn(Optional.of(ajena));

        assertThat(servicio.sincronizar(List.of(escaneo("e1", -33.44294, -70.65388, AHORA, null)), CAMILA, "token"))
                .containsExactly(RespuestaRegistro.rechazado("e1", MotivoRechazo.DUPLICADO));
        assertThat(ajena.puntosTotales()).isEqualTo(10);
    }

    @Test
    void unaFechaDelFuturo_quedaEnLaHoraDelServidor() {
        EscaneoEnvio futuro = conQr(new EscaneoEnvio("e1", "p-moneda", AHORA + 86_400_000, -33.44294, -70.65388, 0.0, null, null, null));

        servicio.sincronizar(List.of(futuro), CAMILA, "token");

        ArgumentCaptor<ProgresoPunto> guardado = ArgumentCaptor.forClass(ProgresoPunto.class);
        verify(progreso).save(guardado.capture());
        assertThat(guardado.getValue().getEscaneadoEn()).isEqualTo(AHORA);
    }
}
