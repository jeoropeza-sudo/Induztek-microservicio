package com.induztek.equipos.service;

import com.induztek.equipos.model.Equipo;
import com.induztek.equipos.model.Instalacion;
import com.induztek.equipos.model.Visita;
import com.induztek.equipos.model.VisitaEquipo;
import com.induztek.equipos.repository.EquipoRepository;
import com.induztek.equipos.repository.InstalacionRepository;
import com.induztek.equipos.repository.VisitaEquipoRepository;
import com.induztek.equipos.repository.VisitaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ComprobanteServiceTests {

    @Mock private VisitaRepository visitaRepository;
    @Mock private VisitaEquipoRepository visitaEquipoRepository;
    @Mock private EquipoRepository equipoRepository;
    @Mock private InstalacionRepository instalacionRepository;
    @Mock private AccesoEquiposService accesoService;
    @Mock private ActorContext actorContext;
    @InjectMocks private ComprobanteService comprobanteService;

    @Test
    void generaPdfDeVisitaCerradaConEquiposYDatosDeRecepcion() {
        Visita visita = visita("CERRADA");
        visita.setTemperaturaC(20.5);
        visita.setHumedadPct(45.0);
        visita.setReceptorNombre("Receptor");
        visita.setReceptorRut("11.111.111-1");
        visita.setReceptorCargo("Jefe");
        visita.setDescripcionMantenimiento("Mantención preventiva");
        visita.setMotivoNoRealizada("Ninguno");
        when(visitaRepository.findById(1L)).thenReturn(Optional.of(visita));
        when(instalacionRepository.findById(2L)).thenReturn(Optional.of(
                Instalacion.builder().idInstalacion(2L).nombre("Planta A").direccion("Ruta 1").build()));
        when(visitaEquipoRepository.findByIdVisitaOrderByOrdenAsc(1L)).thenReturn(List.of(
                VisitaEquipo.builder().idVisita(1L).idEquipo(3L).estado("REGISTRADO").build(),
                VisitaEquipo.builder().idVisita(1L).idEquipo(4L).estado("PENDIENTE").build()));
        when(equipoRepository.findById(3L)).thenReturn(Optional.of(equipo(3L)));
        when(equipoRepository.findById(4L)).thenReturn(Optional.empty());

        byte[] pdf = comprobanteService.generar(1L);

        assertTrue(pdf.length > 100);
        assertEquals('%', (char) pdf[0]);
        verify(accesoService).validarInstalacion(2L);
    }

    @Test
    void generaPdfConDatosOpcionalesAusentesYSinInstalacion() {
        Visita visita = visita("REGISTRADA");
        visita.setTipoVisita(null);
        when(visitaRepository.findById(1L)).thenReturn(Optional.of(visita));
        when(instalacionRepository.findById(2L)).thenReturn(Optional.empty());
        when(visitaEquipoRepository.findByIdVisitaOrderByOrdenAsc(1L)).thenReturn(List.of());

        assertTrue(comprobanteService.generar(1L).length > 100);
    }

    @Test
    void rechazaVisitaInexistenteNoAutorizadaOAbierta() {
        when(visitaRepository.findById(9L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> comprobanteService.generar(9L)).getStatusCode());

        when(visitaRepository.findById(1L)).thenReturn(Optional.of(visita("EN_PREPARACION")));
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> comprobanteService.generar(1L)).getStatusCode());

        Visita cerrada = visita("CERRADA");
        when(visitaRepository.findById(2L)).thenReturn(Optional.of(cerrada));
        when(actorContext.rolId()).thenReturn(1L);
        when(actorContext.usuarioId()).thenReturn(99L);
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> comprobanteService.generar(2L)).getStatusCode());
    }

    private Visita visita(String estado) {
        return Visita.builder()
                .idVisita(1L)
                .numeroOt("OT-1")
                .fechaVisita(LocalDateTime.of(2026, 1, 5, 10, 0))
                .idInstalacion(2L)
                .idTecnico(8L)
                .tipoVisita("MANTENCION")
                .estado(estado)
                .build();
    }

    private Equipo equipo(Long id) {
        Equipo equipo = new Equipo();
        equipo.setIdEquipo(id);
        equipo.setTag("TAG-" + id);
        equipo.setTipo("Transformador");
        equipo.setMarca("Marca");
        equipo.setModelo("Modelo");
        return equipo;
    }
}
