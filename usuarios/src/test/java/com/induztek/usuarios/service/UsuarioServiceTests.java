package com.induztek.usuarios.service;

import com.induztek.usuarios.client.AuthClient;
import com.induztek.usuarios.client.EmpresaClient;
import com.induztek.usuarios.dto.DatosRegistro;
import com.induztek.usuarios.dto.DatosAltaCuenta;
import com.induztek.usuarios.dto.DatosPerfil;
import com.induztek.usuarios.dto.EmpresaDto;
import com.induztek.usuarios.dto.DatosActualizacion;
import com.induztek.usuarios.model.Usuario;
import com.induztek.usuarios.repository.AvatarUsuarioRepository;
import com.induztek.usuarios.repository.AuditoriaUsuarioRepository;
import com.induztek.usuarios.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
class UsuarioServiceTests {

    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private EmpresaClient empresaClient;
    @Mock
    private AuthClient authClient;
    @Mock
    private AuditoriaUsuarioRepository auditoriaRepository;
    @Mock
    private AvatarUsuarioRepository avatarRepository;
    @InjectMocks
    private UsuarioService usuarioService;

    @Test
    void registrarRechazaRutInvalidoAntesDeConsultarServiciosRemotos() {
        DatosRegistro datos = new DatosRegistro(
                "Ana",
                "Prueba",
                "11.111.111-2",
                "ana@example.com",
                "+56912345678",
                4L,
                2L
        );

        assertThrows(ResponseStatusException.class, () -> usuarioService.registrar(datos));

        verifyNoInteractions(usuarioRepository, empresaClient, authClient, auditoriaRepository);
    }

    @Test
    void registrarNormalizaLosDatosYDevuelveLaRespuesta() {
        when(empresaClient.obtener(4L)).thenReturn(new EmpresaDto(4L, "Empresa cliente"));
        when(usuarioRepository.existsByRut("17.284.519-3")).thenReturn(false);
        when(usuarioRepository.existsByCorreoIgnoreCase("ANA@example.com")).thenReturn(false);
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocacion -> {
            Usuario guardado = invocacion.getArgument(0);
            guardado.setId(50L);
            return guardado;
        });
        when(avatarRepository.existsById(50L)).thenReturn(false);

        var respuesta = usuarioService.registrar(datosRegistroValido());

