package com.cookingplastic.triskeledu.contenido.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.cookingplastic.triskeledu.contenido.client.ProgresoCliente;
import com.cookingplastic.triskeledu.contenido.dto.PuntoDtos.PuntoRespuesta;
import com.cookingplastic.triskeledu.contenido.dto.PuntoDtos.PuntoSolicitud;
import com.cookingplastic.triskeledu.contenido.exception.Errores.ReglaNegocio;
import com.cookingplastic.triskeledu.contenido.exception.Errores.SinPermiso;
import com.cookingplastic.triskeledu.contenido.model.Capsula;
import com.cookingplastic.triskeledu.contenido.model.Enums.CategoriaCapsula;
import com.cookingplastic.triskeledu.contenido.model.Enums.EstadoAdminPunto;
import com.cookingplastic.triskeledu.contenido.model.Enums.EstadoCapsula;
import com.cookingplastic.triskeledu.contenido.model.Enums.Rol;
import com.cookingplastic.triskeledu.contenido.model.Enums.TipoPuntoInteres;
import com.cookingplastic.triskeledu.contenido.model.PuntoInteres;
import com.cookingplastic.triskeledu.contenido.repository.CapsulaRepository;
import com.cookingplastic.triskeledu.contenido.repository.PuntoInteresRepository;
import com.cookingplastic.triskeledu.contenido.security.FirmaQr;
import com.cookingplastic.triskeledu.contenido.security.UsuarioActual;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

// Prueba unitaria de las reglas de PuntoService. Los repositorios y ms-progreso se simulan con Mockito:
// no hay base de datos ni red, solo la lógica. Cada prueba sigue Preparar - Actuar - Verificar
@ExtendWith(MockitoExtension.class)
class PuntoServiceTest {

    private static final UsuarioActual ADMIN = new UsuarioActual("admin-1", Rol.ADMINISTRADOR);
    private static final UsuarioActual CREADOR = new UsuarioActual("creador-1", Rol.CREADOR);
    private static final UsuarioActual CLIENTE = new UsuarioActual("cliente-1", Rol.CLIENTE);
    private static final FirmaQr FIRMA = new FirmaQr("clave-qr-pruebas");

    @Mock
    PuntoInteresRepository puntos;
    @Mock
    CapsulaRepository capsulas;
    @Mock
    ProgresoCliente progreso;
    @Mock
    ImagenService imagenes;

    PuntoService servicio;

    @BeforeEach
    void preparar() {
        servicio = new PuntoService(puntos, capsulas, progreso, FIRMA, imagenes);
    }

    @Test
    void listar_elClienteSoloVeLosActivos_yElCreadorTambienLosSinCapsula() {
        PuntoInteres activo = punto("p1", capsula("c1", EstadoCapsula.PUBLICADA, "otro"), true);
        PuntoInteres inactivo = punto("p2", capsula("c2", EstadoCapsula.PUBLICADA, "otro"), false);
        PuntoInteres sinCapsula = punto("p3", null, false);
        when(puntos.findAllByOrderByNombreAsc()).thenReturn(List.of(activo, inactivo, sinCapsula));

        assertThat(servicio.listar(CLIENTE)).extracting(PuntoRespuesta::id).containsExactly("p1");
        assertThat(servicio.listar(CREADOR)).extracting(PuntoRespuesta::id).containsExactly("p1", "p3");
        assertThat(servicio.listar(ADMIN)).hasSize(3);
    }

    @Test
    void crear_sinCodigoQr_generaElSiguienteNumero_yNaceSinCapsula() {
        when(puntos.codigosQr()).thenReturn(List.of("TRISKEL-PI-001", "TRISKEL-PI-016", "OTRO"));
        when(puntos.save(any())).thenAnswer(i -> i.getArgument(0));

        PuntoRespuesta creado = servicio.crear(solicitud(null, null), ADMIN);

        // el administrador recibe el código firmado, que es el que se imprime (SEG-03)
        assertThat(creado.codigoQr()).isEqualTo(FIRMA.firmar("TRISKEL-PI-017"));
        assertThat(creado.estado()).isEqualTo(EstadoAdminPunto.SIN_CAPSULA);
        assertThat(creado.activo()).isFalse();
    }

    @Test
    void crear_unClienteRecibe403() {
        assertThatThrownBy(() -> servicio.crear(solicitud(null, null), CLIENTE)).isInstanceOf(SinPermiso.class);
        verify(puntos, never()).save(any());
    }

