package com.induztek.equipos.service;

import com.induztek.equipos.client.UsuarioClient;
import com.induztek.equipos.model.AsignacionTecnico;
import com.induztek.equipos.model.Equipo;
import com.induztek.equipos.model.Instalacion;
import com.induztek.equipos.repository.AsignacionTecnicoRepository;
import com.induztek.equipos.repository.EquipoRepository;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccesoEquiposServiceTests {

    @Mock private ActorContext actorContext;
    @Mock private UsuarioClient usuarioClient;
    @Mock private InstalacionRepository instalacionRepository;
    @Mock private AsignacionTecnicoRepository asignacionRepository;
    @Mock private EquipoRepository equipoRepository;
    @InjectMocks private AccesoEquiposService accesoService;

    @Test
    void administradoresAccedenSinConsultarAsignacionesNiUsuarios() {
        when(actorContext.esAdministrador()).thenReturn(true);
        Instalacion instalacion = instalacion(2L, 4L, true);
        Equipo equipo = new Equipo();
        when(equipoRepository.findAll()).thenReturn(List.of(equipo));

        accesoService.validarInstalacion(2L);
        accesoService.validarEquipo(equipo);
        assertEquals(List.of(equipo), accesoService.equiposVisibles());

        verifyNoInteractions(usuarioClient, instalacionRepository, asignacionRepository);
        verify(equipoRepository).findAll();
    }

    @Test
    void tecnicoSoloAccedeAInstalacionesAsignadas() {
        when(actorContext.esAdministrador()).thenReturn(false);
        when(actorContext.usuarioId()).thenReturn(10L);
        when(actorContext.rolId()).thenReturn(1L);
        when(instalacionRepository.findById(2L)).thenReturn(Optional.of(instalacion(2L, 4L, true)));
        when(asignacionRepository.findByIdTecnicoAndIdInstalacion(10L, 2L))
                .thenReturn(Optional.of(AsignacionTecnico.builder().idTecnico(10L).idInstalacion(2L).build()));
        when(asignacionRepository.findByIdTecnico(10L)).thenReturn(List.of(
                AsignacionTecnico.builder().idTecnico(10L).idInstalacion(2L).build()));
        when(equipoRepository.findByIdInstalacion(2L)).thenReturn(List.of(new Equipo()));

        accesoService.validarInstalacion(2L);
        assertEquals(List.of(2L), accesoService.instalacionesVisibles());
        assertEquals(1, accesoService.equiposVisibles().size());
    }

    @Test
    void clienteSoloVeInstalacionesActivasDeSuEmpresa() {
        when(actorContext.esAdministrador()).thenReturn(false);
        when(actorContext.usuarioId()).thenReturn(20L);
        when(actorContext.rolId()).thenReturn(2L);
        when(usuarioClient.obtener(20L)).thenReturn(new UsuarioClient.UsuarioReferencia(20L, 2L, 4L, true));
        when(instalacionRepository.findById(3L)).thenReturn(Optional.of(instalacion(3L, 4L, true)));
        when(instalacionRepository.findByIdEmpresaAndActivaTrueOrderByNombreAsc(4L))
                .thenReturn(List.of(instalacion(3L, 4L, true)));
        when(equipoRepository.findByIdInstalacion(3L)).thenReturn(List.of(new Equipo()));

        accesoService.validarInstalacion(3L);
        assertEquals(List.of(3L), accesoService.instalacionesVisibles());
        assertEquals(1, accesoService.equiposVisibles().size());
    }

    @Test
    void rechazaInstalacionInexistenteInactivaYActoresNoAutorizados() {
        when(actorContext.esAdministrador()).thenReturn(false);
        when(actorContext.rolId()).thenReturn(1L);
        when(actorContext.usuarioId()).thenReturn(10L);
        when(instalacionRepository.findById(9L)).thenReturn(Optional.empty());

        ResponseStatusException noExiste = assertThrows(
                ResponseStatusException.class, () -> accesoService.validarInstalacion(9L));
        assertEquals(HttpStatus.NOT_FOUND, noExiste.getStatusCode());

        when(instalacionRepository.findById(8L)).thenReturn(Optional.of(instalacion(8L, 4L, false)));
        ResponseStatusException inactiva = assertThrows(
                ResponseStatusException.class, () -> accesoService.validarInstalacion(8L));
        assertEquals(HttpStatus.NOT_FOUND, inactiva.getStatusCode());

        when(instalacionRepository.findById(2L)).thenReturn(Optional.of(instalacion(2L, 4L, true)));
        when(asignacionRepository.findByIdTecnicoAndIdInstalacion(10L, 2L)).thenReturn(Optional.empty());
        ResponseStatusException sinAsignacion = assertThrows(
                ResponseStatusException.class, () -> accesoService.validarInstalacion(2L));
        assertEquals(HttpStatus.FORBIDDEN, sinAsignacion.getStatusCode());
    }

    @Test
    void rechazaClienteSinReferenciaActivaEmpresaOConRolDesconocido() {
        when(actorContext.esAdministrador()).thenReturn(false);
        when(actorContext.rolId()).thenReturn(2L);
        when(actorContext.usuarioId()).thenReturn(20L);
        when(instalacionRepository.findById(2L)).thenReturn(Optional.of(instalacion(2L, 4L, true)));
        when(usuarioClient.obtener(20L)).thenReturn(null);

        assertEquals(HttpStatus.FORBIDDEN,
                assertThrows(ResponseStatusException.class, () -> accesoService.validarInstalacion(2L))
                        .getStatusCode());

        when(usuarioClient.obtener(20L)).thenReturn(new UsuarioClient.UsuarioReferencia(20L, 2L, null, true));
        assertEquals(HttpStatus.FORBIDDEN,
                assertThrows(ResponseStatusException.class, () -> accesoService.instalacionesVisibles())
                        .getStatusCode());

        when(usuarioClient.obtener(20L)).thenReturn(new UsuarioClient.UsuarioReferencia(20L, 2L, 4L, false));
        assertEquals(HttpStatus.FORBIDDEN,
                assertThrows(ResponseStatusException.class, () -> accesoService.instalacionesVisibles())
                        .getStatusCode());

        when(actorContext.rolId()).thenReturn(9L);
        assertEquals(HttpStatus.FORBIDDEN,
                assertThrows(ResponseStatusException.class, () -> accesoService.instalacionesVisibles())
                        .getStatusCode());
    }

    @Test
    void rolClienteConEmpresaDistintaNoPuedeUsarLaInstalacion() {
        when(actorContext.esAdministrador()).thenReturn(false);
        when(actorContext.rolId()).thenReturn(2L);
        when(actorContext.usuarioId()).thenReturn(20L);
        when(usuarioClient.obtener(20L)).thenReturn(new UsuarioClient.UsuarioReferencia(20L, 2L, 8L, true));
        when(instalacionRepository.findById(3L)).thenReturn(Optional.of(instalacion(3L, 4L, true)));

        assertThrows(ResponseStatusException.class, () -> accesoService.validarInstalacion(3L));
    }

    private Instalacion instalacion(Long id, Long empresaId, boolean activa) {
        return Instalacion.builder()
                .idInstalacion(id)
                .idEmpresa(empresaId)
                .idUsuarioCliente(20L)
                .nombre("Instalación " + id)
                .activa(activa)
                .build();
    }
}
