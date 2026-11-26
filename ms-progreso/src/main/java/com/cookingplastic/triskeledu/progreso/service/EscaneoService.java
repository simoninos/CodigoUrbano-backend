package com.cookingplastic.triskeledu.progreso.service;

import com.cookingplastic.triskeledu.progreso.client.ContenidoCliente;
import com.cookingplastic.triskeledu.progreso.client.ContenidoCliente.UbicacionPunto;
import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.EscaneoEnvio;
import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.EscaneoSospechoso;
import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.ProgresoRespuesta;
import com.cookingplastic.triskeledu.progreso.dto.ProgresoDtos.RespuestaRegistro;
import com.cookingplastic.triskeledu.progreso.exception.Errores.SinPermiso;
import com.cookingplastic.triskeledu.progreso.model.Enums.MotivoRechazo;
import com.cookingplastic.triskeledu.progreso.model.ProgresoPunto;
import com.cookingplastic.triskeledu.progreso.repository.ProgresoRepository;
import com.cookingplastic.triskeledu.progreso.security.FirmaEscaneo;
import com.cookingplastic.triskeledu.progreso.security.FirmaQr;
import com.cookingplastic.triskeledu.progreso.security.PoliticaEscaneos;
import com.cookingplastic.triskeledu.progreso.security.UsuarioActual;
import com.cookingplastic.triskeledu.progreso.service.ReglasAntifraude.Lectura;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// ESC-02, BKD-04 y EXC-08: recibe lo que el teléfono guardó (también sin conexión) y lo revalida.
// Las mismas revisiones de ReglaSincronizacion.kt en la app: el lugar existe, no es repetido y está a 100 m.
// Desde la EP4 también (SEG-01 a SEG-05): ubicación simulada, salto imposible, QR firmado y firma de la app
@Service
public class EscaneoService {

    private final ProgresoRepository progreso;
    private final ContenidoCliente contenido;
    private final Clock reloj;
    private final PoliticaEscaneos politica;

    public EscaneoService(ProgresoRepository progreso, ContenidoCliente contenido, Clock reloj,
                          PoliticaEscaneos politica) {
        this.progreso = progreso;
        this.contenido = contenido;
        this.reloj = reloj;
        this.politica = politica;
    }

    // Una respuesta por fila, en el orden recibido. Se revisan del escaneo más antiguo al más nuevo,
    // para que entre dos escaneos del mismo lugar gane el primero
    @Transactional
    public List<RespuestaRegistro> sincronizar(List<EscaneoEnvio> envios, UsuarioActual quien, String token) {
        Map<String, RespuestaRegistro> respuestas = new HashMap<>();
        Map<String, Optional<UbicacionPunto>> lugares = new HashMap<>();
        Set<String> lugaresAceptados = new HashSet<>();
        List<EscaneoEnvio> ordenados = new ArrayList<>(envios);
        ordenados.sort(Comparator.comparing(EscaneoEnvio::escaneadoEn));
        // SEG-02: los escaneos que la cuenta ya tenía; se suman los que se acepten en este envío
        List<Lectura> historial = new ArrayList<>(progreso.findByUsuarioIdOrderByEscaneadoEnDesc(quien.id()).stream()
                .map(EscaneoService::lectura).toList());

        for (EscaneoEnvio e : ordenados) {
            respuestas.put(e.id(), revisar(e, quien, token, lugares, lugaresAceptados, historial));
        }
        return envios.stream().map(e -> respuestas.get(e.id())).toList();
    }