        ArgumentCaptor<Usuario> usuario = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(usuario.capture());
        assertEquals("Ana", usuario.getValue().getNombre());
        assertEquals("ana@example.com", usuario.getValue().getCorreo());
        assertEquals("Empresa cliente", respuesta.empresaNombre());
        assertTrue(respuesta.debeCambiarClave());
    }

    @Test
    void registrarRechazaRutDuplicado() {
        when(empresaClient.obtener(4L)).thenReturn(new EmpresaDto(4L, "Empresa cliente"));
        when(usuarioRepository.existsByRut("17.284.519-3")).thenReturn(true);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> usuarioService.registrar(datosRegistroValido())
        );

        assertEquals(409, error.getStatusCode().value());
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void registrarRechazaCorreoDuplicado() {
        when(empresaClient.obtener(4L)).thenReturn(new EmpresaDto(4L, "Empresa cliente"));
        when(usuarioRepository.existsByRut("17.284.519-3")).thenReturn(false);
        when(usuarioRepository.existsByCorreoIgnoreCase("ANA@example.com")).thenReturn(true);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> usuarioService.registrar(datosRegistroValido())
        );

        assertEquals(409, error.getStatusCode().value());
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void registrarRechazaEmpresaInexistente() {
        when(empresaClient.obtener(4L)).thenReturn(null);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> usuarioService.registrar(datosRegistroValido())
        );

        assertEquals(400, error.getStatusCode().value());
        verifyNoInteractions(usuarioRepository);
    }

    @Test
    void listarPorNombreIncluyeNombreDeEmpresa() {
        Usuario usuario = usuarioValido();
        when(usuarioRepository.findByNombreContainingIgnoreCaseOrRutContainingIgnoreCaseOrderByNombreAsc(
                "Ana", "Ana")).thenReturn(List.of(usuario));
        when(empresaClient.listar()).thenReturn(List.of(new EmpresaDto(4L, "Empresa cliente")));
        when(avatarRepository.existsById(20L)).thenReturn(true);

        var resultado = usuarioService.listar("Ana", 1L, 3L);

        assertEquals(1, resultado.size());
        assertEquals("Empresa cliente", resultado.get(0).empresaNombre());
        assertEquals("/api/usuarios/20/avatar", resultado.get(0).avatarUrl());
    }

    @Test
    void listarSinFiltroUsaOrdenPorNombreYNombreDeEmpresaPredeterminado() {
        when(usuarioRepository.findAllByOrderByNombreAsc()).thenReturn(List.of(usuarioValido()));
        when(empresaClient.listar()).thenReturn(List.of());
        when(avatarRepository.existsById(20L)).thenReturn(false);

        var resultado = usuarioService.listar(" ", 1L, 3L);

        assertEquals(1, resultado.size());
        assertEquals("", resultado.get(0).empresaNombre());
        assertNull(resultado.get(0).avatarUrl());
    }

    @Test
    void listarComoClienteDevuelveSoloSuPropioUsuario() {
        when(usuarioRepository.findById(20L)).thenReturn(Optional.of(usuarioValido()));
        when(empresaClient.obtener(4L)).thenReturn(new EmpresaDto(4L, "Empresa cliente"));
        when(avatarRepository.existsById(20L)).thenReturn(false);

        var resultado = usuarioService.listar(null, 20L, 2L);

        assertEquals(1, resultado.size());
        assertEquals(20L, resultado.get(0).id());
        verify(usuarioRepository).findById(20L);
    }

    @Test
    void obtenerImpideQueUnClienteConsulteOtroUsuario() {
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> usuarioService.obtener(21L, 20L, 2L)
        );

        assertEquals(403, error.getStatusCode().value());
        verifyNoInteractions(usuarioRepository);
    }

    @Test
    void altaCreaUsuarioCredencialesYRegistroDeAuditoria() {
        Usuario administrador = Usuario.builder().id(1L).rolId(3L).activo(true).build();
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(administrador));
        when(empresaClient.obtener(4L)).thenReturn(new EmpresaDto(4L, "Empresa cliente"));
        when(usuarioRepository.existsByRut("17.284.519-3")).thenReturn(false);
        when(usuarioRepository.existsByCorreoIgnoreCase("ana@example.com")).thenReturn(false);
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocacion -> {
            Usuario guardado = invocacion.getArgument(0);
            guardado.setId(50L);
            return guardado;
        });
        when(avatarRepository.existsById(50L)).thenReturn(false);

        var respuesta = usuarioService.alta(new DatosAltaCuenta(
                1L, "Ana", "Prueba", "17.284.519-3", "ana@example.com",
                "+56912345678", 4L, 2L), 1L);

        assertEquals("ana@example.com", respuesta.usuario().correo());
        verify(authClient).crearCredencialTemporal(50L, "ana@example.com");
        verify(auditoriaRepository).save(any());
    }

    @Test
    void actualizarPerfilRechazaEdicionDeOtroUsuario() {
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> usuarioService.actualizarPerfil(
                        20L, new DatosPerfil("Ana", "Prueba", "+56911111111"), 21L, 2L)
        );

        assertEquals(403, error.getStatusCode().value());
        verifyNoInteractions(usuarioRepository);
    }

    @Test
    void actualizarPerfilGuardaCambiosYRegistraAuditoria() {
        Usuario usuario = usuarioValido();
        when(usuarioRepository.findById(20L)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.save(usuario)).thenReturn(usuario);
        when(empresaClient.obtener(4L)).thenReturn(new EmpresaDto(4L, "Empresa cliente"));
        when(avatarRepository.existsById(20L)).thenReturn(false);

        var respuesta = usuarioService.actualizarPerfil(
                20L, new DatosPerfil(" Ana Nueva ", " Apellido ", " +56922222222 "), 20L, 2L);

        assertEquals("Ana Nueva", respuesta.nombre());
        assertEquals("Apellido", respuesta.apellido());
        assertEquals("+56922222222", respuesta.telefono());
        verify(auditoriaRepository).save(any());
    }

    @Test
    void actualizarPerfilRechazaCamposObligatoriosVacios() {
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> usuarioService.actualizarPerfil(
                        20L, new DatosPerfil(" ", "Prueba", "+56911111111"), 20L, 2L)
        );

        assertEquals(400, error.getStatusCode().value());
        verifyNoInteractions(usuarioRepository);
    }

    @Test
    void cambiarEstadoRegistraAuditoriaAdministrativa() {
        Usuario administrador = Usuario.builder().id(1L).rolId(3L).activo(true).build();
        Usuario usuario = usuarioValido();
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(administrador));
        when(usuarioRepository.findById(20L)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.save(usuario)).thenReturn(usuario);
        when(empresaClient.obtener(4L)).thenReturn(new EmpresaDto(4L, "Empresa cliente"));
        when(avatarRepository.existsById(20L)).thenReturn(false);

        var respuesta = usuarioService.cambiarEstado(20L, false, 1L);

        assertEquals(false, usuario.isActivo());
        assertEquals(false, respuesta.activo());
        verify(auditoriaRepository).save(any());
    }

    @Test
    void completarPrimerIngresoEliminaElIndicadorDeCambioDeClave() {
        Usuario usuario = usuarioValido();
        when(usuarioRepository.findById(20L)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.save(usuario)).thenReturn(usuario);

        usuarioService.completarPrimerIngreso(20L);

        assertEquals(false, usuario.isDebeCambiarClave());
        verify(auditoriaRepository).save(any());
    }

    @Test
    void actualizarPersisteLosDatosNormalizadosYAudita() {
        Usuario existente = usuarioValido();
        when(usuarioRepository.findById(20L)).thenReturn(Optional.of(existente));
        when(empresaClient.obtener(4L)).thenReturn(new EmpresaDto(4L, "Empresa cliente"));
        when(usuarioRepository.existsByRutAndIdNot("17.284.519-3", 20L)).thenReturn(false);
        when(usuarioRepository.existsByCorreoIgnoreCaseAndIdNot("ANA.NUEVA@example.com", 20L))
                .thenReturn(false);
        when(usuarioRepository.save(existente)).thenReturn(existente);
        when(avatarRepository.existsById(20L)).thenReturn(false);

        var respuesta = usuarioService.actualizar(20L, new DatosActualizacion(
                " Ana Nueva ", " Apellido ", "17.284.519-3", " ANA.NUEVA@example.com ",
                " +56922222222 ", 4L, 2L), 1L);

        assertEquals("ana.nueva@example.com", respuesta.correo());
        assertEquals("Ana Nueva", respuesta.nombre());
        verify(auditoriaRepository).save(any());
    }

    @Test
    void eliminarDesactivaLaCuentaYRegistraAuditoria() {
        Usuario usuario = usuarioValido();
        when(usuarioRepository.findById(20L)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.save(usuario)).thenReturn(usuario);

        usuarioService.eliminar(20L, 1L);

        assertFalse(usuario.isActivo());
        verify(auditoriaRepository).save(any());
    }

    @Test
    void altaRevierteLaCuentaSiFallaLaCreacionDeCredenciales() {
        Usuario administrador = Usuario.builder().id(1L).rolId(3L).activo(true).build();
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(administrador));
        when(empresaClient.obtener(4L)).thenReturn(new EmpresaDto(4L, "Empresa cliente"));
        when(usuarioRepository.existsByRut("17.284.519-3")).thenReturn(false);
        when(usuarioRepository.existsByCorreoIgnoreCase("ana@example.com")).thenReturn(false);
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocacion -> {
            Usuario guardado = invocacion.getArgument(0);
            guardado.setId(50L);
            return guardado;
        });
        org.mockito.Mockito.doThrow(new IllegalStateException("auth unavailable"))
                .when(authClient).crearCredencialTemporal(50L, "ana@example.com");

        assertThrows(IllegalStateException.class, () -> usuarioService.alta(new DatosAltaCuenta(
                1L, "Ana", "Prueba", "17.284.519-3", "ana@example.com",
                "+56912345678", 4L, 2L), 1L));

        verify(authClient).eliminarCredencial(50L);
        verify(usuarioRepository).delete(any(Usuario.class));
    }

    @Test
    void listarAuditoriaConsultaElHistorialDelUsuario() {
        when(auditoriaRepository.findByUsuarioAfectadoIdOrderByFechaDesc(20L)).thenReturn(List.of());

        assertTrue(usuarioService.listarAuditoria(20L).isEmpty());
        verify(auditoriaRepository).findByUsuarioAfectadoIdOrderByFechaDesc(20L);
    }

    @Test
    void validarAccesoAuditoriaRechazaRolesNoAdministrativos() {
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> usuarioService.validarAccesoAuditoria(2L)
        );

        assertEquals(403, error.getStatusCode().value());
    }

    private DatosRegistro datosRegistroValido() {
        return new DatosRegistro(
                " Ana ",
                " Prueba ",
                "17.284.519-3",
                " ANA@example.com ",
                " +56912345678 ",
                4L,
                2L
        );
    }

    private Usuario usuarioValido() {
        return Usuario.builder()
                .id(20L)
                .nombre("Ana")
                .apellido("Prueba")
                .rut("17.284.519-3")
                .correo("ana@example.com")
                .telefono("+56912345678")
                .empresaId(4L)
                .rolId(2L)
                .activo(true)
                .debeCambiarClave(true)
                .build();
    }
}
