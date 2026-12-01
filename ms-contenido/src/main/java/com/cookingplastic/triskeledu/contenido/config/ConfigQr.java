package com.cookingplastic.triskeledu.contenido.config;

import com.cookingplastic.triskeledu.contenido.security.FirmaQr;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// SEG-03: la clave con que se firman los QR; la misma en ms-progreso, que los revisa
@Configuration
public class ConfigQr {

    @Bean
    FirmaQr firmaQr(@Value("${triskeledu.qr.secreto}") String secreto) {
        return new FirmaQr(secreto);
    }
}
