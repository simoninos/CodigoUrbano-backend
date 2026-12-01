package com.cookingplastic.triskeledu.usuarios.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.LoginSolicitud;
import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.RegistroSolicitud;
import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.RestablecerSolicitud;
import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.SesionRespuesta;
import com.cookingplastic.triskeledu.usuarios.exception.Errores.ErrorDeCampo;
import com.cookingplastic.triskeledu.usuarios.exception.Errores.NoAutorizado;
import com.cookingplastic.triskeledu.usuarios.model.CodigoRecuperacion;
import com.cookingplastic.triskeledu.usuarios.model.Enums.EstadoSolicitud;
import com.cookingplastic.triskeledu.usuarios.model.Enums.Rol;
import com.cookingplastic.triskeledu.usuarios.model.Usuario;
import com.cookingplastic.triskeledu.usuarios.repository.CodigoRecuperacionRepository;
import com.cookingplastic.triskeledu.usuarios.repository.PreferenciasRepository;
import com.cookingplastic.triskeledu.usuarios.repository.UsuarioRepository;
import com.cookingplastic.triskeledu.usuarios.security.Desafios;
import com.cookingplastic.triskeledu.usuarios.security.GeneradorToken;
import com.cookingplastic.triskeledu.usuarios.security.VerificadorAtestacion;
import com.cookingplastic.triskeledu.usuarios.security.GeneradorToken.TokenEmitido;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

// Reglas de la cuenta con los repositorios simulados (Mockito). bcrypt es real, con costo bajo para que sea rápido
@ExtendWith(MockitoExtension.class)
class CuentaServiceTest {

    private static final long AHORA = 1_790_866_800_000L;

    @Mock
    UsuarioRepository usuarios;
    @Mock
    PreferenciasRepository preferencias;
    @Mock
    CodigoRecuperacionRepository codigos;
    @Mock
    GeneradorToken tokens;
    @Mock
    VerificadorAtestacion atestacion;

    private final BCryptPasswordEncoder claves = new BCryptPasswordEncoder(4);
    private final Clock reloj = Clock.fixed(Instant.ofEpochMilli(AHORA), ZoneOffset.UTC);
    CuentaService servicio;

