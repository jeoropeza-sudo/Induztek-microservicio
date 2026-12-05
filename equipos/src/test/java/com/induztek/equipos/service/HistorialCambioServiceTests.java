package com.induztek.equipos.service;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.induztek.equipos.model.Equipo;
import com.induztek.equipos.model.HistorialCambio;
import com.induztek.equipos.repository.HistorialCambioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HistorialCambioServiceTests {

    @Mock private HistorialCambioRepository repository;
    @Mock private ActorContext actorContext;
    private HistorialCambioService historialService;

    @BeforeEach
    void setUp() {
        historialService = new HistorialCambioService(repository, new ObjectMapper(), actorContext);
    }

    @Test
    void serializaLosEstadosAnteriorYNuevoYGuardaElActor() {
        when(actorContext.usuarioId()).thenReturn(42L);

        historialService.registrar("EQUIPO", 7L, "CAMBIO", new Estado("antes"), new Estado("despues"));

        ArgumentCaptor<HistorialCambio> captor = ArgumentCaptor.forClass(HistorialCambio.class);
        verify(repository).save(captor.capture());
        assertEquals("EQUIPO", captor.getValue().getTipoEntidad());
        assertEquals(7L, captor.getValue().getEntidadId());
        assertEquals("CAMBIO", captor.getValue().getAccion());
        assertEquals(42L, captor.getValue().getActorId());
        assertEquals("{\"nombre\":\"antes\"}", captor.getValue().getDatosAntes());
        assertEquals("{\"nombre\":\"despues\"}", captor.getValue().getDatosDespues());
    }

    @Test
    void registraValoresNulosYListaElHistorial() {
        when(actorContext.usuarioId()).thenReturn(null);
        List<HistorialCambio> esperado = List.of(new HistorialCambio());
        when(repository.findByTipoEntidadAndEntidadIdOrderByFechaDesc("VISITA", 3L)).thenReturn(esperado);

        historialService.registrar("VISITA", 3L, "ALTA", null, null);

        ArgumentCaptor<HistorialCambio> captor = ArgumentCaptor.forClass(HistorialCambio.class);
        verify(repository).save(captor.capture());
        assertNull(captor.getValue().getDatosAntes());
        assertNull(captor.getValue().getDatosDespues());
        assertEquals(esperado, historialService.listar("VISITA", 3L));
    }

    @Test
    void informaErrorSiNoPuedeSerializarElCambio() {
        SimpleModule module = new SimpleModule();
        module.addSerializer(Equipo.class, new JsonSerializer<>() {
            @Override
            public void serialize(Equipo value, JsonGenerator generator, SerializerProvider serializers)
                    throws IOException {
                throw new IOException("fallo de serialización");
            }
        });
        HistorialCambioService service = new HistorialCambioService(
                repository, new ObjectMapper().registerModule(module), actorContext);

        assertThrows(IllegalStateException.class,
                () -> service.registrar("EQUIPO", 1L, "CAMBIO", null, new Equipo()));
        verify(repository, org.mockito.Mockito.never()).save(any(HistorialCambio.class));
    }

    private record Estado(String nombre) {
    }
}
