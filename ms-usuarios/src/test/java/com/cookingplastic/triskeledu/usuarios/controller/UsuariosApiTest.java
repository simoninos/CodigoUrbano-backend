package com.cookingplastic.triskeledu.usuarios.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

// Prueba de la API completa sobre H2, con los usuarios de prueba de DatosPrueba (contraseña Demo1234)
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class UsuariosApiTest {

    private static final String PENDIENTE = "a359dd22-2a9c-5d55-b44f-6636972a25ca";
    private static final String CAMILA = "0b649aaf-8a45-5034-88ad-d6afaa6a408f";

    @Autowired
    MockMvc mvc;

    private static JwtRequestPostProcessor como(String id, String rol) {
        return jwt().jwt(j -> j.subject(id).claim("rol", rol));
    }

    private static String login(String correo, String clave) {
        return "{\"correo\":\"" + correo + "\",\"clave\":\"" + clave + "\"}";
    }

    @Test
    void login_entregaUnTokenQueLosDemasEndpointsAceptan() throws Exception {
        String respuesta = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(login("camila.explora@ejemplo.cl", "Demo1234")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cuentaEnRevision").value(false))
                .andExpect(jsonPath("$.usuario.rol").value("CLIENTE"))
                .andReturn().getResponse().getContentAsString();
        String token = respuesta.replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");

        // el token firmado por este servicio pasa por el mismo verificador que usan ms-contenido y ms-progreso
        mvc.perform(get("/api/usuarios/yo").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("camila_explora"))
                .andExpect(jsonPath("$.claveHash").doesNotExist());
    }

    @Test
    void desafio_sePideSinToken_yConUnaAtestacionInvalidaSeEntraIgualSinVerificarElTelefono_SEG05() throws Exception {
        String respuesta = mvc.perform(get("/api/auth/desafio"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.desafio").isString())
                .andExpect(jsonPath("$.expiraEn").isNumber())
                .andReturn().getResponse().getContentAsString();
        String desafio = respuesta.replaceAll(".*\"desafio\":\"([^\"]+)\".*", "$1");

        // la cadena no es de Google: el inicio de sesión funciona, pero el token va sin la clave del teléfono
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"camila.explora@ejemplo.cl\",\"clave\":\"Demo1234\",\"desafio\":\"" + desafio
                                + "\",\"atestacion\":[\"AAAA\",\"AAAA\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString());
    }

    @Test
    void login_incorrecto_responde401_sinDecirQueFallo() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(login("camila.explora@ejemplo.cl", "Otra1234")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Correo o contraseña incorrectos"));
    }

    @Test
    void login_conSolicitudPendiente_noEntregaToken_RN29() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(login("pendiente.demo@ejemplo.cl", "Demo1234")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cuentaEnRevision").value(true))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void registro_invalido_responde400_conElErrorDeCadaCampo_ACC03() throws Exception {
        String invalido = "{\"username\":\"a\",\"correo\":\"no-es-correo\",\"clave\":\"corta\",\"aceptaTerminos\":false}";
        mvc.perform(post("/api/auth/registro").contentType(MediaType.APPLICATION_JSON).content(invalido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.username").value("Usa de 3 a 20 caracteres: letras, números o _"))
                .andExpect(jsonPath("$.campos.correo").value("Ingresa un correo válido"))
                .andExpect(jsonPath("$.campos.clave").value("Mínimo 8 caracteres, con letras y números"))
                .andExpect(jsonPath("$.campos.aceptaTerminos").value("Debes aceptar los términos"));
    }

    @Test
    void registro_conNombreRepetido_responde409_enElCampoUsername() throws Exception {
        String repetido = "{\"username\":\"Camila_Explora\",\"correo\":\"otra@ejemplo.cl\",\"clave\":\"Clave1234\",\"aceptaTerminos\":true}";
        mvc.perform(post("/api/auth/registro").contentType(MediaType.APPLICATION_JSON).content(repetido))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.campos.username").value("Ese nombre ya está en uso"));
    }

    @Test
    void registro_valido_responde201_yLuegoSePuedeIniciarSesion() throws Exception {
        String nuevo = "{\"username\":\"nueva_cuenta\",\"correo\":\"Nueva@Ejemplo.cl\",\"clave\":\"Clave1234\",\"aceptaTerminos\":true}";
        mvc.perform(post("/api/auth/registro").contentType(MediaType.APPLICATION_JSON).content(nuevo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(login("nueva@ejemplo.cl", "Clave1234")))
                .andExpect(status().isOk());
    }

    @Test
    void solicitudes_unClienteRecibe403_BKD05() throws Exception {
        mvc.perform(get("/api/solicitudes").with(como(CAMILA, "CLIENTE"))).andExpect(status().isForbidden());
        mvc.perform(post("/api/solicitudes/" + PENDIENTE + "/aprobar").with(como(CAMILA, "CLIENTE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void aprobar_dejaLaCuentaComoCreador_yUnaSegundaRespuestaDa409_EXC09() throws Exception {
        mvc.perform(get("/api/solicitudes").with(como("admin", "ADMINISTRADOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value("pendiente_demo"));
        mvc.perform(post("/api/solicitudes/" + PENDIENTE + "/aprobar").with(como("admin", "ADMINISTRADOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("CREADOR"))
                .andExpect(jsonPath("$.solicitudCreador").value("APROBADA"));
        mvc.perform(post("/api/solicitudes/" + PENDIENTE + "/rechazar").with(como("otro-admin", "ADMINISTRADOR")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Esta solicitud ya fue respondida"));
        // ya desbloqueada, ahora el inicio de sesión sí entrega token
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(login("pendiente.demo@ejemplo.cl", "Demo1234")))
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void cambiarClave_conLaActualIncorrecta_responde400_enSuCampo() throws Exception {
        mvc.perform(put("/api/usuarios/yo/clave").with(como(CAMILA, "CLIENTE")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"claveActual\":\"Otra1234\",\"claveNueva\":\"Nueva1234\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.claveActual").value("La contraseña actual no es correcta"));
    }

    @Test
    void preferencias_elNivelMaximoNoBaja_RN33() throws Exception {
        String prefs = "{\"temaNoche\":true,\"notifLugaresCercanos\":true,\"notifNuevasCapsulas\":false,\"seguirUbicacion\":true,"
                + "\"mostrarBloqueados\":true,\"notifSolicitudes\":true,\"notifPuntosListos\":true,\"mostrarInactivos\":true,"
                + "\"tema\":\"CLASICO\",\"nivelMaximoAlcanzado\":%d}";
        mvc.perform(put("/api/usuarios/yo/preferencias").with(como(CAMILA, "CLIENTE")).contentType(MediaType.APPLICATION_JSON)
                        .content(prefs.formatted(4)))
                .andExpect(jsonPath("$.nivelMaximoAlcanzado").value(4));
        mvc.perform(put("/api/usuarios/yo/preferencias").with(como(CAMILA, "CLIENTE")).contentType(MediaType.APPLICATION_JSON)
                        .content(prefs.formatted(2)))
                .andExpect(jsonPath("$.nivelMaximoAlcanzado").value(4))
                .andExpect(jsonPath("$.temaNoche").value(true));
    }

    @Test
    void restablecer_conCodigoQueNoSePidio_responde400() throws Exception {
        mvc.perform(post("/api/auth/restablecer").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"camila.explora@ejemplo.cl\",\"codigo\":\"123456\",\"claveNueva\":\"Nueva1234\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.codigo").value("El código no es válido o ya venció"));
    }

    @Test
    void nombres_devuelveSoloIdYUsername() throws Exception {
        mvc.perform(post("/api/usuarios/nombres").with(como("x", "CLIENTE")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[\"" + CAMILA + "\",\"no-existe\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$['" + CAMILA + "']").value("camila_explora"))
                .andExpect(jsonPath("$['no-existe']").doesNotExist());
    }
}