    @Test
    void crear_conUnaCapsulaEnBorrador_seRechaza() {
        when(puntos.codigosQr()).thenReturn(List.of());
        when(capsulas.findById("c1")).thenReturn(Optional.of(capsula("c1", EstadoCapsula.BORRADOR, "otro")));

        assertThatThrownBy(() -> servicio.crear(solicitud(null, "c1"), ADMIN))
                .isInstanceOf(ReglaNegocio.class)
                .hasMessage("Es un borrador: publícala primero");
    }

    @Test
    void crear_conUnaCapsulaDeOtroPunto_seRechaza_RN20() {
        when(puntos.codigosQr()).thenReturn(List.of());
        when(capsulas.findById("c1")).thenReturn(Optional.of(capsula("c1", EstadoCapsula.PUBLICADA, "otro")));
        when(puntos.findByCapsulaId("c1")).thenReturn(Optional.of(punto("p9", null, false)));

        assertThatThrownBy(() -> servicio.crear(solicitud(null, "c1"), ADMIN))
                .isInstanceOf(ReglaNegocio.class)
                .hasMessageStartingWith("Ya está asociada a");
    }

    @Test
    void activar_unPuntoSinCapsula_explicaLoQueFalta_RN14() {
        when(puntos.findById("p1")).thenReturn(Optional.of(punto("p1", null, false)));

        assertThatThrownBy(() -> servicio.cambiarActivo("p1", true, ADMIN))
                .isInstanceOf(ReglaNegocio.class)
                .hasMessage("Para activarlo falta: cápsula");
    }

    @Test
    void activar_unPuntoCompleto_loDejaActivo() {
        when(puntos.findById("p1")).thenReturn(Optional.of(punto("p1", capsula("c1", EstadoCapsula.PUBLICADA, "otro"), false)));
        when(puntos.save(any())).thenAnswer(i -> i.getArgument(0));

        assertThat(servicio.cambiarActivo("p1", true, ADMIN).estado()).isEqualTo(EstadoAdminPunto.ACTIVO);
    }

    @Test
    void asociar_elCreadorNoPuedeUsarUnaCapsulaAjena_RN28() {
        when(puntos.findById("p1")).thenReturn(Optional.of(punto("p1", null, false)));
        when(capsulas.findById("c1")).thenReturn(Optional.of(capsula("c1", EstadoCapsula.PUBLICADA, "otro-creador")));

        assertThatThrownBy(() -> servicio.asociarCapsula("p1", "c1", CREADOR)).isInstanceOf(SinPermiso.class);
    }

    @Test
    void asociar_elCreadorConSuCapsula_dejaElPuntoInactivo() {
        Capsula propia = capsula("c1", EstadoCapsula.PUBLICADA, CREADOR.id());
        when(puntos.findById("p1")).thenReturn(Optional.of(punto("p1", null, false)));
        when(capsulas.findById("c1")).thenReturn(Optional.of(propia));
        when(puntos.findByCapsulaId("c1")).thenReturn(Optional.empty());
        when(puntos.save(any())).thenAnswer(i -> i.getArgument(0));

        PuntoRespuesta r = servicio.asociarCapsula("p1", "c1", CREADOR);

        assertThat(r.estado()).isEqualTo(EstadoAdminPunto.INACTIVO);
        assertThat(r.capsulaId()).isEqualTo("c1");
    }

    @Test
    void eliminar_unPuntoConEscaneos_noSeBorra_RN30() {
        PuntoInteres p = punto("p1", null, false);
        when(puntos.findById("p1")).thenReturn(Optional.of(p));
        when(progreso.tieneEscaneos("p1", "token")).thenReturn(true);

        assertThatThrownBy(() -> servicio.eliminar("p1", ADMIN, "token"))
                .isInstanceOf(ReglaNegocio.class)
                .hasMessage("Ya hay usuarios con progreso aquí: desactívalo en vez de eliminarlo");
        verify(puntos, never()).delete(any());
    }

    @Test
    void eliminar_unPuntoSinEscaneos_loBorra() {
        PuntoInteres p = punto("p1", null, false);
        when(puntos.findById("p1")).thenReturn(Optional.of(p));
        when(progreso.tieneEscaneos("p1", "token")).thenReturn(false);

        servicio.eliminar("p1", ADMIN, "token");

        verify(puntos).delete(p);
        verify(imagenes).borrar("android.resource://imagen");
    }

    // ---------- ADM-03: la imagen anterior no queda ocupando espacio en el servidor ----------

