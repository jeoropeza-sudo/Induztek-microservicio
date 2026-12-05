package com.induztek.equipos.service;

import com.induztek.equipos.client.UsuarioClient;
import com.induztek.equipos.dto.UbicacionRequest;
import com.induztek.equipos.model.Equipo;
import com.induztek.equipos.model.HistorialCambio;
import com.induztek.equipos.model.Instalacion;
import com.induztek.equipos.repository.AsignacionTecnicoRepository;
import com.induztek.equipos.repository.EquipoRepository;
import com.induztek.equipos.repository.InstalacionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EquipoServiceTests {

    @Mock
    private EquipoRepository repository;
    @Mock
    private InstalacionRepository instalacionRepository;
    @Mock
    private AsignacionTecnicoRepository asignacionRepository;
    @Mock
    private HistorialCambioService historialService;
    @Mock
    private UsuarioClient usuarioClient;
    @Mock
    private AccesoEquiposService accesoService;
    @Mock
    private ActorContext actorContext;
    @InjectMocks
    private EquipoService equipoService;

    @Test
    void crearEquipoSinTagLoRechazaAntesDePersistir() {
        assertThrows(IllegalArgumentException.class, () -> equipoService.guardar(new com.induztek.equipos.model.Equipo()));

        verifyNoInteractions(repository, instalacionRepository, asignacionRepository, historialService, usuarioClient, accesoService);
    }

    @Test
    void guardarEquipoValidoSincronizaCodigoTagYRegistraHistorial() {
        Equipo equipo = equipoValido();
        equipo.setCodigo(null);
        when(instalacionRepository.findById(2L)).thenReturn(Optional.of(instalacionActiva()));
        when(usuarioClient.obtener(5L)).thenReturn(
                new UsuarioClient.UsuarioReferencia(5L, 2L, 4L, true));
        when(repository.existsByIdInstalacionAndTagIgnoreCase(2L, "EQ-1")).thenReturn(false);
        when(repository.save(equipo)).thenReturn(equipo);

        Equipo guardado = equipoService.guardar(equipo);

        assertEquals("EQ-1", guardado.getCodigo());
        assertEquals("EQ-1", guardado.getTag());
        verify(historialService).registrar("EQUIPO", null, "ALTA", null, equipo);
    }

    @Test
    void guardarEquipoRechazaTagDuplicado() {
        Equipo equipo = equipoValido();
        when(instalacionRepository.findById(2L)).thenReturn(Optional.of(instalacionActiva()));
        when(usuarioClient.obtener(5L)).thenReturn(
                new UsuarioClient.UsuarioReferencia(5L, 2L, 4L, true));
        when(repository.existsByIdInstalacionAndTagIgnoreCase(2L, "EQ-1")).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> equipoService.guardar(equipo));

        verify(repository, never()).save(any(Equipo.class));
    }

    @Test
    void actualizarEquipoInexistenteDevuelveVacio() {
        when(repository.findById(25L)).thenReturn(Optional.empty());

        assertTrue(equipoService.actualizar(25L, equipoValido()).isEmpty());

        verifyNoInteractions(historialService);
    }

    @Test
    void actualizarUbicacionGuardaCambiosYRegistraHistorial() {
        Equipo existente = equipoValido();
        existente.setIdEquipo(25L);
        when(repository.findById(25L)).thenReturn(Optional.of(existente));
        when(repository.save(existente)).thenReturn(existente);
        UbicacionRequest ubicacion = new UbicacionRequest();
        ubicacion.setDireccion("Nueva dirección");
        ubicacion.setLatitud(-33.4);
        ubicacion.setLongitud(-70.6);

        var actualizado = equipoService.actualizarUbicacion(25L, ubicacion);

        assertTrue(actualizado.isPresent());
        assertEquals("Nueva dirección", existente.getDireccion());
        verify(historialService).registrar(
                eq("EQUIPO"), eq(25L), eq("CAMBIO_UBICACION"), any(), eq(existente));
    }

    @Test
    void eliminarEquipoInexistenteDevuelveFalso() {
        when(repository.findById(25L)).thenReturn(Optional.empty());

        assertEquals(false, equipoService.eliminar(25L));

        verify(repository, never()).deleteById(25L);
    }

    @Test
    void eliminarEquipoExistenteEliminaYRegistraBaja() {
        Equipo equipo = equipoValido();
        equipo.setIdEquipo(25L);
        when(repository.findById(25L)).thenReturn(Optional.of(equipo));

        assertTrue(equipoService.eliminar(25L));

        verify(accesoService).validarEquipo(equipo);
        verify(historialService).registrar("EQUIPO", 25L, "BAJA", equipo, null);
        verify(repository).deleteById(25L);
    }

    @Test
    void listarPorTecnicoRechazaConsultarOtroTecnico() {
        when(actorContext.esAdministrador()).thenReturn(false);
        when(actorContext.rolId()).thenReturn(1L);
        when(actorContext.usuarioId()).thenReturn(5L);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> equipoService.listarPorTecnico(6L)
        );

        assertEquals(403, error.getStatusCode().value());
        verifyNoInteractions(asignacionRepository);
    }

    @Test
    void listarOperacionesDeleganYFiltranSegunElAcceso() {
        Equipo visible = equipoValido();
        visible.setIdInstalacion(2L);
        Equipo oculto = equipoValido();
        oculto.setIdInstalacion(3L);
        when(actorContext.esAdministrador()).thenReturn(true);
        when(accesoService.equiposVisibles()).thenReturn(List.of(visible));
        when(repository.findByIdCliente(5L)).thenReturn(List.of(visible, oculto));
        when(repository.findByIdInstalacion(2L)).thenReturn(List.of(visible));
        when(repository.findById(25L)).thenReturn(Optional.of(visible));
        when(asignacionRepository.findByIdTecnico(5L)).thenReturn(List.of(
                com.induztek.equipos.model.AsignacionTecnico.builder()
                        .idTecnico(5L).idInstalacion(2L).build()));

        assertEquals(List.of(visible), equipoService.listarTodos());
        assertEquals(List.of(visible, oculto), equipoService.listarPorCliente(5L));
        assertEquals(List.of(visible), equipoService.listarPorInstalacion(2L));
        assertEquals(Optional.of(visible), equipoService.buscarPorId(25L));
        assertEquals(List.of(visible), equipoService.listarPorTecnico(5L));

        when(actorContext.esAdministrador()).thenReturn(false);
        when(actorContext.rolId()).thenReturn(2L);
        when(actorContext.usuarioId()).thenReturn(5L);
        when(accesoService.instalacionesVisibles()).thenReturn(List.of(2L));
        assertEquals(List.of(visible), equipoService.listarPorCliente(5L));
        assertEquals(Optional.empty(), equipoService.buscarPorId(99L));

        assertEquals(403, assertThrows(ResponseStatusException.class,
                () -> equipoService.listarPorCliente(6L)).getStatusCode().value());
    }

    @Test
    void actualizarEquipoModificaTodosLosDatosYRegistraHistorial() {
        Equipo existente = equipoValido();
        existente.setIdEquipo(25L);
        when(repository.findById(25L)).thenReturn(Optional.of(existente));
        when(instalacionRepository.findById(2L)).thenReturn(Optional.of(instalacionActiva()));
        when(usuarioClient.obtener(5L)).thenReturn(new UsuarioClient.UsuarioReferencia(5L, 2L, 4L, true));
        when(repository.existsByIdInstalacionAndTagIgnoreCaseAndIdEquipoNot(2L, "TAG-2", 25L))
                .thenReturn(false);
        when(repository.save(existente)).thenReturn(existente);
        Equipo datos = equipoValido();
        datos.setCodigo(" EQ-2 ");
        datos.setTag(" TAG-2 ");
        datos.setMarca("Otra marca");
        datos.setModelo("Otro modelo");
        datos.setDireccion("Otra dirección");
        datos.setLatitud(-33.4);
        datos.setLongitud(-70.6);

        Equipo actualizada = equipoService.actualizar(25L, datos).orElseThrow();

        assertEquals("EQ-2", actualizada.getCodigo());
        assertEquals("TAG-2", actualizada.getTag());
        assertEquals("Otra marca", actualizada.getMarca());
        assertEquals("Otra dirección", actualizada.getDireccion());
        verify(historialService).registrar(eq("EQUIPO"), eq(25L), eq("CAMBIO"), any(), eq(existente));
    }

    @Test
    void historialRequiereEquipoExistenteYValidaAcceso() {
        Equipo equipo = equipoValido();
        equipo.setIdEquipo(25L);
        List<HistorialCambio> historial = List.of(new HistorialCambio());
        when(repository.findById(25L)).thenReturn(Optional.of(equipo));
        when(historialService.listar("EQUIPO", 25L)).thenReturn(historial);

        assertEquals(historial, equipoService.historial(25L));
        verify(accesoService).validarEquipo(equipo);
        assertEquals(404, assertThrows(ResponseStatusException.class,
                () -> equipoService.historial(99L)).getStatusCode().value());
    }

    @Test
    void ubicacionNoEncuentraEquipoYActualizacionRechazaTagDuplicado() {
        assertTrue(equipoService.actualizarUbicacion(99L, new UbicacionRequest()).isEmpty());

        Equipo existente = equipoValido();
        existente.setIdEquipo(25L);
        when(repository.findById(25L)).thenReturn(Optional.of(existente));
        when(instalacionRepository.findById(2L)).thenReturn(Optional.of(instalacionActiva()));
        when(usuarioClient.obtener(5L)).thenReturn(new UsuarioClient.UsuarioReferencia(5L, 2L, 4L, true));
        when(repository.existsByIdInstalacionAndTagIgnoreCaseAndIdEquipoNot(2L, "EQ-1", 25L))
                .thenReturn(true);

        assertThrows(IllegalArgumentException.class,
                () -> equipoService.actualizar(25L, equipoValido()));
        verify(repository, never()).save(any(Equipo.class));
    }

    @Test
    void validacionRechazaDatosDeTransformadorIncompletosYAnoAdmiteAniosInvalidos() {
        Equipo transformador = equipoValido();
        transformador.setTipo("Transformador");
        assertThrows(IllegalArgumentException.class, () -> equipoService.guardar(transformador));
        transformador.setPotenciaKva(100.0);
        transformador.setTensiones("mal formateadas");
        assertThrows(IllegalArgumentException.class, () -> equipoService.guardar(transformador));
        transformador.setTensiones("12/0.4 kV");
        assertThrows(IllegalArgumentException.class, () -> equipoService.guardar(transformador));
        transformador.setPosicionTap("3");
        assertThrows(IllegalArgumentException.class, () -> equipoService.guardar(transformador));
        transformador.setGrupoConexion("Dyn11");

        Equipo conAnoInvalido = equipoValido();
        conAnoInvalido.setAnoFabricacion("1899");
        assertThrows(IllegalArgumentException.class, () -> equipoService.guardar(conAnoInvalido));
        conAnoInvalido.setAnoFabricacion("desconocido");
        assertThrows(IllegalArgumentException.class, () -> equipoService.guardar(conAnoInvalido));

        Equipo celdaSinResistencia = equipoValido();
        celdaSinResistencia.setTipo("Celda MT");
        assertThrows(IllegalArgumentException.class, () -> equipoService.guardar(celdaSinResistencia));
        Equipo interruptorSinResistencia = equipoValido();
        interruptorSinResistencia.setTipo("Interruptor");
        assertThrows(IllegalArgumentException.class, () -> equipoService.guardar(interruptorSinResistencia));
    }

    @Test
    void validarInstalacionExigeClienteActivoDeLaEmpresaCorrecta() {
        Equipo equipo = equipoValido();
        Equipo sinInstalacion = equipoValido();
        sinInstalacion.setIdInstalacion(null);
        assertThrows(IllegalArgumentException.class, () -> equipoService.guardar(sinInstalacion));

        when(instalacionRepository.findById(2L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> equipoService.guardar(equipo));
        when(instalacionRepository.findById(2L)).thenReturn(Optional.of(instalacionActiva()));

        Equipo otroCliente = equipoValido();
        otroCliente.setIdCliente(9L);
        assertThrows(IllegalArgumentException.class, () -> equipoService.guardar(otroCliente));

        when(usuarioClient.obtener(5L)).thenReturn(null);
        assertThrows(IllegalArgumentException.class, () -> equipoService.guardar(equipo));
        when(usuarioClient.obtener(5L)).thenReturn(new UsuarioClient.UsuarioReferencia(5L, 2L, 4L, false));
        assertThrows(IllegalArgumentException.class, () -> equipoService.guardar(equipo));
        when(usuarioClient.obtener(5L)).thenReturn(new UsuarioClient.UsuarioReferencia(5L, 3L, 4L, true));
        assertThrows(IllegalArgumentException.class, () -> equipoService.guardar(equipo));
        verify(repository, never()).save(any(Equipo.class));
    }

    private Equipo equipoValido() {
        Equipo equipo = new Equipo();
        equipo.setCodigo("EQ-1");
        equipo.setTag("EQ-1");
        equipo.setTipo("Equipo");
        equipo.setMarca("Marca");
        equipo.setModelo("Modelo");
        equipo.setNumeroSerie("SERIE-1");
        equipo.setIdInstalacion(2L);
        equipo.setIdCliente(5L);
        return equipo;
    }

    private Instalacion instalacionActiva() {
        return Instalacion.builder()
                .idInstalacion(2L)
                .idEmpresa(4L)
                .idUsuarioCliente(5L)
                .nombre("Instalación")
                .activa(true)
                .build();
    }
}