    private RespuestaRegistro revisar(EscaneoEnvio e, UsuarioActual quien, String token,
                                      Map<String, Optional<UbicacionPunto>> lugares, Set<String> lugaresAceptados,
                                      List<Lectura> historial) {
        Optional<ProgresoPunto> mismaFila = progreso.findById(e.id());
        if (mismaFila.isPresent()) {
            ProgresoPunto fila = mismaFila.get();
            // un id que ya es de otra cuenta no se puede tomar
            if (!fila.getUsuarioId().equals(quien.id()) || !fila.getPuntoId().equals(e.puntoId())) {
                return RespuestaRegistro.rechazado(e.id(), MotivoRechazo.DUPLICADO);
            }
            // se vuelve a enviar la misma fila con una actividad nueva (cápsula vista o selfie): se suma una vez
            fila.marcarCapsulaVista(fecha(e.capsulaVistaEn()));
            fila.marcarSelfie(fecha(e.selfieEn()), e.selfieUri());
            progreso.save(fila);
            lugaresAceptados.add(e.puntoId());
            return RespuestaRegistro.aceptado(e.id());
        }

        Optional<UbicacionPunto> lugar = lugares.computeIfAbsent(e.puntoId(), id -> contenido.punto(id, token));
        if (lugar.isEmpty()) {
            return RespuestaRegistro.rechazado(e.id(), MotivoRechazo.LUGAR_DESCONOCIDO);
        }
        if (lugaresAceptados.contains(e.puntoId())
                || progreso.findByUsuarioIdAndPuntoId(quien.id(), e.puntoId()).isPresent()) {
            return RespuestaRegistro.rechazado(e.id(), MotivoRechazo.DUPLICADO);
        }
        // SEG-01: una app modificada podría saltarse el bloqueo de la app, pero no mentir en este campo sin romper la firma
        if (Boolean.TRUE.equals(e.simulada())) {
            return RespuestaRegistro.rechazado(e.id(), MotivoRechazo.UBICACION_SIMULADA);
        }
        UbicacionPunto p = lugar.get();
        if (!ReglaDistancia.dentroDelRadio(e.latitud(), e.longitud(), p.latitud(), p.longitud())) {
            return RespuestaRegistro.rechazado(e.id(), MotivoRechazo.LEJOS);
        }
        // SEG-02: más de 150 km/h desde o hacia otro escaneo de la cuenta
        Lectura nueva = new Lectura(fecha(e.escaneadoEn()), e.latitud(), e.longitud(), e.precision(), e.altitud());
        if (ReglasAntifraude.saltoImposible(nueva, historial)) {
            return RespuestaRegistro.rechazado(e.id(), MotivoRechazo.VELOCIDAD_IMPOSIBLE);
        }
        // SEG-03: el QR leído tiene que traer la firma correcta y ser el de este lugar
        Optional<String> qr = politica.firmaQr().verificar(e.codigoQr());
        if (qr.isEmpty() || !qr.get().equals(FirmaQr.sinFirma(p.codigoQr()))) {
            return RespuestaRegistro.rechazado(e.id(), MotivoRechazo.QR_INVALIDO);
        }
        // SEG-05: firmado por la app que pasó Key Attestation al iniciar sesión
        List<String> sospechas = new ArrayList<>();
        if (!FirmaEscaneo.valida(e, quien.dispositivo())) {
            if (politica.integridadEstricta()) {
                return RespuestaRegistro.rechazado(e.id(), MotivoRechazo.APP_NO_VERIFICADA);
            }
            sospechas.add("APP_NO_VERIFICADA");
        }
        String senales = ReglasAntifraude.sospecha(nueva, historial);
        if (senales != null) {
            sospechas.add(senales);
        }

        ProgresoPunto fila = new ProgresoPunto();
        fila.setId(e.id());
        fila.setUsuarioId(quien.id());
        fila.setPuntoId(e.puntoId());
        fila.setEscaneadoEn(fecha(e.escaneadoEn()));
        fila.setEscaneoLatitud(e.latitud());
        fila.setEscaneoLongitud(e.longitud());
        fila.setEscaneoAltitud(e.altitud() == null ? 0 : e.altitud());
        fila.setEscaneoPrecision(e.precision());
        fila.setSospecha(sospechas.isEmpty() ? null : String.join(",", sospechas));
        fila.marcarCapsulaVista(fecha(e.capsulaVistaEn()));
        fila.marcarSelfie(fecha(e.selfieEn()), e.selfieUri());
        progreso.save(fila);
        lugaresAceptados.add(e.puntoId());
        historial.add(nueva);
        return RespuestaRegistro.aceptado(e.id());
    }

    private static Lectura lectura(ProgresoPunto p) {
        return new Lectura(p.getEscaneadoEn(), p.getEscaneoLatitud(), p.getEscaneoLongitud(), p.getEscaneoPrecision(),
                p.getEscaneoAltitud());
    }

    // SEG-02: lo que el administrador tiene que revisar
    @Transactional(readOnly = true)
    public List<EscaneoSospechoso> sospechosos(UsuarioActual quien) {
        quien.exigirAdministrador();
        return progreso.findBySospechaIsNotNullOrderByEscaneadoEnDesc().stream().map(EscaneoSospechoso::desde).toList();
    }

    // una fecha del futuro (reloj del teléfono adelantado) se deja en la hora del servidor
    private Long fecha(Long enviada) {
        return enviada == null ? null : Math.min(enviada, reloj.millis());
    }

    // RN-30: ms-contenido lo pregunta antes de eliminar un punto
    @Transactional(readOnly = true)
    public boolean tieneEscaneos(String puntoId) {
        return progreso.existsByPuntoId(puntoId);
    }

    // Para recuperar el progreso al iniciar sesión en otro teléfono
    @Transactional(readOnly = true)
    public List<ProgresoRespuesta> mios(UsuarioActual quien) {
        return progreso.findByUsuarioIdOrderByEscaneadoEnDesc(quien.id()).stream().map(ProgresoRespuesta::desde).toList();
    }

    // P17-B: cuántas veces se vio completa la cápsula de un punto. Solo creador y administrador
    @Transactional(readOnly = true)
    public long vistasCompletas(String puntoId, UsuarioActual quien) {
        if (!quien.esCreador() && !quien.esAdministrador()) {
            throw new SinPermiso("Solo creadores y administradores ven las estadísticas");
        }
        return progreso.countByPuntoIdAndCapsulaVistaEnIsNotNull(puntoId);
    }
}
