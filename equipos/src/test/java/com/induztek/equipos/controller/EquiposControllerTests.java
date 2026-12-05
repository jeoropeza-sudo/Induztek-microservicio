package com.induztek.equipos.controller;

import com.induztek.equipos.dto.AgregarEquipoVisitaRequest;
import com.induztek.equipos.dto.AsignacionRequest;
import com.induztek.equipos.dto.DatosRecepcion;
import com.induztek.equipos.dto.UbicacionRequest;
import com.induztek.equipos.model.Equipo;
import com.induztek.equipos.model.HistorialCambio;
import com.induztek.equipos.model.Instalacion;
import com.induztek.equipos.model.Visita;
import com.induztek.equipos.model.VisitaEquipo;
import com.induztek.equipos.service.ComprobanteService;
import com.induztek.equipos.service.EquipoService;
import com.induztek.equipos.service.InstalacionService;
import com.induztek.equipos.service.VisitaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EquiposControllerTests {

    @Mock private EquipoService equipoService;
    @Mock private InstalacionService instalacionService;
    @Mock private VisitaService visitaService;
    @Mock private ComprobanteService comprobanteService;

    private EquipoController equipoController;
    private InstalacionController instalacionController;
    private AsignacionController asignacionController;
    private VisitaController visitaController;

    @BeforeEach
    void setUp() {
        equipoController = new EquipoController(equipoService);
        instalacionController = new InstalacionController(instalacionService);
        asignacionController = new AsignacionController(instalacionService);
        visitaController = new VisitaController(visitaService, comprobanteService);
    }

    @Test
    void equipoControllerExponeConsultasYMutaciones() {
        Equipo equipo = new Equipo();
        List<Equipo> equipos = List.of(equipo);
        List<HistorialCambio> historial = List.of(new HistorialCambio());
        when(equipoService.listarTodos()).thenReturn(equipos);
        when(equipoService.listarPorCliente(5L)).thenReturn(equipos);
        when(equipoService.listarPorInstalacion(2L)).thenReturn(equipos);
        when(equipoService.buscarPorId(3L)).thenReturn(Optional.of(equipo));
        when(equipoService.buscarPorId(4L)).thenReturn(Optional.empty());
        when(equipoService.historial(3L)).thenReturn(historial);
        when(equipoService.listarPorTecnico(8L)).thenReturn(equipos);
        when(equipoService.guardar(equipo)).thenReturn(equipo);
        when(equipoService.actualizar(3L, equipo)).thenReturn(Optional.of(equipo));
        when(equipoService.actualizar(4L, equipo)).thenReturn(Optional.empty());
        UbicacionRequest ubicacion = new UbicacionRequest();
        when(equipoService.actualizarUbicacion(3L, ubicacion)).thenReturn(Optional.of(equipo));
        when(equipoService.actualizarUbicacion(4L, ubicacion)).thenReturn(Optional.empty());
        when(equipoService.eliminar(3L)).thenReturn(true);
        when(equipoService.eliminar(4L)).thenReturn(false);

        assertEquals(equipos, equipoController.listarTodos().getBody());
        assertEquals(equipos, equipoController.listarPorCliente(5L).getBody());
        assertEquals(equipos, equipoController.listarPorInstalacion(2L).getBody());
        assertEquals(equipo, equipoController.obtenerPorId(3L).getBody());
        assertEquals(HttpStatus.NOT_FOUND, equipoController.obtenerPorId(4L).getStatusCode());
        assertEquals(historial, equipoController.historial(3L).getBody());
        assertEquals(equipos, equipoController.listarPorTecnico(8L).getBody());
        assertEquals(HttpStatus.CREATED, equipoController.crear(equipo).getStatusCode());
        doThrow(new IllegalArgumentException("duplicado")).when(equipoService).guardar(equipo);
        assertEquals(HttpStatus.CONFLICT, equipoController.crear(equipo).getStatusCode());
        assertEquals(equipo, equipoController.actualizar(3L, equipo).getBody());
        assertEquals(HttpStatus.NOT_FOUND, equipoController.actualizar(4L, equipo).getStatusCode());
        assertEquals(equipo, equipoController.actualizarUbicacion(3L, ubicacion).getBody());
        assertEquals(HttpStatus.NOT_FOUND, equipoController.actualizarUbicacion(4L, ubicacion).getStatusCode());
        assertEquals(HttpStatus.NO_CONTENT, equipoController.eliminar(3L).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, equipoController.eliminar(4L).getStatusCode());
    }

    @Test
    void instalacionYAsignacionControllersDeleganSusOperaciones() {
        Instalacion instalacion = Instalacion.builder().idInstalacion(2L).nombre("Planta A").build();
        List<Instalacion> instalaciones = List.of(instalacion);
        when(instalacionService.listarTodas()).thenReturn(instalaciones);
        when(instalacionService.obtener(2L)).thenReturn(instalacion);
        when(instalacionService.historial(2L)).thenReturn(List.of(new HistorialCambio()));
        when(instalacionService.listarPorEmpresa(4L)).thenReturn(instalaciones);
        when(instalacionService.listarPorCliente(5L)).thenReturn(instalaciones);
        when(instalacionService.instalacionesDeTecnico(8L)).thenReturn(instalaciones);
        when(instalacionService.idsInstalacionesTecnico(8L)).thenReturn(List.of(2L));
        when(instalacionService.crear(instalacion)).thenReturn(instalacion);
        when(instalacionService.actualizar(2L, instalacion)).thenReturn(instalacion);
        when(instalacionService.asignarTecnico(8L, new AsignacionRequest(null, List.of(2L))))
                .thenReturn(instalaciones);

        assertEquals(instalaciones, instalacionController.listar());
        assertEquals(instalacion, instalacionController.obtener(2L));
        assertEquals(1, instalacionController.historial(2L).size());
        assertEquals(instalaciones, instalacionController.listarPorEmpresa(4L));
        assertEquals(instalaciones, instalacionController.listarPorCliente(5L));
        assertEquals(instalaciones, instalacionController.listarPorTecnico(8L));
        assertEquals(HttpStatus.CREATED, instalacionController.crear(instalacion).getStatusCode());
        assertEquals(instalacion, instalacionController.actualizar(2L, instalacion));
        instalacionController.desactivar(2L);

        assertEquals(instalaciones, asignacionController.listar(8L));
        assertEquals(List.of(2L), asignacionController.ids(8L));
        assertEquals(instalaciones, asignacionController.asignar(8L, new AsignacionRequest(null, List.of(2L))));
        asignacionController.retirar(8L, 2L);

        verify(instalacionService).desactivar(2L);
        verify(instalacionService).retirarAsignacion(8L, 2L);
    }

    @Test
    void visitaControllerDelegatesFiltradoCicloDeVidaYComprobantePdf() {
        Visita visita = Visita.builder().idVisita(1L).estado("CERRADA").build();
        VisitaEquipo equipoVisita = VisitaEquipo.builder().idVisita(1L).idEquipo(3L).build();
        when(visitaService.listar(2L, 8L, "CERRADA")).thenReturn(List.of(visita));
        when(visitaService.listarPorFecha(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 2)))
                .thenReturn(List.of(visita));
        when(visitaService.obtener(1L)).thenReturn(visita);
        when(visitaService.crear(visita)).thenReturn(visita);
        when(visitaService.actualizar(1L, visita)).thenReturn(visita);
        when(visitaService.agregarEquipo(1L, new AgregarEquipoVisitaRequest(3L, 1))).thenReturn(equipoVisita);
        when(visitaService.equipos(1L)).thenReturn(List.of(equipoVisita));
        when(visitaService.cambiarEstadoEquipo(1L, 3L, "REGISTRADO")).thenReturn(equipoVisita);
        when(visitaService.cerrar(1L)).thenReturn(visita);
        DatosRecepcion recepcion = new DatosRecepcion("R", "1-9", "Jefe", new byte[]{1});
        when(visitaService.registrarRecepcion(1L, recepcion)).thenReturn(visita);
        when(visitaService.registrar(1L)).thenReturn(visita);
        when(comprobanteService.generar(1L)).thenReturn(new byte[]{1, 2, 3});

        assertEquals(List.of(visita), visitaController.listar(2L, 8L, "CERRADA"));
        assertEquals(List.of(visita), visitaController.listarPorFecha(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 2)));
        assertEquals(visita, visitaController.obtener(1L));
        assertEquals(visita, visitaController.crear(visita));
        assertEquals(visita, visitaController.actualizar(1L, visita));
        assertEquals(equipoVisita, visitaController.agregarEquipo(1L, new AgregarEquipoVisitaRequest(3L, 1)));
        assertEquals(List.of(equipoVisita), visitaController.equipos(1L));
        visitaController.retirarEquipo(1L, 3L);
        assertEquals(equipoVisita, visitaController.cambiarEstadoEquipo(1L, 3L, "REGISTRADO"));
        assertEquals(visita, visitaController.cerrar(1L));
        assertEquals(visita, visitaController.registrarRecepcion(1L, recepcion));

        var pdf = visitaController.comprobante(1L);
        assertEquals(HttpStatus.OK, pdf.getStatusCode());
        assertArrayEquals(new byte[]{1, 2, 3}, pdf.getBody());
        assertEquals("application/pdf", pdf.getHeaders().getContentType().toString());
        assertTrue(pdf.getHeaders().getFirst("Content-Disposition").contains("visita-1.pdf"));
        assertEquals(visita, visitaController.registrar(1L));
    }
}