    @Test
    void cambiarLaImagen_borraLaAnterior() {
        PuntoInteres p = punto("001", null, false);
        p.setImagenUri("/api/puntos/imagenes/vieja.webp");
        when(puntos.findById("001")).thenReturn(Optional.of(p));
        when(puntos.save(any())).thenAnswer(i -> i.getArgument(0));

        servicio.actualizar("001", solicitud(null, null), ADMIN);

        assertThat(p.getImagenUri()).isEqualTo("android.resource://imagen");
        verify(imagenes).borrar("/api/puntos/imagenes/vieja.webp");
    }

    @Test
    void editarSinCambiarLaImagen_noBorraNada() {
        PuntoInteres p = punto("001", null, false);
        when(puntos.findById("001")).thenReturn(Optional.of(p));
        when(puntos.save(any())).thenAnswer(i -> i.getArgument(0));

        servicio.actualizar("001", solicitud(null, null), ADMIN);

        verify(imagenes, never()).borrar(any());
    }

    @Test
    void siElPuntoNoSePuedeEliminar_suImagenNoSeBorra() {
        PuntoInteres p = punto("p1", null, false);
        when(puntos.findById("p1")).thenReturn(Optional.of(p));
        when(progreso.tieneEscaneos("p1", "token")).thenReturn(true);

        assertThatThrownBy(() -> servicio.eliminar("p1", ADMIN, "token")).isInstanceOf(ReglaNegocio.class);
        verify(imagenes, never()).borrar(any());
    }

    // ---------- datos de prueba ----------

    private static PuntoSolicitud solicitud(String codigoQr, String capsulaId) {
        return new PuntoSolicitud(null, "Plaza de prueba", null, TipoPuntoInteres.MONUMENTO, -33.44, -70.65, 540.0,
                "android.resource://imagen", null, codigoQr, capsulaId);
    }

    // ---------- SEG-03: quién recibe el QR firmado ----------

    @Test
    void elQrFirmado_soloLoVenElAdministradorYElCreadorDueno() {
        PuntoInteres moneda = punto("001", capsula("c1", EstadoCapsula.PUBLICADA, "creador-1"), true);
        when(puntos.findById("001")).thenReturn(Optional.of(moneda));
        UsuarioActual otroCreador = new UsuarioActual("creador-2", Rol.CREADOR);

        assertThat(servicio.obtener("001", ADMIN).codigoQr()).isEqualTo(FIRMA.firmar("TRISKEL-PI-001"));
        assertThat(servicio.obtener("001", CREADOR).codigoQr()).isEqualTo(FIRMA.firmar("TRISKEL-PI-001"));
        assertThat(servicio.obtener("001", otroCreador).codigoQr()).isEqualTo("TRISKEL-PI-001");
        assertThat(servicio.obtener("001", CLIENTE).codigoQr()).isEqualTo("TRISKEL-PI-001");
    }

    @Test
    void buscarPorElQrImpreso_usaElCodigoSinLaFirma() {
        PuntoInteres moneda = punto("001", capsula("c1", EstadoCapsula.PUBLICADA, "otro"), true);
        when(puntos.findByCodigoQr("TRISKEL-PI-001")).thenReturn(Optional.of(moneda));

        assertThat(servicio.porCodigoQr(FIRMA.firmar("TRISKEL-PI-001"), CLIENTE).id()).isEqualTo("001");
    }

    @Test
    void editarConElCodigoFirmado_guardaElCodigoSinFirma() {
        PuntoInteres moneda = punto("001", null, false);
        when(puntos.findById("001")).thenReturn(Optional.of(moneda));
        when(puntos.save(any())).thenAnswer(i -> i.getArgument(0));

        servicio.actualizar("001", solicitud(FIRMA.firmar("TRISKEL-PI-001"), null), ADMIN);

        assertThat(moneda.getCodigoQr()).isEqualTo("TRISKEL-PI-001");
    }

    private static Capsula capsula(String id, EstadoCapsula estado, String creadorId) {
        Capsula c = new Capsula();
        c.setId(id);
        c.setTitulo("Cápsula " + id);
        c.setUrlStream("https://drive.google.com/file/d/abc/view");
        c.setCategoria(CategoriaCapsula.QUE_ES_IA);
        c.setDuracionSegundos(90);
        c.setEstado(estado);
        c.setCreadorId(creadorId);
        return c;
    }

    private static PuntoInteres punto(String id, Capsula capsula, boolean activo) {
        PuntoInteres p = new PuntoInteres();
        p.setId(id);
        p.setNombre("Punto " + id);
        p.setTipo(TipoPuntoInteres.MONUMENTO);
        p.setImagenUri("android.resource://imagen");
        p.setCodigoQr("TRISKEL-PI-" + id);
        p.setCapsula(capsula);
        p.setActivo(activo);
        return p;
    }
}
