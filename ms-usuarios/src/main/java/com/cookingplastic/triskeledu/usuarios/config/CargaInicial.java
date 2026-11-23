package com.cookingplastic.triskeledu.usuarios.config;

import com.cookingplastic.triskeledu.usuarios.model.Enums.EstadoSolicitud;
import com.cookingplastic.triskeledu.usuarios.model.Enums.Rol;
import com.cookingplastic.triskeledu.usuarios.model.Preferencias;
import com.cookingplastic.triskeledu.usuarios.model.Usuario;
import com.cookingplastic.triskeledu.usuarios.repository.PreferenciasRepository;
import com.cookingplastic.triskeledu.usuarios.repository.UsuarioRepository;
import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.databind.ObjectMapper;

// La primera vez (base vacía) crea los mismos usuarios de prueba de DatosPrueba.kt, con los mismos UUID,
// así el progreso y las cápsulas de los otros servicios calzan. Contraseña de todos: Demo1234
@Configuration
public class CargaInicial {

    static final String CLAVE_DE_PRUEBA = "Demo1234";

    private static final Logger log = LoggerFactory.getLogger(CargaInicial.class);

    record Datos(List<UsuarioJson> usuarios) {
    }

    record UsuarioJson(String id, String username, String correo, Rol rol, String terminosVersion,
                       long terminosAceptadosEn, long creadoEn, EstadoSolicitud solicitudCreador, Long solicitadoEn) {
    }

    // El reloj se inyecta para poder fijar la hora en las pruebas (vencimiento de los códigos)
    @Bean
    Clock reloj() {
        return Clock.systemUTC();
    }

    @Bean
    @ConditionalOnProperty(name = "triskeledu.carga-inicial", havingValue = "true")
    ApplicationRunner cargarUsuarios(UsuarioRepository usuarios, PreferenciasRepository preferencias,
                                     PasswordEncoder claves, ObjectMapper json) {
        return new ApplicationRunner() {
            @Override
            public void run(ApplicationArguments args) throws IOException {
                if (usuarios.count() > 0) {
                    return;
                }
                Datos datos;
                try (InputStream entrada = new ClassPathResource("usuarios-iniciales.json").getInputStream()) {
                    datos = json.readValue(entrada, Datos.class);
                }
                // bcrypt es lento a propósito: se calcula una vez y se repite, porque todos usan la misma contraseña
                String hash = claves.encode(CLAVE_DE_PRUEBA);
                for (UsuarioJson j : datos.usuarios()) {
                    Usuario u = new Usuario();
                    u.setId(j.id());
                    u.setUsername(j.username());
                    u.setCorreo(j.correo());
                    u.setClaveHash(hash);
                    u.setRol(j.rol());
                    u.setTerminosVersion(j.terminosVersion());
                    u.setTerminosAceptadosEn(j.terminosAceptadosEn());
                    u.setCreadoEn(j.creadoEn());
                    u.setSolicitudCreador(j.solicitudCreador());
                    u.setSolicitadoEn(j.solicitadoEn());
                    usuarios.save(u);
                    preferencias.save(new Preferencias(j.id()));
                }
                log.info("Carga inicial: {} usuarios de prueba", datos.usuarios().size());
            }
        };
    }
}
