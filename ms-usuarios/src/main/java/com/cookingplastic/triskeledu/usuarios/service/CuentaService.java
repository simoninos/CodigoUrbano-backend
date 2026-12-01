package com.cookingplastic.triskeledu.usuarios.service;

import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.LoginSolicitud;
import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.RegistroSolicitud;
import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.RestablecerSolicitud;
import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.SesionRespuesta;
import com.cookingplastic.triskeledu.usuarios.dto.UsuarioDtos.UsuarioRespuesta;
import com.cookingplastic.triskeledu.usuarios.exception.Errores.ErrorDeCampo;
import com.cookingplastic.triskeledu.usuarios.exception.Errores.NoAutorizado;
import com.cookingplastic.triskeledu.usuarios.model.CodigoRecuperacion;
import com.cookingplastic.triskeledu.usuarios.model.Enums.EstadoSolicitud;
import com.cookingplastic.triskeledu.usuarios.model.Enums.Rol;
import com.cookingplastic.triskeledu.usuarios.model.Preferencias;
import com.cookingplastic.triskeledu.usuarios.model.Usuario;
import com.cookingplastic.triskeledu.usuarios.repository.CodigoRecuperacionRepository;
import com.cookingplastic.triskeledu.usuarios.repository.PreferenciasRepository;
import com.cookingplastic.triskeledu.usuarios.repository.UsuarioRepository;
import com.cookingplastic.triskeledu.usuarios.security.Desafios;
import com.cookingplastic.triskeledu.usuarios.security.GeneradorToken;
import com.cookingplastic.triskeledu.usuarios.security.VerificadorAtestacion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.cookingplastic.triskeledu.usuarios.security.GeneradorToken.TokenEmitido;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;

// Registro (ACC-02, ACC-07), inicio de sesión (ACC-04, RN-19, RN-29) y recuperación con código (ACC-05)
@Service
public class CuentaService {

    private static final Logger LOG = LoggerFactory.getLogger(CuentaService.class);

    private static final Logger log = LoggerFactory.getLogger(CuentaService.class);

    public static final String CREDENCIALES_INCORRECTAS = "Correo o contraseña incorrectos";
    public static final String CODIGO_INVALIDO = "El código no es válido o ya venció";
    static final Duration VIGENCIA_CODIGO = Duration.ofMinutes(15);

    private final UsuarioRepository usuarios;
    private final PreferenciasRepository preferencias;
    private final CodigoRecuperacionRepository codigos;
    private final PasswordEncoder claves;
    private final GeneradorToken tokens;
    private final Clock reloj;
    private final SecureRandom azar = new SecureRandom();
    // hash de relleno: se compara aunque el correo no exista, para que la respuesta tarde lo mismo (RN-19)
    private final String hashRelleno;

    private final Desafios desafios;
    private final VerificadorAtestacion atestacion;

    public CuentaService(UsuarioRepository usuarios, PreferenciasRepository preferencias,
                         CodigoRecuperacionRepository codigos, PasswordEncoder claves, GeneradorToken tokens, Clock reloj,
                         Desafios desafios, VerificadorAtestacion atestacion) {
        this.desafios = desafios;
        this.atestacion = atestacion;
        this.usuarios = usuarios;
        this.preferencias = preferencias;
        this.codigos = codigos;
        this.claves = claves;
        this.tokens = tokens;
        this.reloj = reloj;
        this.hashRelleno = claves.encode("relleno-" + UUID.randomUUID());
    }

    // El correo se guarda sin espacios y en minúsculas (diccionario de datos)
    static String normalizarCorreo(String correo) {
        return correo == null ? "" : correo.trim().toLowerCase(Locale.ROOT);
    }

    @Transactional
    public SesionRespuesta registrar(RegistroSolicitud s) {
        String correo = normalizarCorreo(s.correo());
        if (usuarios.existsByCorreo(correo)) {
            throw ErrorDeCampo.enUso("correo", "Ese correo ya está registrado");
        }
        if (usuarios.existsByUsernameIgnoreCase(s.username())) {
            throw ErrorDeCampo.enUso("username", "Ese nombre ya está en uso");
        }
        long ahora = reloj.millis();
        Usuario u = new Usuario();
        u.setId(idValido(s.id()));
        u.setUsername(s.username());
        u.setCorreo(correo);
        u.setClaveHash(claves.encode(s.clave()));
        // ACC-02: siempre nace CLIENTE; ser creador lo decide un administrador (RN-29)
        u.setRol(Rol.CLIENTE);
        u.setTerminosVersion(s.terminosVersion() == null || s.terminosVersion().isBlank() ? "1.0" : s.terminosVersion());
        u.setTerminosAceptadosEn(ahora);
        u.setCreadoEn(ahora);
        if (s.pideSerCreador()) {
            u.setSolicitudCreador(EstadoSolicitud.PENDIENTE);
            u.setSolicitadoEn(ahora);
        }
        Usuario guardado = usuarios.save(u);
        preferencias.save(new Preferencias(guardado.getId()));
        return sesion(guardado);
    }

