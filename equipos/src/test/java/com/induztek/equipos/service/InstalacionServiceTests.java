package com.induztek.equipos.service;

import com.induztek.equipos.client.EmpresaClient;
import com.induztek.equipos.client.UsuarioClient;
import com.induztek.equipos.dto.AsignacionRequest;
import com.induztek.equipos.model.AsignacionTecnico;
import com.induztek.equipos.model.HistorialCambio;
import com.induztek.equipos.model.Instalacion;
import com.induztek.equipos.repository.AsignacionTecnicoRepository;
import com.induztek.equipos.repository.InstalacionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InstalacionServiceTests {

    @Mock private InstalacionRepository instalacionRepository;
    @Mock private AsignacionTecnicoRepository asignacionRepository;
    @Mock private HistorialCambioService historialService;
    @Mock private EmpresaClient empresaClient;
    @Mock private UsuarioClient usuarioClient;
    @Mock private ActorContext actorContext;
    @Mock private AccesoEquiposService accesoService;
    @InjectMocks private InstalacionService instalacionService;

    @Test
    void listarTodasAplicaAccesoAdministrativoTecnicoYCliente() {
        Instalacion activa = instalacion(2L, 4L, 5L, true);
        Instalacion inactiva = instalacion(3L, 4L, 5L, false);

        when(actorContext.esAdministrador()).thenReturn(true);
        when(instalacionRepository.findAllByActivaTrueOrderByNombreAsc()).thenReturn(List.of(activa));
        assertEquals(List.of(activa), instalacionService.listarTodas());

        when(actorContext.esAdministrador()).thenReturn(false);
        when(actorContext.rolId()).thenReturn(1L);
        when(actorContext.usuarioId()).thenReturn(8L);
        when(asignacionRepository.findByIdTecnico(8L)).thenReturn(List.of(
                asignacion(8L, 2L), asignacion(8L, 3L)));
        when(instalacionRepository.findById(2L)).thenReturn(Optional.of(activa));
        when(instalacionRepository.findById(3L)).thenReturn(Optional.of(inactiva));
        assertEquals(List.of(activa), instalacionService.listarTodas());

        when(actorContext.rolId()).thenReturn(2L);
        when(accesoService.instalacionesVisibles()).thenReturn(List.of(2L, 3L));
        assertEquals(List.of(activa), instalacionService.listarTodas());
    }

    @Test
    void obtenerValidaAccesoYDevuelveSoloInstalacionActiva() {
        Instalacion activa = instalacion(2L, 4L, 5L, true);
        when(instalacionRepository.findById(2L)).thenReturn(Optional.of(activa));

        assertEquals(activa, instalacionService.obtener(2L));
        verify(accesoService).validarInstalacion(2L);

        when(instalacionRepository.findById(3L)).thenReturn(Optional.of(instalacion(3L, 4L, 5L, false)));
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ResponseStatusException.class, () -> instalacionService.obtener(3L)).getStatusCode());
        when(instalacionRepository.findById(4L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ResponseStatusException.class, () -> instalacionService.obtener(4L)).getStatusCode());
    }

    @Test
    void filtraInstalacionesPorEmpresaYClienteYRechazaOtroCliente() {
        Instalacion primera = instalacion(2L, 4L, 5L, true);
        Instalacion segunda = instalacion(3L, 4L, 5L, true);
        when(instalacionRepository.findByIdEmpresaAndActivaTrueOrderByNombreAsc(4L))
                .thenReturn(List.of(primera, segunda));
        when(actorContext.esAdministrador()).thenReturn(false);
        when(accesoService.instalacionesVisibles()).thenReturn(List.of(2L));
        assertEquals(List.of(primera), instalacionService.listarPorEmpresa(4L));

        when(actorContext.usuarioId()).thenReturn(5L);
        when(instalacionRepository.findByIdUsuarioClienteAndActivaTrueOrderByNombreAsc(5L))
                .thenReturn(List.of(primera, segunda));
        assertEquals(List.of(primera), instalacionService.listarPorCliente(5L));

        when(actorContext.esAdministrador()).thenReturn(true);
        when(instalacionRepository.findByIdUsuarioClienteAndActivaTrueOrderByNombreAsc(99L))
                .thenReturn(List.of(primera, segunda));
        assertEquals(List.of(primera, segunda), instalacionService.listarPorCliente(99L));

        when(actorContext.esAdministrador()).thenReturn(false);
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class, () -> instalacionService.listarPorCliente(99L));
        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
    }

    @Test
    void crearValidaRelacionesNombreUnicoYRegistraHistorial() {
        when(empresaClient.existe(4L)).thenReturn(true);
        when(usuarioClient.obtener(5L)).thenReturn(cliente(5L, 2L, 4L, true));
        when(instalacionRepository.findByIdEmpresaAndNombreIgnoreCase(4L, "Bodega"))
                .thenReturn(Optional.empty());
        Instalacion datos = instalacion(2L, 4L, 5L, true);
        datos.setNombre(" Bodega ");
        when(instalacionRepository.save(datos)).thenReturn(datos);

        Instalacion creada = instalacionService.crear(datos);

        assertEquals("Bodega", creada.getNombre());
        assertTrue(creada.isActiva());
        verify(historialService).registrar("INSTALACION", 2L, "ALTA", null, datos);
    }

    @Test
    void crearRechazaDatosRelacionadosInvalidosONombreDuplicado() {
        Instalacion faltanDatos = new Instalacion();
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> instalacionService.crear(faltanDatos))
                        .getStatusCode());
        verifyNoInteractions(empresaClient, usuarioClient);

        Instalacion datos = instalacion(2L, 4L, 5L, true);
        datos.setNombre("Bodega");
        when(empresaClient.existe(4L)).thenReturn(false);
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> instalacionService.crear(datos))
                        .getStatusCode());

        when(empresaClient.existe(4L)).thenReturn(true);
        when(usuarioClient.obtener(5L)).thenReturn(null);
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> instalacionService.crear(datos))
                        .getStatusCode());

        when(usuarioClient.obtener(5L)).thenReturn(cliente(5L, 2L, 9L, true));
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> instalacionService.crear(datos))
                        .getStatusCode());

        when(usuarioClient.obtener(5L)).thenReturn(cliente(5L, 1L, 4L, true));
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> instalacionService.crear(datos))
                        .getStatusCode());

        when(usuarioClient.obtener(5L)).thenReturn(cliente(5L, 2L, 4L, false));
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> instalacionService.crear(datos))
                        .getStatusCode());

        when(usuarioClient.obtener(5L)).thenReturn(cliente(5L, 2L, 4L, true));
        Instalacion vacia = instalacion(2L, 4L, 5L, true);
        vacia.setNombre(" ");
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> instalacionService.crear(vacia))
                        .getStatusCode());
        when(instalacionRepository.findByIdEmpresaAndNombreIgnoreCase(4L, "Bodega"))
                .thenReturn(Optional.of(datos));
        assertEquals(HttpStatus.CONFLICT,
                assertThrows(ResponseStatusException.class, () -> instalacionService.crear(datos))
                        .getStatusCode());
        verify(instalacionRepository, never()).save(any(Instalacion.class));
    }

    @Test
    void actualizaYDesactivaConHistorial() {
        Instalacion existente = instalacion(2L, 4L, 5L, true);
        when(instalacionRepository.findById(2L)).thenReturn(Optional.of(existente));
        when(instalacionRepository.save(existente)).thenReturn(existente);
        Instalacion datos = instalacion(null, 4L, 5L, true);
        datos.setNombre(" Nueva sede ");
        datos.setDireccion("Otra calle");

        Instalacion actualizada = instalacionService.actualizar(2L, datos);

        assertEquals("Nueva sede", actualizada.getNombre());
        assertEquals("Otra calle", actualizada.getDireccion());
        verify(historialService).registrar(
                org.mockito.ArgumentMatchers.eq("INSTALACION"),
                org.mockito.ArgumentMatchers.eq(2L),
                org.mockito.ArgumentMatchers.eq("CAMBIO"),
                any(Instalacion.class),
                org.mockito.ArgumentMatchers.eq(existente));

        instalacionService.desactivar(2L);
        assertFalse(existente.isActiva());
        verify(historialService).registrar(
                org.mockito.ArgumentMatchers.eq("INSTALACION"),
                org.mockito.ArgumentMatchers.eq(2L),
                org.mockito.ArgumentMatchers.eq("BAJA"),
                any(Instalacion.class),
                org.mockito.ArgumentMatchers.eq(existente));

        existente.setActiva(true);
        datos.setNombre(" ");
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> instalacionService.actualizar(2L, datos))
                        .getStatusCode());
    }

    @Test
    void listarHistorialYAsignacionesRespetaElTecnicoPropio() {
        Instalacion activa = instalacion(2L, 4L, 5L, true);
        Instalacion inactiva = instalacion(3L, 4L, 5L, false);
        when(actorContext.esAdministrador()).thenReturn(true);
        when(actorContext.usuarioId()).thenReturn(8L);
        when(instalacionRepository.findById(2L)).thenReturn(Optional.of(activa));
        when(instalacionRepository.findById(3L)).thenReturn(Optional.of(inactiva));
        when(asignacionRepository.findByIdTecnico(8L)).thenReturn(List.of(
                asignacion(8L, 2L), asignacion(8L, 3L)));

        assertEquals(List.of(activa), instalacionService.instalacionesDeTecnico(8L));
        assertEquals(List.of(2L, 3L), instalacionService.idsInstalacionesTecnico(8L));

        when(actorContext.esAdministrador()).thenReturn(false);
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class, () -> instalacionService.idsInstalacionesTecnico(9L));
        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());

        List<HistorialCambio> historial = List.of(new HistorialCambio());
        when(instalacionRepository.findById(2L)).thenReturn(Optional.of(activa));
        when(historialService.listar("INSTALACION", 2L)).thenReturn(historial);
        assertEquals(historial, instalacionService.historial(2L));
    }

    @Test
    void asignarTecnicoValidaListaUsuarioDisponibilidadYReemplazaAsignaciones() {
        when(actorContext.esAdministrador()).thenReturn(true);
        when(actorContext.usuarioId()).thenReturn(99L);
        when(usuarioClient.obtener(8L)).thenReturn(cliente(8L, 1L, 4L, true));
        Instalacion primera = instalacion(2L, 4L, 5L, true);
        Instalacion segunda = instalacion(3L, 4L, 5L, true);
        when(instalacionRepository.findById(2L)).thenReturn(Optional.of(primera));
        when(instalacionRepository.findById(3L)).thenReturn(Optional.of(segunda));
        when(asignacionRepository.findByIdInstalacion(2L)).thenReturn(List.of(asignacion(8L, 2L)));
        when(asignacionRepository.findByIdInstalacion(3L)).thenReturn(List.of());
        when(asignacionRepository.findByIdTecnico(8L)).thenReturn(List.of(
                asignacion(8L, 2L), asignacion(8L, 3L)));
        List<Instalacion> asignadas = instalacionService.asignarTecnico(
                8L, new AsignacionRequest(null, List.of(2L, 2L, 3L)));

        assertEquals(List.of(primera, segunda), asignadas);
        verify(asignacionRepository).deleteByIdTecnico(8L);
        verify(asignacionRepository).flush();
        verify(asignacionRepository, org.mockito.Mockito.times(2)).save(any(AsignacionTecnico.class));
    }

    @Test
    void asignarTecnicoRechazaListaTecnicoOInstalacionInvalidaYConflicto() {
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> instalacionService.asignarTecnico(8L, null)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> instalacionService.asignarTecnico(8L, new AsignacionRequest(null, null))).getStatusCode());

        when(usuarioClient.obtener(8L)).thenReturn(null);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> instalacionService.asignarTecnico(8L, new AsignacionRequest(null, List.of())))
                .getStatusCode());
        when(usuarioClient.obtener(8L)).thenReturn(cliente(8L, 2L, 4L, true));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> instalacionService.asignarTecnico(8L, new AsignacionRequest(null, List.of())))
                .getStatusCode());
        when(usuarioClient.obtener(8L)).thenReturn(cliente(8L, 1L, 4L, false));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> instalacionService.asignarTecnico(8L, new AsignacionRequest(null, List.of())))
                .getStatusCode());
        when(usuarioClient.obtener(8L)).thenReturn(cliente(8L, 1L, 4L, true));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> instalacionService.asignarTecnico(8L,
                        new AsignacionRequest(null, java.util.Arrays.asList(2L, null))))
                .getStatusCode());

        Instalacion activa = instalacion(2L, 4L, 5L, true);
        when(instalacionRepository.findById(2L)).thenReturn(Optional.of(activa));
        when(asignacionRepository.findByIdInstalacion(2L)).thenReturn(List.of(asignacion(9L, 2L)));
        ResponseStatusException conflicto = assertThrows(ResponseStatusException.class,
                () -> instalacionService.asignarTecnico(8L,
                        new AsignacionRequest(null, List.of(2L))));
        assertEquals(HttpStatus.CONFLICT, conflicto.getStatusCode());
        verify(asignacionRepository, never()).deleteByIdTecnico(8L);
    }

    @Test
    void retirarAsignacionSoloEliminaSiExiste() {
        AsignacionTecnico asignacion = asignacion(8L, 2L);
        when(asignacionRepository.findByIdTecnicoAndIdInstalacion(8L, 2L))
                .thenReturn(Optional.of(asignacion), Optional.empty());

        instalacionService.retirarAsignacion(8L, 2L);
        instalacionService.retirarAsignacion(8L, 2L);

        verify(asignacionRepository).delete(asignacion);
    }

    private Instalacion instalacion(Long id, Long empresaId, Long clienteId, boolean activa) {
        return Instalacion.builder()
                .idInstalacion(id)
                .idEmpresa(empresaId)
                .idUsuarioCliente(clienteId)
                .nombre("Instalación " + id)
                .direccion("Dirección " + id)
                .activa(activa)
                .build();
    }

    private AsignacionTecnico asignacion(Long tecnicoId, Long instalacionId) {
        return AsignacionTecnico.builder().idTecnico(tecnicoId).idInstalacion(instalacionId).build();
    }

    private UsuarioClient.UsuarioReferencia cliente(Long id, Long rol, Long empresa, boolean activo) {
        return new UsuarioClient.UsuarioReferencia(id, rol, empresa, activo);
    }
}
