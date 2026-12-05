package com.induztek.equipos.service;

import com.induztek.equipos.client.UsuarioClient;
import com.induztek.equipos.dto.AgregarEquipoVisitaRequest;
import com.induztek.equipos.dto.DatosRecepcion;
import com.induztek.equipos.model.AsignacionTecnico;
import com.induztek.equipos.model.Equipo;
import com.induztek.equipos.model.Instalacion;
import com.induztek.equipos.model.Visita;
import com.induztek.equipos.model.VisitaEquipo;
import com.induztek.equipos.repository.AsignacionTecnicoRepository;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VisitaServiceTests {

    @Mock private VisitaRepository visitaRepository;
    @Mock private VisitaEquipoRepository visitaEquipoRepository;
    @Mock private EquipoRepository equipoRepository;
    @Mock private InstalacionRepository instalacionRepository;
    @Mock private AsignacionTecnicoRepository asignacionRepository;
    @Mock private UsuarioClient usuarioClient;
    @Mock private AccesoEquiposService accesoService;
    @Mock private ActorContext actorContext;
    @InjectMocks private VisitaService visitaService;

    @Test
    void listarSeleccionaFiltroPorInstalacionTecnicoEstadoOTodos() {
        List<Visita> visitas = List.of(visita(1L, 2L, 8L, "EN_PREPARACION"));
        when(actorContext.esAdministrador()).thenReturn(true);
        when(visitaRepository.findByIdInstalacionOrderByFechaVisitaDesc(2L)).thenReturn(visitas);
        when(visitaRepository.findByIdTecnicoOrderByFechaVisitaDesc(8L)).thenReturn(visitas);
        when(visitaRepository.findByEstadoOrderByFechaVisitaDesc("CERRADA")).thenReturn(visitas);
        when(visitaRepository.findAll()).thenReturn(visitas);

        assertEquals(visitas, visitaService.listar(2L, 8L, "cerrada"));
        assertEquals(visitas, visitaService.listar(null, 8L, null));
        assertEquals(visitas, visitaService.listar(null, null, " cerrada "));
        assertEquals(visitas, visitaService.listar(null, null, " "));
        verify(accesoService, org.mockito.Mockito.times(5)).validarInstalacion(2L);
    }

    @Test
    void listarRechazaConsultarVisitasDeOtroTecnicoYFiltraSinAcceso() {
        when(actorContext.esAdministrador()).thenReturn(false);
        when(actorContext.usuarioId()).thenReturn(8L);
        when(actorContext.rolId()).thenReturn(1L);
        ResponseStatusException accesoDenegado = new ResponseStatusException(HttpStatus.FORBIDDEN);
        doAnswer(invocation -> {
            if (Long.valueOf(3L).equals(invocation.getArgument(0))) {
                throw accesoDenegado;
            }
            return null;
        }).when(accesoService).validarInstalacion(any());
        List<Visita> visitas = List.of(
                visita(1L, 2L, 8L, "EN_PREPARACION"),
                visita(2L, 3L, 8L, "EN_PREPARACION"),
                visita(3L, 2L, 9L, "EN_PREPARACION"));
        when(visitaRepository.findAll()).thenReturn(visitas);

        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> visitaService.listar(null, 9L, null)).getStatusCode());
        assertEquals(List.of(visitas.get(0)), visitaService.listar(null, null, null));
    }

    @Test
    void listarPorFechaAplicaRangoCompletoValoresPredeterminadosYValidaOrden() {
        List<Visita> visitas = List.of(visita(1L, 2L, 8L, "CERRADA"));
        when(visitaRepository.findByFechaVisitaBetweenOrderByFechaVisitaDesc(
                LocalDate.of(2026, 1, 2).atStartOfDay(),
                LocalDate.of(2026, 1, 5).atTime(23, 59, 59, 999_999_999))).thenReturn(visitas);

        assertEquals(visitas, visitaService.listarPorFecha(
                LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 5)));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> visitaService.listarPorFecha(LocalDate.of(2026, 2, 1), LocalDate.of(2026, 1, 1)))
                .getStatusCode());

        when(visitaRepository.findByFechaVisitaBetweenOrderByFechaVisitaDesc(any(), any()))
                .thenReturn(visitas);
        assertEquals(visitas, visitaService.listarPorFecha(null, null));
    }

    @Test
    void obtenerValidaExistenciaPermisosYTecnicoAsignado() {
        Visita visita = visita(1L, 2L, 8L, "EN_PREPARACION");
        when(visitaRepository.findById(1L)).thenReturn(Optional.of(visita));
        when(actorContext.rolId()).thenReturn(1L);
        when(actorContext.usuarioId()).thenReturn(8L);
        assertEquals(visita, visitaService.obtener(1L));
        verify(accesoService).validarInstalacion(2L);

        when(actorContext.usuarioId()).thenReturn(9L);
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> visitaService.obtener(1L)).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> visitaService.obtener(99L)).getStatusCode());
    }

    @Test
    void crearNormalizaDatosGeneraUuidYRespetaIdempotencia() {
        when(actorContext.rolId()).thenReturn(3L);
        when(instalacionRepository.findById(2L)).thenReturn(Optional.of(instalacion(2L, true)));
        when(usuarioClient.obtener(8L)).thenReturn(tecnico(8L, true));
        when(asignacionRepository.findByIdTecnicoAndIdInstalacion(8L, 2L))
                .thenReturn(Optional.of(asignacion(8L, 2L)));
        when(visitaRepository.save(any(Visita.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(visitaRepository.findByNumeroOt("OT-1")).thenReturn(Optional.empty());

        Visita datos = visita(null, 2L, 8L, null);
        datos.setNumeroOt(" OT-1 ");
        datos.setTipoVisita(" mantención ");
        datos.setUuidSync(" ");

        Visita creada = visitaService.crear(datos);

        assertEquals("OT-1", creada.getNumeroOt());
        assertEquals("MANTENCIÓN", creada.getTipoVisita());
        assertEquals("EN_PREPARACION", creada.getEstado());
        assertNotNull(creada.getUuidSync());
        assertNotNull(creada.getCreatedAt());
        assertNotNull(creada.getUpdatedAt());

        Visita existente = visita(5L, 2L, 8L, "EN_PREPARACION");
        when(visitaRepository.findByUuidSync("uuid-1")).thenReturn(Optional.of(existente));
        when(visitaRepository.findById(5L)).thenReturn(Optional.of(existente));
        assertEquals(existente, visitaService.crear(visitaConUuid("uuid-1")));
    }

    @Test
    void crearRechazaTecnicoAjenoNumeroOtDuplicadoYDatosFueraDeRango() {
        when(actorContext.rolId()).thenReturn(1L);
        when(actorContext.usuarioId()).thenReturn(8L);
        Visita ajena = visita(null, 2L, 9L, null);
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> visitaService.crear(ajena)).getStatusCode());
        verifyNoInteractions(instalacionRepository, usuarioClient);

        when(actorContext.rolId()).thenReturn(3L);
        prepararCabeceraValida(2L, 8L);
        Visita temperatura = visitaConUuid(null);
        temperatura.setTemperaturaC(-51.0);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> visitaService.crear(temperatura)).getStatusCode());
        Visita humedad = visitaConUuid(null);
        humedad.setHumedadPct(101.0);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> visitaService.crear(humedad)).getStatusCode());
    }

    @Test
    void crearRechazaNumeroOtDuplicado() {
        when(actorContext.rolId()).thenReturn(3L);
        prepararCabeceraValida(2L, 8L);
        when(visitaRepository.findByNumeroOt("OT-1"))
                .thenReturn(Optional.of(visita(9L, 2L, 8L, null)));

        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> visitaService.crear(visitaConUuid(null))).getStatusCode());
    }

    @Test
    void crearValidaCabeceraYRelacionesObligatorias() {
        when(actorContext.rolId()).thenReturn(3L);
        Visita sinOt = visitaConUuid(null);
        sinOt.setNumeroOt(" ");
        Visita sinFecha = visitaConUuid(null);
        sinFecha.setFechaVisita(null);
        Visita sinInstalacion = visitaConUuid(null);
        sinInstalacion.setIdInstalacion(null);
        Visita sinTecnico = visitaConUuid(null);
        sinTecnico.setIdTecnico(null);
        Visita sinTipo = visitaConUuid(null);
        sinTipo.setTipoVisita(" ");
        for (Visita datos : List.of(sinOt, sinFecha, sinInstalacion, sinTecnico, sinTipo)) {
            assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                    () -> visitaService.crear(datos)).getStatusCode());
        }

        when(instalacionRepository.findById(2L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> visitaService.crear(visitaConUuid(null))).getStatusCode());
        when(instalacionRepository.findById(2L)).thenReturn(Optional.of(instalacion(3L, true)));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> visitaService.crear(visitaConUuid(null))).getStatusCode());
        when(instalacionRepository.findById(2L)).thenReturn(Optional.of(instalacion(2L, true)));
        when(usuarioClient.obtener(8L)).thenReturn(null);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> visitaService.crear(visitaConUuid(null))).getStatusCode());
        when(usuarioClient.obtener(8L)).thenReturn(tecnico(8L, false));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> visitaService.crear(visitaConUuid(null))).getStatusCode());
        when(usuarioClient.obtener(8L)).thenReturn(new UsuarioClient.UsuarioReferencia(8L, 2L, 4L, true));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> visitaService.crear(visitaConUuid(null))).getStatusCode());
        when(usuarioClient.obtener(8L)).thenReturn(tecnico(8L, true));
        when(asignacionRepository.findByIdTecnicoAndIdInstalacion(8L, 2L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> visitaService.crear(visitaConUuid(null))).getStatusCode());
    }

    @Test
    void actualizarSoloPermiteVisitasEnPreparacionYNumeroOtDisponible() {
        Visita existente = visita(1L, 2L, 8L, "EN_PREPARACION");
        Visita datos = visita(null, 2L, 8L, " ");
        datos.setNumeroOt(" OT-2 ");
        datos.setTipoVisita(" inspección ");
        when(visitaRepository.findById(1L)).thenReturn(Optional.of(existente));
        prepararCabeceraValida(2L, 8L);
        when(visitaRepository.findByNumeroOt("OT-2")).thenReturn(Optional.empty());
        when(visitaRepository.save(existente)).thenReturn(existente);

        Visita actualizada = visitaService.actualizar(1L, datos);

        assertEquals("OT-2", actualizada.getNumeroOt());
        assertEquals("INSPECCIÓN", actualizada.getTipoVisita());
        assertNotNull(actualizada.getUpdatedAt());

        existente.setEstado("CERRADA");
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> visitaService.actualizar(1L, datos)).getStatusCode());
        existente.setEstado("EN_PREPARACION");
        when(visitaRepository.findByNumeroOt("OT-2")).thenReturn(Optional.of(visita(2L, 2L, 8L, null)));
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> visitaService.actualizar(1L, datos)).getStatusCode());
    }

    @Test
    void tecnicoNoPuedeModificarTecnicoNiInstalacionDeLaVisita() {
        Visita existente = visita(1L, 2L, 8L, "EN_PREPARACION");
        when(visitaRepository.findById(1L)).thenReturn(Optional.of(existente));
        when(actorContext.rolId()).thenReturn(1L);
        when(actorContext.usuarioId()).thenReturn(8L);
        Visita datos = visita(null, 3L, 8L, "EN_PREPARACION");

        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> visitaService.actualizar(1L, datos)).getStatusCode());
    }

    @Test
    void agregarEquipoValidaVisitaInstalacionDuplicadosYCalculaOrden() {
        Visita visita = visita(1L, 2L, 8L, "EN_PREPARACION");
        when(visitaRepository.findById(1L)).thenReturn(Optional.of(visita));
        when(equipoRepository.findById(3L)).thenReturn(Optional.of(equipo(3L, 2L)));
        when(visitaEquipoRepository.findByIdVisitaOrderByOrdenAsc(1L))
                .thenReturn(List.of(new VisitaEquipo(), new VisitaEquipo()));
        when(visitaEquipoRepository.save(any(VisitaEquipo.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        VisitaEquipo agregado = visitaService.agregarEquipo(1L, new AgregarEquipoVisitaRequest(3L, null));

        assertEquals(3, agregado.getOrden());
        assertEquals("PENDIENTE", agregado.getEstado());
        verify(visitaEquipoRepository).save(any(VisitaEquipo.class));

        when(equipoRepository.findById(4L)).thenReturn(Optional.of(equipo(4L, 2L)));
        when(visitaEquipoRepository.findByIdVisitaAndIdEquipo(1L, 4L)).thenReturn(Optional.empty());
        assertEquals(5, visitaService.agregarEquipo(
                1L, new AgregarEquipoVisitaRequest(4L, 5)).getOrden());

        when(equipoRepository.findById(5L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> visitaService.agregarEquipo(1L, new AgregarEquipoVisitaRequest(5L, 1)))
                .getStatusCode());
        when(equipoRepository.findById(6L)).thenReturn(Optional.of(equipo(6L, 99L)));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> visitaService.agregarEquipo(1L, new AgregarEquipoVisitaRequest(6L, 1)))
                .getStatusCode());
        when(equipoRepository.findById(7L)).thenReturn(Optional.of(equipo(7L, 2L)));
        when(visitaEquipoRepository.findByIdVisitaAndIdEquipo(1L, 7L))
                .thenReturn(Optional.of(new VisitaEquipo()));
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> visitaService.agregarEquipo(1L, new AgregarEquipoVisitaRequest(7L, 1)))
                .getStatusCode());
    }

    @Test
    void equiposRetirarYActualizarEstadoExigenVisitaAbiertaYEquipoRelacionado() {
        Visita visita = visita(1L, 2L, 8L, "EN_PREPARACION");
        VisitaEquipo relacion = VisitaEquipo.builder().idVisita(1L).idEquipo(3L).build();
        when(visitaRepository.findById(1L)).thenReturn(Optional.of(visita));
        when(visitaEquipoRepository.findByIdVisitaOrderByOrdenAsc(1L)).thenReturn(List.of(relacion));
        when(visitaEquipoRepository.findByIdVisitaAndIdEquipo(1L, 3L)).thenReturn(Optional.of(relacion));
        when(visitaEquipoRepository.save(relacion)).thenReturn(relacion);

        assertEquals(List.of(relacion), visitaService.equipos(1L));
        visitaService.retirarEquipo(1L, 3L);
        assertEquals("REGISTRADO", visitaService.cambiarEstadoEquipo(1L, 3L, " registrado ").getEstado());
        assertEquals("NO_REALIZADO", visitaService.cambiarEstadoEquipo(1L, 3L, "NO_REALIZADO").getEstado());
        assertEquals("PENDIENTE", visitaService.cambiarEstadoEquipo(1L, 3L, "pendiente").getEstado());

        when(visitaEquipoRepository.findByIdVisitaAndIdEquipo(1L, 9L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> visitaService.cambiarEstadoEquipo(1L, 9L, "REGISTRADO")).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> visitaService.cambiarEstadoEquipo(1L, 3L, "INVALIDO")).getStatusCode());

        visita.setEstado("CERRADA");
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> visitaService.retirarEquipo(1L, 3L)).getStatusCode());
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> visitaService.agregarEquipo(1L, new AgregarEquipoVisitaRequest(3L, 1)))
                .getStatusCode());
    }

    @Test
    void cerrarRequiereRecepcionFirmaYAlMenosUnEquipo() {
        Visita visita = visita(1L, 2L, 8L, "EN_PREPARACION");
        when(visitaRepository.findById(1L)).thenReturn(Optional.of(visita));

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> visitaService.cerrar(1L)).getStatusCode());
        visita.setReceptorNombre("Receptor");
        visita.setReceptorRut("11.111.111-1");
        visita.setReceptorCargo("Jefe");
        visita.setFirmaReceptor(new byte[]{1, 2, 3});
        when(visitaEquipoRepository.findByIdVisitaOrderByOrdenAsc(1L)).thenReturn(List.of());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> visitaService.cerrar(1L)).getStatusCode());
        when(visitaEquipoRepository.findByIdVisitaOrderByOrdenAsc(1L))
                .thenReturn(List.of(new VisitaEquipo()));
        when(visitaRepository.save(visita)).thenReturn(visita);

        assertEquals("CERRADA", visitaService.cerrar(1L).getEstado());
        assertNotNull(visita.getUpdatedAt());
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> visitaService.cerrar(1L)).getStatusCode());
    }

    @Test
    void registraRecepcionPngOJpegYRechazaFirmasInvalidas() {
        Visita visita = visita(1L, 2L, 8L, "EN_PREPARACION");
        when(visitaRepository.findById(1L)).thenReturn(Optional.of(visita));
        when(visitaRepository.save(visita)).thenReturn(visita);

        byte[] png = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 1, 2, 3, 4};
        Visita recibida = visitaService.registrarRecepcion(
                1L, new DatosRecepcion(" Receptor ", " 11.111.111-1 ", " Cargo ", png));
        assertEquals("Receptor", recibida.getReceptorNombre());
        assertEquals("11.111.111-1", recibida.getReceptorRut());
        assertEquals("Cargo", recibida.getReceptorCargo());
        assertEquals(png, recibida.getFirmaReceptor());
        assertNotNull(recibida.getUpdatedAt());

        byte[] jpeg = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
        assertEquals(jpeg.length, visitaService.registrarRecepcion(
                1L, new DatosRecepcion("N", "R", "C", jpeg)).getFirmaReceptor().length);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> visitaService.registrarRecepcion(1L, new DatosRecepcion("N", "R", "C", new byte[]{1})))
                .getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> visitaService.registrarRecepcion(1L,
                        new DatosRecepcion("N", "R", "C", new byte[2 * 1024 * 1024 + 1])))
                .getStatusCode());
        visita.setEstado("CERRADA");
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> visitaService.registrarRecepcion(1L, new DatosRecepcion("N", "R", "C", png)))
                .getStatusCode());
    }

    @Test
    void registraVisitaSoloDespuesDeCerrarla() {
        Visita visita = visita(1L, 2L, 8L, "EN_PREPARACION");
        when(visitaRepository.findById(1L)).thenReturn(Optional.of(visita));
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> visitaService.registrar(1L)).getStatusCode());

        visita.setEstado("CERRADA");
        when(visitaRepository.save(visita)).thenReturn(visita);
        assertEquals("REGISTRADA", visitaService.registrar(1L).getEstado());
        assertNotNull(visita.getUpdatedAt());
    }

    private void prepararCabeceraValida(Long idInstalacion, Long idTecnico) {
        when(instalacionRepository.findById(idInstalacion))
                .thenReturn(Optional.of(instalacion(idInstalacion, true)));
        when(usuarioClient.obtener(idTecnico)).thenReturn(tecnico(idTecnico, true));
        when(asignacionRepository.findByIdTecnicoAndIdInstalacion(idTecnico, idInstalacion))
                .thenReturn(Optional.of(asignacion(idTecnico, idInstalacion)));
    }

    private Visita visita(Long id, Long instalacionId, Long tecnicoId, String estado) {
        return Visita.builder()
                .idVisita(id)
                .uuidSync("uuid-" + id)
                .numeroOt("OT-1")
                .fechaVisita(LocalDateTime.of(2026, 1, 5, 10, 0))
                .idInstalacion(instalacionId)
                .idTecnico(tecnicoId)
                .tipoVisita("MANTENCION")
                .estado(estado)
                .build();
    }

    private Visita visitaConUuid(String uuid) {
        Visita visita = visita(null, 2L, 8L, null);
        visita.setUuidSync(uuid);
        visita.setNumeroOt("OT-1");
        return visita;
    }

    private Instalacion instalacion(Long id, boolean activa) {
        return Instalacion.builder().idInstalacion(id).idEmpresa(4L).idUsuarioCliente(5L)
                .nombre("Instalación " + id).activa(activa).build();
    }

    private Equipo equipo(Long id, Long idInstalacion) {
        Equipo equipo = new Equipo();
        equipo.setIdEquipo(id);
        equipo.setIdInstalacion(idInstalacion);
        return equipo;
    }

    private UsuarioClient.UsuarioReferencia tecnico(Long id, boolean activo) {
        return new UsuarioClient.UsuarioReferencia(id, 1L, 4L, activo);
    }

    private AsignacionTecnico asignacion(Long tecnicoId, Long instalacionId) {
        return AsignacionTecnico.builder().idTecnico(tecnicoId).idInstalacion(instalacionId).build();
    }
}