    @BeforeEach
    void preparar() {
        servicio = new CuentaService(usuarios, preferencias, codigos, claves, tokens, reloj, new Desafios(reloj), atestacion);
        lenient().when(tokens.emitir(any())).thenReturn(new TokenEmitido("token-de-prueba", AHORA + 1000));
        lenient().when(usuarios.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private static RegistroSolicitud registro(String correo, boolean creador) {
        return new RegistroSolicitud(null, "nueva_cuenta", correo, "Clave1234", true, null, creador);
    }

    @Test
    void registrar_guardaElCorreoEnMinusculas_conBcrypt_yRolCliente() {
        SesionRespuesta r = servicio.registrar(registro("  Nueva@Ejemplo.CL ", false));

        assertThat(r.token()).isEqualTo("token-de-prueba");
        assertThat(r.usuario().correo()).isEqualTo("nueva@ejemplo.cl");
        assertThat(r.usuario().rol()).isEqualTo(Rol.CLIENTE);
        assertThat(r.usuario().terminosVersion()).isEqualTo("1.0");
        verify(preferencias).save(any());
    }

    @Test
    void registrar_conCorreoRepetido_esErrorDelCampoCorreo() {
        when(usuarios.existsByCorreo("camila.explora@ejemplo.cl")).thenReturn(true);

        assertThatThrownBy(() -> servicio.registrar(registro("camila.explora@ejemplo.cl", false)))
                .isInstanceOf(ErrorDeCampo.class)
                .hasMessage("Ese correo ya está registrado")
                .extracting("campo").isEqualTo("correo");
        verify(usuarios, never()).save(any());
    }

    @Test
    void registrar_comoCreador_quedaEnRevision_sinToken_RN29() {
        SesionRespuesta r = servicio.registrar(registro("creadora@ejemplo.cl", true));

        assertThat(r.cuentaEnRevision()).isTrue();
        assertThat(r.token()).isNull();
        assertThat(r.usuario().rol()).isEqualTo(Rol.CLIENTE);
        assertThat(r.usuario().solicitudCreador()).isEqualTo(EstadoSolicitud.PENDIENTE);
        assertThat(r.usuario().solicitadoEn()).isEqualTo(AHORA);
    }

    @Test
    void login_conClaveIncorrecta_oCorreoDesconocido_daElMismoMensaje_RN19() {
        when(usuarios.findByCorreo("camila@ejemplo.cl")).thenReturn(Optional.of(usuario("Demo1234")));
        when(usuarios.findByCorreo("nadie@ejemplo.cl")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.iniciarSesion(new LoginSolicitud("camila@ejemplo.cl", "otra")))
                .isInstanceOf(NoAutorizado.class).hasMessage(CuentaService.CREDENCIALES_INCORRECTAS);
        assertThatThrownBy(() -> servicio.iniciarSesion(new LoginSolicitud("nadie@ejemplo.cl", "Demo1234")))
                .isInstanceOf(NoAutorizado.class).hasMessage(CuentaService.CREDENCIALES_INCORRECTAS);
    }

    @Test
    void login_correcto_entregaElToken() {
        when(usuarios.findByCorreo("camila@ejemplo.cl")).thenReturn(Optional.of(usuario("Demo1234")));

        assertThat(servicio.iniciarSesion(new LoginSolicitud("Camila@Ejemplo.cl", "Demo1234")).token()).isEqualTo("token-de-prueba");
    }

    // ---------- SEG-05: Key Attestation al iniciar sesión ----------

    @Test
    void login_conAtestacionValida_ponLaClaveDelTelefonoEnElToken() {
        Usuario u = usuario("Demo1234");
        when(usuarios.findByCorreo("camila@ejemplo.cl")).thenReturn(Optional.of(u));
        String desafio = servicio.nuevoDesafio().desafio();
        List<String> cadena = List.of("hoja", "raiz");
        when(atestacion.verificar(cadena, desafio)).thenReturn(new VerificadorAtestacion.Resultado(true, "clave-del-telefono", null));
        when(tokens.emitir(u, "clave-del-telefono")).thenReturn(new TokenEmitido("token-verificado", AHORA + 1000));

        assertThat(servicio.iniciarSesion(new LoginSolicitud("camila@ejemplo.cl", "Demo1234", desafio, cadena)).token())
                .isEqualTo("token-verificado");
    }

    @Test
    void login_conUnDesafioInventadoOYaUsado_entraSinVerificarElTelefono() {
        Usuario u = usuario("Demo1234");
        when(usuarios.findByCorreo("camila@ejemplo.cl")).thenReturn(Optional.of(u));
        String desafio = servicio.nuevoDesafio().desafio();
        lenient().when(atestacion.verificar(any(), any())).thenReturn(new VerificadorAtestacion.Resultado(true, "clave", null));
        when(tokens.emitir(u, "clave")).thenReturn(new TokenEmitido("token-verificado", AHORA + 1000));

        servicio.iniciarSesion(new LoginSolicitud("camila@ejemplo.cl", "Demo1234", desafio, List.of("hoja", "raiz")));
        // el mismo desafío por segunda vez, y uno que el servidor nunca dio
        assertThat(servicio.iniciarSesion(new LoginSolicitud("camila@ejemplo.cl", "Demo1234", desafio, List.of("hoja", "raiz"))).token())
                .isEqualTo("token-de-prueba");
        assertThat(servicio.iniciarSesion(new LoginSolicitud("camila@ejemplo.cl", "Demo1234", "inventado", List.of("hoja", "raiz"))).token())
                .isEqualTo("token-de-prueba");
    }

    @Test
    void restablecer_conCodigoIncorrecto_sumaUnIntento_yNoCambiaLaClave() {
        Usuario u = usuario("Demo1234");
        String hashAnterior = u.getClaveHash();
        CodigoRecuperacion c = new CodigoRecuperacion(u.getId(), claves.encode("123456"), AHORA + 60_000);
        when(usuarios.findByCorreo("camila@ejemplo.cl")).thenReturn(Optional.of(u));
        when(codigos.findFirstByUsuarioIdOrderByIdDesc(u.getId())).thenReturn(Optional.of(c));

        assertThatThrownBy(() -> servicio.restablecer(new RestablecerSolicitud("camila@ejemplo.cl", "000000", "Nueva1234")))
                .isInstanceOf(ErrorDeCampo.class).hasMessage(CuentaService.CODIGO_INVALIDO);
        assertThat(c.getIntentos()).isEqualTo(1);
        assertThat(u.getClaveHash()).isEqualTo(hashAnterior);
    }

    @Test
    void restablecer_conCodigoVencido_seRechaza() {
        Usuario u = usuario("Demo1234");
        CodigoRecuperacion vencido = new CodigoRecuperacion(u.getId(), claves.encode("123456"), AHORA - 1);
        when(usuarios.findByCorreo("camila@ejemplo.cl")).thenReturn(Optional.of(u));
        when(codigos.findFirstByUsuarioIdOrderByIdDesc(u.getId())).thenReturn(Optional.of(vencido));

        assertThatThrownBy(() -> servicio.restablecer(new RestablecerSolicitud("camila@ejemplo.cl", "123456", "Nueva1234")))
                .isInstanceOf(ErrorDeCampo.class);
    }

    @Test
    void restablecer_conCodigoCorrecto_cambiaLaClave_yElCodigoNoSirveOtraVez() {
        Usuario u = usuario("Demo1234");
        CodigoRecuperacion c = new CodigoRecuperacion(u.getId(), claves.encode("123456"), AHORA + 60_000);
        when(usuarios.findByCorreo("camila@ejemplo.cl")).thenReturn(Optional.of(u));
        when(codigos.findFirstByUsuarioIdOrderByIdDesc(u.getId())).thenReturn(Optional.of(c));

        servicio.restablecer(new RestablecerSolicitud("camila@ejemplo.cl", "123456", "Nueva1234"));

        assertThat(claves.matches("Nueva1234", u.getClaveHash())).isTrue();
        assertThat(c.vigente(AHORA)).isFalse();
    }

    @Test
    void pedirCodigo_paraUnCorreoQueNoExiste_noGuardaNada() {
        when(usuarios.findByCorreo("nadie@ejemplo.cl")).thenReturn(Optional.empty());

        servicio.pedirCodigo("nadie@ejemplo.cl");

        verify(codigos, never()).save(any());
    }

    private Usuario usuario(String clave) {
        Usuario u = new Usuario();
        u.setId("0b649aaf-8a45-5034-88ad-d6afaa6a408f");
        u.setUsername("camila_explora");
        u.setCorreo("camila@ejemplo.cl");
        u.setClaveHash(claves.encode(clave));
        u.setRol(Rol.CLIENTE);
        u.setTerminosVersion("1.0");
        return u;
    }
}
