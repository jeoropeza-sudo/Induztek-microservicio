package com.induztek.instrumentos.service;

import com.induztek.instrumentos.model.Instrumento;
import com.induztek.instrumentos.model.Calibracion;
import com.induztek.instrumentos.repository.CalibracionRepository;
import com.induztek.instrumentos.repository.InstrumentoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InstrumentoServiceTests {

    @Mock
    private InstrumentoRepository instrumentoRepository;
    @Mock
    private CalibracionRepository calibracionRepository;
    @InjectMocks
    private InstrumentoService instrumentoService;

    @Test
    void crearInstrumentoSinCalibracionLoDejaInactivoYBloqueado() {
        Instrumento datos = Instrumento.builder()
                .nombre("Multímetro")
                .numeroSerie("SERIE-001")
                .tipoPrueba("continuidad")
                .activo(true)
                .build();
        when(instrumentoRepository.save(any(Instrumento.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        Instrumento creado = instrumentoService.crear(datos);

        assertFalse(creado.isActivo());
        assertTrue(creado.isBloqueadoPorVencimiento());
        verify(instrumentoRepository).save(datos);
    }

    @Test
    void listarPorTipoNormalizaElFiltroYDevuelveResultadosActivos() {
        List<Instrumento> resultados = List.of(Instrumento.builder().nombre("Multímetro").build());
        when(instrumentoRepository.findAll()).thenReturn(List.of());
        when(instrumentoRepository.findByTipoPruebaAndActivoTrueOrderByNombreAsc("CONTINUIDAD"))
                .thenReturn(resultados);

        assertEquals(resultados, instrumentoService.listar(" continuidad ", null));
    }

    @Test
    void listarInactivosDevuelveTodosLosInstrumentos() {
        List<Instrumento> resultados = List.of(Instrumento.builder().activo(false).build());
        when(instrumentoRepository.findAll()).thenReturn(List.of());
        when(instrumentoRepository.findAll()).thenReturn(resultados);

        assertEquals(resultados, instrumentoService.listar(null, false));
    }

    @Test
    void obtenerInstrumentoInexistenteDevuelveNotFound() {
        when(instrumentoRepository.findAll()).thenReturn(List.of());
        when(instrumentoRepository.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> instrumentoService.obtener(99L)
        );

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    @Test
    void crearRechazaNumeroDeSerieDuplicado() {
        Instrumento datos = instrumentoValido();
        when(instrumentoRepository.existsByNumeroSerieIgnoreCase("SERIE-001")).thenReturn(true);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> instrumentoService.crear(datos)
        );

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(instrumentoRepository, never()).save(any(Instrumento.class));
    }

    @Test
    void actualizarNormalizaSerieYTipo() {
        Instrumento existente = Instrumento.builder()
                .idInstrumento(3L)
                .nombre("Antiguo")
                .numeroSerie("ANT-1")
                .tipoPrueba("continuidad")
                .build();
        when(instrumentoRepository.findAll()).thenReturn(List.of());
        when(instrumentoRepository.findById(3L)).thenReturn(Optional.of(existente));
        when(instrumentoRepository.existsByNumeroSerieIgnoreCaseAndIdInstrumentoNot("SERIE-002", 3L))
                .thenReturn(false);
        when(instrumentoRepository.save(any(Instrumento.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        Instrumento actualizado = instrumentoService.actualizar(3L, Instrumento.builder()
                .nombre("  Nuevo  ")
                .numeroSerie(" SERIE-002 ")
                .tipoPrueba("aislamiento")
                .build());

        assertEquals("Nuevo", actualizado.getNombre());
        assertEquals("SERIE-002", actualizado.getNumeroSerie());
        assertEquals("AISLAMIENTO", actualizado.getTipoPrueba());
    }

    @Test
    void cambiarEstadoRechazaActivacionSinCalibracionVigente() {
        Instrumento existente = Instrumento.builder().idInstrumento(3L).activo(false).build();
        when(instrumentoRepository.findAll()).thenReturn(List.of());
        when(instrumentoRepository.findById(3L)).thenReturn(Optional.of(existente));
        when(calibracionRepository
                .findFirstByIdInstrumentoAndFechaCalibracionLessThanEqualAndFechaVencimientoGreaterThanEqualOrderByFechaCalibracionDesc(
                        eq(3L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> instrumentoService.cambiarEstado(3L, true)
        );

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(instrumentoRepository, never()).save(existente);
    }

    @Test
    void cambiarEstadoActivaInstrumentoCuandoLaCalibracionEstaVigente() {
        Instrumento existente = Instrumento.builder()
                .idInstrumento(3L)
                .activo(false)
                .bloqueadoPorVencimiento(true)
                .build();
        when(instrumentoRepository.findAll()).thenReturn(List.of());
        when(instrumentoRepository.findById(3L)).thenReturn(Optional.of(existente));
        when(calibracionRepository
                .findFirstByIdInstrumentoAndFechaCalibracionLessThanEqualAndFechaVencimientoGreaterThanEqualOrderByFechaCalibracionDesc(
                        eq(3L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(Optional.of(Calibracion.builder().build()));
        when(instrumentoRepository.save(existente)).thenReturn(existente);

        Instrumento actualizado = instrumentoService.cambiarEstado(3L, true);

        assertTrue(actualizado.isActivo());
        assertFalse(actualizado.isBloqueadoPorVencimiento());
        verify(instrumentoRepository).save(existente);
    }

    @Test
    void registrarCalibracionVigenteDesbloqueaInstrumento() {
        Instrumento existente = Instrumento.builder()
                .idInstrumento(3L)
                .activo(false)
                .bloqueadoPorVencimiento(true)
                .build();
        Calibracion datos = Calibracion.builder()
                .fechaCalibracion(LocalDate.now().minusDays(1))
                .fechaVencimiento(LocalDate.now().plusDays(30))
                .certificado("CERT-1")
                .build();
        when(instrumentoRepository.findAll()).thenReturn(List.of());
        when(instrumentoRepository.findById(3L)).thenReturn(Optional.of(existente));
        when(calibracionRepository.save(datos)).thenReturn(datos);
        when(instrumentoRepository.save(existente)).thenReturn(existente);

        Calibracion guardada = instrumentoService.registrarCalibracion(3L, datos);

        assertEquals(3L, guardada.getIdInstrumento());
        assertTrue(existente.isActivo());
        assertFalse(existente.isBloqueadoPorVencimiento());
        verify(instrumentoRepository).save(existente);
    }

    @Test
    void listarCalibracionesVerificaQueExistaElInstrumento() {
        when(instrumentoRepository.findAll()).thenReturn(List.of());
        when(instrumentoRepository.findById(3L)).thenReturn(Optional.of(Instrumento.builder()
                .idInstrumento(3L).build()));
        List<Calibracion> calibraciones = List.of(Calibracion.builder().certificado("CERT-1").build());
        when(calibracionRepository.findByIdInstrumentoOrderByFechaVencimientoDesc(3L))
                .thenReturn(calibraciones);

        assertEquals(calibraciones, instrumentoService.listarCalibraciones(3L));
    }

    @Test
    void vigenciaSinCalibracionVigenteDevuelveRespuestaNoVigente() {
        when(instrumentoRepository.findAll()).thenReturn(List.of());
        when(instrumentoRepository.findById(3L)).thenReturn(Optional.of(Instrumento.builder()
                .idInstrumento(3L).build()));
        when(calibracionRepository
                .findFirstByIdInstrumentoAndFechaCalibracionLessThanEqualAndFechaVencimientoGreaterThanEqualOrderByFechaCalibracionDesc(
                        eq(3L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(Optional.empty());

        var vigencia = instrumentoService.vigencia(3L, LocalDate.of(2026, 1, 1));

        assertFalse(vigencia.vigente());
        assertEquals(LocalDate.of(2026, 1, 1), vigencia.fechaEvaluada());
    }

    @Test
    void vigenciaConCalibracionDevuelveFechasYCodigoDeCertificado() {
        LocalDate fecha = LocalDate.of(2026, 1, 1);
        Calibracion calibracion = Calibracion.builder()
                .fechaCalibracion(fecha.minusDays(1))
                .fechaVencimiento(fecha.plusDays(30))
                .certificado("CERT-2")
                .build();
        when(instrumentoRepository.findAll()).thenReturn(List.of());
        when(instrumentoRepository.findById(3L)).thenReturn(Optional.of(Instrumento.builder()
                .idInstrumento(3L).build()));
        when(calibracionRepository
                .findFirstByIdInstrumentoAndFechaCalibracionLessThanEqualAndFechaVencimientoGreaterThanEqualOrderByFechaCalibracionDesc(
                        3L, fecha, fecha))
                .thenReturn(Optional.of(calibracion));

        var vigencia = instrumentoService.vigencia(3L, fecha);

        assertTrue(vigencia.vigente());
        assertEquals(fecha.minusDays(1), vigencia.fechaCalibracion());
        assertEquals(fecha.plusDays(30), vigencia.fechaVencimiento());
        assertEquals("CERT-2", vigencia.certificado());
    }

    @Test
    void registrarCalibracionRechazaFechasObligatoriasAusentes() {
        when(instrumentoRepository.findAll()).thenReturn(List.of());
        when(instrumentoRepository.findById(3L)).thenReturn(Optional.of(Instrumento.builder()
                .idInstrumento(3L).build()));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> instrumentoService.registrarCalibracion(3L, Calibracion.builder().build())
        );

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(calibracionRepository, never()).save(any(Calibracion.class));
    }

    @Test
    void registrarCalibracionRechazaVencimientoAnteriorALaCalibracion() {
        when(instrumentoRepository.findAll()).thenReturn(List.of());
        when(instrumentoRepository.findById(3L)).thenReturn(Optional.of(Instrumento.builder()
                .idInstrumento(3L).build()));
        Calibracion datos = Calibracion.builder()
                .fechaCalibracion(LocalDate.of(2026, 2, 1))
                .fechaVencimiento(LocalDate.of(2026, 1, 1))
                .build();

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> instrumentoService.registrarCalibracion(3L, datos)
        );

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(calibracionRepository, never()).save(any(Calibracion.class));
    }

    @Test
    void bloquearVencidosDesactivaInstrumentosSinCalibracionVigente() {
        Instrumento vencido = Instrumento.builder().idInstrumento(3L).activo(true).build();
        when(instrumentoRepository.findAll()).thenReturn(List.of(vencido));
        when(calibracionRepository
                .findFirstByIdInstrumentoAndFechaCalibracionLessThanEqualAndFechaVencimientoGreaterThanEqualOrderByFechaCalibracionDesc(
                        eq(3L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(Optional.empty());

        instrumentoService.bloquearVencidosDiariamente();

        assertFalse(vencido.isActivo());
        assertTrue(vencido.isBloqueadoPorVencimiento());
        verify(instrumentoRepository).save(vencido);
    }

    private Instrumento instrumentoValido() {
        return Instrumento.builder()
                .nombre("Multímetro")
                .numeroSerie("SERIE-001")
                .tipoPrueba("continuidad")
                .build();
    }
}
