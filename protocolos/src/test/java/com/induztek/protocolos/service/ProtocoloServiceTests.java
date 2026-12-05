package com.induztek.protocolos.service;

import com.induztek.protocolos.client.EquipoClient;
import com.induztek.protocolos.client.InstrumentoClient;
import com.induztek.protocolos.client.UsuarioClient;
import com.induztek.protocolos.dto.CrearProtocoloRequest;
import com.induztek.protocolos.model.HistorialEstado;
import com.induztek.protocolos.model.Medicion;
import com.induztek.protocolos.model.Protocolo;
import com.induztek.protocolos.repository.HistorialEstadoRepository;
import com.induztek.protocolos.repository.MedicionRepository;
import com.induztek.protocolos.repository.ProtocoloRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProtocoloServiceTests {

    @Mock
    private ProtocoloRepository repository;
    @Mock
    private EquipoClient equipoClient;
    @Mock
    private UsuarioClient usuarioClient;
    @Mock
    private MedicionRepository medicionRepository;
    @Mock
    private HistorialEstadoRepository historialRepository;
    @Mock
    private InstrumentoClient instrumentoClient;
    @Mock
    private ActorContext actorContext;
    @InjectMocks
    private ProtocoloService protocoloService;

    @Test
    void guardarRechazaProtocoloSinEquipoAntesDeLlamadasRemotas() {
        Protocolo protocolo = new Protocolo();

        assertThrows(ResponseStatusException.class, () ->
                protocoloService.guardarConMediciones(new CrearProtocoloRequest(protocolo, List.of())));

        verifyNoInteractions(repository, equipoClient, usuarioClient, medicionRepository, instrumentoClient, actorContext);
    }

    @Test
    void guardarProtocoloCompletaValoresPredeterminadosYRegistraHistorial() {
        Protocolo protocolo = protocoloValido();
        when(actorContext.esAdministrador()).thenReturn(true);
        when(actorContext.rolId()).thenReturn(3L);
        when(actorContext.usuarioId()).thenReturn(7L);
        when(repository.save(protocolo)).thenReturn(protocolo);

        Protocolo guardado = protocoloService.guardarConMediciones(
                new CrearProtocoloRequest(protocolo, null));

        assertEquals("REGISTRADO_EN_TERRENO", guardado.getEstado());
        assertEquals("APROBADO", guardado.getResultadoGlobal());
        assertTrue(guardado.getUuidSync() != null && !guardado.getUuidSync().isBlank());
        verify(historialRepository).save(any(HistorialEstado.class));
        verify(medicionRepository, never()).deleteByIdProtocolo(any());
    }

    @Test
    void guardarProtocoloIdempotenteDevuelveElRegistroConElMismoUuid() {
        Protocolo solicitud = protocoloValido();
        solicitud.setUuidSync("uuid-existente");
        Protocolo existente = protocoloValido();
        existente.setIdProtocolo(8L);
        existente.setUuidSync("uuid-existente");
        when(actorContext.esAdministrador()).thenReturn(true);
        when(actorContext.rolId()).thenReturn(3L);
        when(repository.findByUuidSync("uuid-existente")).thenReturn(Optional.of(existente));

        Protocolo resultado = protocoloService.guardarConMediciones(
                new CrearProtocoloRequest(solicitud, List.of()));

        assertEquals(8L, resultado.getIdProtocolo());
        verify(repository, never()).save(any(Protocolo.class));
    }

    @Test
    void guardarRechazaTecnicoAusente() {
        Protocolo protocolo = protocoloValido();
        protocolo.setIdTecnico(null);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> protocoloService.guardarConMediciones(new CrearProtocoloRequest(protocolo, List.of()))
        );

        assertEquals(400, error.getStatusCode().value());
    }

    @Test
    void guardarRechazaEquipoQueNoPerteneceALaVisita() {
        when(actorContext.esAdministrador()).thenReturn(true);
        Protocolo protocolo = protocoloValido();
        protocolo.setIdVisita(11L);
        when(equipoClient.visitaContieneEquipo(11L, 4L)).thenReturn(false);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> protocoloService.guardarConMediciones(new CrearProtocoloRequest(protocolo, List.of()))
        );

        assertEquals(400, error.getStatusCode().value());
        verify(repository, never()).save(any(Protocolo.class));
    }

    @Test
    void guardarRechazaTecnicoQueNoCorrespondeAlActor() {
        Protocolo protocolo = protocoloValido();
        when(actorContext.esAdministrador()).thenReturn(false);
        when(actorContext.rolId()).thenReturn(1L);
        when(actorContext.usuarioId()).thenReturn(9L);
        when(equipoClient.listarPorTecnico(9L)).thenReturn(List.of(equipo(4L)));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> protocoloService.guardarConMediciones(new CrearProtocoloRequest(protocolo, List.of()))
        );

        assertEquals(403, error.getStatusCode().value());
        verify(repository, never()).save(any(Protocolo.class));
    }

    @Test
    void guardarVinculaYPersisteCadaMedicion() {
        Protocolo protocolo = protocoloValido();
        when(actorContext.esAdministrador()).thenReturn(true);
        when(actorContext.rolId()).thenReturn(3L);
        when(actorContext.usuarioId()).thenReturn(7L);
        when(repository.save(protocolo)).thenAnswer(invocation -> {
            protocolo.setIdProtocolo(8L);
            return protocolo;
        });
        Medicion medicion = Medicion.builder().idMedicion(99L).tipoPrueba("continuidad").build();

        protocoloService.guardarConMediciones(
                new CrearProtocoloRequest(protocolo, List.of(medicion)));

        assertNull(medicion.getIdMedicion());
        assertEquals(8L, medicion.getIdProtocolo());
        verify(medicionRepository).deleteByIdProtocolo(8L);
        verify(medicionRepository).save(medicion);
    }

    @Test
    void guardarRechazaMedicionSinTipoDePrueba() {
        Protocolo protocolo = protocoloValido();
        protocolo.setIdProtocolo(8L);
        when(actorContext.esAdministrador()).thenReturn(true);
        when(actorContext.rolId()).thenReturn(3L);
        when(repository.save(protocolo)).thenReturn(protocolo);
        Medicion medicion = Medicion.builder().build();

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> protocoloService.guardarConMediciones(
                        new CrearProtocoloRequest(protocolo, List.of(medicion)))
        );

        assertEquals(400, error.getStatusCode().value());
        verify(medicionRepository).deleteByIdProtocolo(8L);
        verify(medicionRepository, never()).save(any(Medicion.class));
    }

    @Test
    void listarPorClienteImpideConsultarOtroCliente() {
        when(actorContext.rolId()).thenReturn(2L);
        when(actorContext.usuarioId()).thenReturn(20L);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> protocoloService.listarPorCliente(21L)
        );

        assertEquals(403, error.getStatusCode().value());
        verifyNoInteractions(equipoClient, repository);
    }

    @Test
    void enriquecerDetalleUsaValoresAlternativosSiNoHayDatosRemotos() {
        Protocolo protocolo = protocoloValido();
        protocolo.setIdProtocolo(8L);
        when(equipoClient.obtenerPorId(4L)).thenReturn(null);
        when(usuarioClient.obtenerPorId(7L)).thenReturn(null);
        when(historialRepository.findByIdProtocoloOrderByIdAsc(8L)).thenReturn(List.of());

        var detalle = protocoloService.enriquecerDetalle(protocolo);

        assertEquals("Equipo #4", detalle.getCodigoEquipo());
        assertEquals("Desconocido", detalle.getTipoEquipo());
        assertEquals("Sin instalación", detalle.getInstalacion());
        assertEquals("Técnico #7", detalle.getNombreTecnico());
    }

    @Test
    void formalizarRechazaProtocoloSinMediciones() {
        Protocolo protocolo = protocoloValido();
        protocolo.setIdProtocolo(8L);
        protocolo.setEstado("REGISTRADO");
        when(actorContext.esAdministrador()).thenReturn(true);
        when(repository.findById(8L)).thenReturn(Optional.of(protocolo));
        when(medicionRepository.findByIdProtocoloOrderByIdMedicionAsc(8L)).thenReturn(List.of());

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> protocoloService.formalizar(8L)
        );

        assertEquals(409, error.getStatusCode().value());
        verify(repository, never()).save(protocolo);
    }

    @Test
    void formalizarDevuelveElProtocoloQueYaEstaFormalizado() {
        Protocolo protocolo = protocoloValido();
        protocolo.setIdProtocolo(8L);
        protocolo.setEstado("FORMALIZADO");
        when(actorContext.esAdministrador()).thenReturn(true);
        when(repository.findById(8L)).thenReturn(Optional.of(protocolo));

        Optional<Protocolo> resultado = protocoloService.formalizar(8L);

        assertTrue(resultado.isPresent());
        assertEquals("FORMALIZADO", resultado.get().getEstado());
        verifyNoInteractions(medicionRepository, instrumentoClient);
    }

    @Test
    void cambiarEstadoRechazaTransicionesInvalidasYMotivosVacios() {
        Protocolo formalizado = protocoloValido();
        formalizado.setIdProtocolo(8L);
        formalizado.setEstado("FORMALIZADO");
        when(actorContext.esAdministrador()).thenReturn(true);
        when(repository.findById(8L)).thenReturn(Optional.of(formalizado));

        assertThrows(ResponseStatusException.class,
                () -> protocoloService.cambiarEstado(8L, "OBSERVADO", "motivo"));

        Protocolo registrado = protocoloValido();
        registrado.setIdProtocolo(9L);
        registrado.setEstado("REGISTRADO");
        when(repository.findById(9L)).thenReturn(Optional.of(registrado));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> protocoloService.cambiarEstado(9L, "OBSERVADO", " ")
        );

        assertEquals(400, error.getStatusCode().value());
    }

    @Test
    void eliminarDevuelveFalseCuandoElProtocoloNoExiste() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertFalse(protocoloService.eliminar(99L));

        verifyNoInteractions(medicionRepository);
    }

    @Test
    void formalizarGuardaEstadoEInstrumentoUsadoEnLaFechaDelProtocolo() {
        Protocolo existente = protocoloValido();
        existente.setIdProtocolo(8L);
        existente.setEstado("REGISTRADO");
        Medicion medicion = Medicion.builder().idInstrumento(12L).build();
        when(actorContext.esAdministrador()).thenReturn(true);
        when(actorContext.usuarioId()).thenReturn(7L);
        when(repository.findById(8L)).thenReturn(Optional.of(existente));
        when(medicionRepository.findByIdProtocoloOrderByIdMedicionAsc(8L)).thenReturn(List.of(medicion));
        when(repository.save(existente)).thenReturn(existente);

        Optional<Protocolo> resultado = protocoloService.formalizar(8L);

        assertTrue(resultado.isPresent());
        assertEquals("FORMALIZADO", existente.getEstado());
        assertEquals(7L, existente.getIdUsuarioFormaliza());
        verify(instrumentoClient).validarVigencia(eq(12L), any());
        verify(historialRepository).save(any(HistorialEstado.class));
    }

    @Test
    void cambiarEstadoObservadoGuardaMotivoYHistorial() {
        Protocolo protocolo = protocoloValido();
        protocolo.setIdProtocolo(8L);
        protocolo.setEstado("REGISTRADO");
        when(actorContext.esAdministrador()).thenReturn(true);
        when(actorContext.usuarioId()).thenReturn(7L);
        when(repository.findById(8L)).thenReturn(Optional.of(protocolo));
        when(repository.save(protocolo)).thenReturn(protocolo);

        Protocolo resultado = protocoloService.cambiarEstado(8L, "OBSERVADO", "  Revisar medición  ");

        assertEquals("OBSERVADO", resultado.getEstado());
        assertEquals("Revisar medición", resultado.getMotivoObservacion());
        verify(historialRepository).save(any(HistorialEstado.class));
    }

    @Test
    void eliminarProtocoloQuitaSusMedicionesAntesDelRegistro() {
        Protocolo protocolo = protocoloValido();
        protocolo.setIdProtocolo(8L);
        when(actorContext.esAdministrador()).thenReturn(true);
        when(repository.findById(8L)).thenReturn(Optional.of(protocolo));

        assertTrue(protocoloService.eliminar(8L));

        verify(medicionRepository).deleteByIdProtocolo(8L);
        verify(repository).deleteById(8L);
    }

    private Protocolo protocoloValido() {
        Protocolo protocolo = new Protocolo();
        protocolo.setIdEquipo(4L);
        protocolo.setIdTecnico(7L);
        protocolo.setFechaHora(1_735_689_600_000L);
        protocolo.setTipoPrueba("aislamiento");
        protocolo.setResultado("APROBADO");
        return protocolo;
    }

    private com.induztek.protocolos.dto.EquipoExternoDTO equipo(Long idEquipo) {
        com.induztek.protocolos.dto.EquipoExternoDTO equipo =
                new com.induztek.protocolos.dto.EquipoExternoDTO();
        equipo.setIdEquipo(idEquipo);
        return equipo;
    }
}