    @Transactional(readOnly = true)
    public SesionRespuesta iniciarSesion(LoginSolicitud s) {
        Optional<Usuario> encontrado = usuarios.findByCorreo(normalizarCorreo(s.correo()));
        String hash = encontrado.map(Usuario::getClaveHash).orElse(hashRelleno);
        boolean claveCorrecta = claves.matches(s.clave(), hash);
        if (encontrado.isEmpty() || !claveCorrecta) {
            throw new NoAutorizado(CREDENCIALES_INCORRECTAS);
        }
        return sesion(encontrado.get(), dispositivoVerificado(s));
    }

    // SEG-05: la clave del teléfono, si la cadena de Key Attestation es válida para el desafío que se le dio.
    // Si no, se entra igual: el token va sin "dispositivo" y ms-progreso decide según INTEGRIDAD_MODO
    private String dispositivoVerificado(LoginSolicitud s) {
        if (s.atestacion() == null || s.atestacion().isEmpty()) {
            LOG.info("Inicio de sesión sin atestación");
            return null;
        }
        if (!desafios.consumir(s.desafio())) {
            LOG.info("Atestación rechazada: el desafío no existe o venció");
            return null;
        }
        VerificadorAtestacion.Resultado r = atestacion.verificar(s.atestacion(), s.desafio());
        LOG.info(r.verificada() ? "Teléfono verificado con Key Attestation" : "Atestación rechazada: {}", r.motivo());
        return r.verificada() ? r.clavePublica() : null;
    }

    // SEG-05: GET /api/auth/desafio
    public Desafios.Emitido nuevoDesafio() {
        return desafios.emitir();
    }

    SesionRespuesta sesion(Usuario u) {
        return sesion(u, null);
    }

    // RN-29: con la solicitud pendiente no se entrega token; la app muestra P23 y consulta de nuevo iniciando sesión
    SesionRespuesta sesion(Usuario u, String dispositivo) {
        if (u.enRevision()) {
            return new SesionRespuesta(null, null, true, UsuarioRespuesta.desde(u));
        }
        TokenEmitido token = dispositivo == null ? tokens.emitir(u) : tokens.emitir(u, dispositivo);
        return new SesionRespuesta(token.valor(), token.expiraEn(), false, UsuarioRespuesta.desde(u));
    }

    // ACC-05 paso 1. La respuesta es la misma exista o no el correo, para no revelar quién tiene cuenta.
    // No hay servidor de correo en el proyecto: el código queda en el registro del servicio (log)
    @Transactional
    public void pedirCodigo(String correoIngresado) {
        String correo = normalizarCorreo(correoIngresado);
        usuarios.findByCorreo(correo).ifPresent(u -> {
            codigos.findByUsuarioIdAndUsadoFalse(u.getId()).forEach(CodigoRecuperacion::marcarUsado);
            String codigo = String.format("%06d", azar.nextInt(1_000_000));
            long expira = reloj.millis() + VIGENCIA_CODIGO.toMillis();
            codigos.save(new CodigoRecuperacion(u.getId(), claves.encode(codigo), expira));
            log.info("ACC-05 código de recuperación para {}: {} (vence en {} min)", correo, codigo, VIGENCIA_CODIGO.toMinutes());
        });
    }

    // ACC-05 paso 2: el último código, vigente, sin usar y con menos de 5 intentos
    @Transactional(noRollbackFor = ErrorDeCampo.class)
    public void restablecer(RestablecerSolicitud s) {
        Usuario u = usuarios.findByCorreo(normalizarCorreo(s.correo()))
                .orElseThrow(() -> ErrorDeCampo.invalido("codigo", CODIGO_INVALIDO));
        CodigoRecuperacion codigo = codigos.findFirstByUsuarioIdOrderByIdDesc(u.getId())
                .filter(c -> c.vigente(reloj.millis()))
                .orElseThrow(() -> ErrorDeCampo.invalido("codigo", CODIGO_INVALIDO));
        if (!claves.matches(s.codigo(), codigo.getCodigoHash())) {
            codigo.sumarIntento();
            codigos.save(codigo);
            throw ErrorDeCampo.invalido("codigo", CODIGO_INVALIDO);
        }
        codigo.marcarUsado();
        codigos.save(codigo);
        u.setClaveHash(claves.encode(s.claveNueva()));
        usuarios.save(u);
    }

    private static String idValido(String id) {
        if (id != null) {
            try {
                return UUID.fromString(id).toString();
            } catch (IllegalArgumentException e) {
                // un id que no es UUID se ignora y se crea uno nuevo
            }
        }
        return UUID.randomUUID().toString();
    }
}
