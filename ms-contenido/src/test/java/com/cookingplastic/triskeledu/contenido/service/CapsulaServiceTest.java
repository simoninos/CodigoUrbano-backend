package com.cookingplastic.triskeledu.contenido.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.cookingplastic.triskeledu.contenido.dto.CapsulaDtos.CapsulaRespuesta;
import com.cookingplastic.triskeledu.contenido.dto.CapsulaDtos.CapsulaSolicitud;
import com.cookingplastic.triskeledu.contenido.exception.Errores.ReglaNegocio;
import com.cookingplastic.triskeledu.contenido.exception.Errores.SinPermiso;
import com.cookingplastic.triskeledu.contenido.model.Capsula;
import com.cookingplastic.triskeledu.contenido.model.Enums.CategoriaCapsula;
import com.cookingplastic.triskeledu.contenido.model.Enums.EstadoAdminPunto;
import com.cookingplastic.triskeledu.contenido.model.Enums.EstadoCapsula;
import com.cookingplastic.triskeledu.contenido.model.Enums.Rol;
import com.cookingplastic.triskeledu.contenido.model.PuntoInteres;
import com.cookingplastic.triskeledu.contenido.repository.CapsulaRepository;
import com.cookingplastic.triskeledu.contenido.repository.PuntoInteresRepository;
import com.cookingplastic.triskeledu.contenido.security.UsuarioActual;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

// Reglas de las cápsulas del creador (CRE-02 a CRE-06, RN-21), con los repositorios simulados
@ExtendWith(MockitoExtension.class)
class CapsulaServiceTest {

    private static final UsuarioActual CREADOR = new UsuarioActual("creador-1", Rol.CREADOR);
    private static final UsuarioActual ADMIN = new UsuarioActual("admin-1", Rol.ADMINISTRADOR);

    @Mock
    CapsulaRepository capsulas;
    @Mock
    PuntoInteresRepository puntos;

    CapsulaService servicio;

    @BeforeEach
    void preparar() {
        servicio = new CapsulaService(capsulas, puntos);
    }

    @Test
    void crear_nacenEnBorrador_yElDuenoEsQuienLaCrea() {
        when(capsulas.save(any())).thenAnswer(i -> i.getArgument(0));

        CapsulaRespuesta r = servicio.crear(solicitud(), CREADOR);

        assertThat(r.estado()).isEqualTo(EstadoCapsula.BORRADOR);
        assertThat(r.creadorId()).isEqualTo(CREADOR.id());
        assertThat(r.titulo()).isEqualTo("Qué es la IA");
    }

    @Test
    void crear_unAdministradorNoCreaCapsulas_BKD05() {
        assertThatThrownBy(() -> servicio.crear(solicitud(), ADMIN)).isInstanceOf(SinPermiso.class);
    }

    @Test
    void publicar_unaCapsulaAjena_da403() {
        when(capsulas.findById("c1")).thenReturn(Optional.of(capsula(EstadoCapsula.BORRADOR, "otro")));

        assertThatThrownBy(() -> servicio.publicar("c1", CREADOR)).isInstanceOf(SinPermiso.class);
    }

    @Test
    void publicar_unBorradorPropio_quedaPublicadaConFecha() {
        when(capsulas.findById("c1")).thenReturn(Optional.of(capsula(EstadoCapsula.BORRADOR, CREADOR.id())));
        when(capsulas.save(any())).thenAnswer(i -> i.getArgument(0));

        CapsulaRespuesta r = servicio.publicar("c1", CREADOR);

        assertThat(r.estado()).isEqualTo(EstadoCapsula.PUBLICADA);
        assertThat(r.publicadaEn()).isNotNull();
    }

    @Test
    void retirar_siEstaEnUnPuntoActivo_seBloquea_RN21() {
        Capsula c = capsula(EstadoCapsula.PUBLICADA, CREADOR.id());
        when(capsulas.findById("c1")).thenReturn(Optional.of(c));
        when(puntos.findByCapsulaId("c1")).thenReturn(Optional.of(punto(c, true)));

        assertThatThrownBy(() -> servicio.retirar("c1", CREADOR))
                .isInstanceOf(ReglaNegocio.class)
                .hasMessage("Pide al administrador que lo desactive");
    }

    @Test
    void retirar_siEstaEnUnPuntoInactivo_loDejaSinCapsula_RN21() {
        Capsula c = capsula(EstadoCapsula.PUBLICADA, CREADOR.id());
        PuntoInteres p = punto(c, false);
        when(capsulas.findById("c1")).thenReturn(Optional.of(c));
        when(puntos.findByCapsulaId("c1")).thenReturn(Optional.of(p)).thenReturn(Optional.empty());
        when(capsulas.save(any())).thenAnswer(i -> i.getArgument(0));

        CapsulaRespuesta r = servicio.retirar("c1", CREADOR);

        assertThat(r.estado()).isEqualTo(EstadoCapsula.BORRADOR);
        assertThat(p.estado()).isEqualTo(EstadoAdminPunto.SIN_CAPSULA);
        verify(puntos).save(p);
    }

    @Test
    void eliminar_unaPublicada_pideRetirarlaAntes() {
        when(capsulas.findById("c1")).thenReturn(Optional.of(capsula(EstadoCapsula.PUBLICADA, CREADOR.id())));

        assertThatThrownBy(() -> servicio.eliminar("c1", CREADOR)).isInstanceOf(ReglaNegocio.class);
        verify(capsulas, never()).delete(any());
    }

    private static CapsulaSolicitud solicitud() {
        return new CapsulaSolicitud(null, "  Qué es la IA ", "", "https://drive.google.com/file/d/abc/view",
                CategoriaCapsula.QUE_ES_IA, 120);
    }

    private static Capsula capsula(EstadoCapsula estado, String creadorId) {
        Capsula c = new Capsula();
        c.setId("c1");
        c.setTitulo("Cápsula");
        c.setUrlStream("https://drive.google.com/file/d/abc/view");
        c.setCategoria(CategoriaCapsula.QUE_ES_IA);
        c.setDuracionSegundos(90);
        c.setEstado(estado);
        c.setCreadorId(creadorId);
        return c;
    }

    private static PuntoInteres punto(Capsula c, boolean activo) {
        PuntoInteres p = new PuntoInteres();
        p.setId("p1");
        p.setNombre("La Moneda");
        p.setCapsula(c);
        p.setActivo(activo);
        return p;
    }
}
