package com.cookingplastic.triskeledu.progreso.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

// SEG-03 y SEG-05: la clave de los QR y qué hacer con un escaneo que no viene firmado por la app verificada.
//   estricto:  se rechaza (APP_NO_VERIFICADA)
//   registrar: se acepta, pero queda marcado como sospechoso. Para la demo con emulador o con el APK de debug,
//              que no pasan Key Attestation
@Component
public class PoliticaEscaneos {

    public enum ModoIntegridad { ESTRICTO, REGISTRAR }

    private final FirmaQr firmaQr;
    private final ModoIntegridad modo;

    public PoliticaEscaneos(@Value("${triskeledu.qr.secreto}") String secretoQr,
                            @Value("${triskeledu.integridad.modo:registrar}") String modo) {
        this.firmaQr = new FirmaQr(secretoQr);
        this.modo = ModoIntegridad.valueOf(modo.trim().toUpperCase());
    }

    public FirmaQr firmaQr() {
        return firmaQr;
    }

    public boolean integridadEstricta() {
        return modo == ModoIntegridad.ESTRICTO;
    }
}
