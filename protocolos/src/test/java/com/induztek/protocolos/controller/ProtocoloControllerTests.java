package com.induztek.protocolos.controller;

import com.induztek.protocolos.dto.ActualizarEstadoRequest;
import com.induztek.protocolos.dto.CrearProtocoloRequest;
import com.induztek.protocolos.dto.ProtocoloDetalleResponse;
import com.induztek.protocolos.model.Medicion;
import com.induztek.protocolos.model.Protocolo;
import com.induztek.protocolos.service.ProtocoloService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProtocoloControllerTests {

    @Mock
    private ProtocoloService service;

    private ProtocoloController controller;

    @BeforeEach
    void setUp() {
        controller = new ProtocoloController(service);
    }

    @Test
    void delegaConsultasYDevuelveNotFoundParaIdsInexistentes() {
        ProtocoloDetalleResponse detalle = new ProtocoloDetalleResponse();
        Protocolo protocolo = new Protocolo();
        Medicion medicion = Medicion.builder().tipoPrueba("continuidad").build();
        when(service.buscarPorId(8L)).thenReturn(Optional.of(detalle));
        when(service.buscarPorId(9L)).thenReturn(Optional.empty());
        when(service.formalizar(8L)).thenReturn(Optional.of(protocolo));
        when(service.formalizar(9L)).thenReturn(Optional.empty());
        when(service.eliminar(8L)).thenReturn(true);
        when(service.eliminar(9L)).thenReturn(false);

        assertEquals(HttpStatus.OK, controller.listarTodos().getStatusCode());
        assertEquals(detalle, controller.obtenerPorId(8L).getBody());
        assertEquals(HttpStatus.NOT_FOUND, controller.obtenerPorId(9L).getStatusCode());
        assertEquals(HttpStatus.OK, controller.listarPorEquipo(4L).getStatusCode());
        assertEquals(HttpStatus.OK, controller.listarPorCliente(5L).getStatusCode());
        assertEquals(HttpStatus.OK, controller.listarPorVisita(6L).getStatusCode());
        assertEquals(HttpStatus.OK, controller.listarMediciones(8L).getStatusCode());
        assertEquals(HttpStatus.OK, controller.formalizar(8L).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, controller.formalizar(9L).getStatusCode());
        assertEquals(HttpStatus.NO_CONTENT, controller.eliminar(8L).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, controller.eliminar(9L).getStatusCode());

        verify(service).listarTodos();
        verify(service).listarPorEquipo(4L);
        verify(service).listarPorCliente(5L);
        verify(service).listarPorVisita(6L);
        verify(service).listarMediciones(8L);
    }

    @Test
    void creaProtocolosYActualizaSuEstado() {
        Protocolo protocolo = new Protocolo();
        CrearProtocoloRequest request = new CrearProtocoloRequest(protocolo, List.of());
        when(service.guardar(protocolo)).thenReturn(protocolo);
        when(service.guardarConMediciones(request)).thenReturn(protocolo);
        when(service.cambiarEstado(8L, "OBSERVADO", "Revisar"))
                .thenReturn(protocolo);

        assertEquals(HttpStatus.CREATED, controller.crear(protocolo).getStatusCode());
        assertEquals(HttpStatus.CREATED, controller.crearConMediciones(request).getStatusCode());
        assertEquals(HttpStatus.OK, controller.cambiarEstado(
                8L, new ActualizarEstadoRequest("OBSERVADO", "Revisar")).getStatusCode());

        verify(service).guardar(protocolo);
        verify(service).guardarConMediciones(request);
        verify(service).cambiarEstado(8L, "OBSERVADO", "Revisar");
    }
}
