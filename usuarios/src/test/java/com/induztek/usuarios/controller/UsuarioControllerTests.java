package com.induztek.usuarios.controller;

import com.induztek.usuarios.dto.DatosActualizacion;
import com.induztek.usuarios.dto.DatosAltaCuenta;
import com.induztek.usuarios.dto.DatosPerfil;
import com.induztek.usuarios.dto.DatosRegistro;
import com.induztek.usuarios.model.AvatarUsuario;
import com.induztek.usuarios.repository.AvatarUsuarioRepository;
import com.induztek.usuarios.service.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioControllerTests {

    @Mock
    private UsuarioService usuarioService;
    @Mock
    private AvatarUsuarioRepository avatarRepository;

    private UsuarioController controller;

    @BeforeEach
    void setUp() {
        controller = new UsuarioController(usuarioService, avatarRepository);
    }

    @Test
    void delegaOperacionesDeCuentaYPerfilAlServicio() {
        controller.listar("Ana", 42L, 3L);
        controller.obtener(42L, 42L, 3L);
        controller.registrar(datosRegistro(), 7L);
        controller.alta(datosAlta(), 7L);
        controller.cambiarEstado(42L, false, 7L);
        controller.auditoria(42L, 3L);
        controller.actualizar(42L, datosActualizacion(), 7L);
        controller.actualizarPerfil(42L, new DatosPerfil("Ana", "Prueba", "+56911111111"), 42L, 2L);
        controller.completarPrimerIngreso(42L);
        controller.eliminar(42L, 7L);

        ArgumentCaptor<DatosAltaCuenta> alta = ArgumentCaptor.forClass(DatosAltaCuenta.class);
        verify(usuarioService).listar("Ana", 42L, 3L);
        verify(usuarioService).obtener(42L, 42L, 3L);
        verify(usuarioService, times(2)).alta(alta.capture(), eq(7L));
        assertEquals(7L, alta.getValue().actorId());
        assertEquals("ana@example.com", alta.getValue().correo());
        verify(usuarioService).cambiarEstado(42L, false, 7L);
        verify(usuarioService).validarAccesoAuditoria(3L);
        verify(usuarioService).listarAuditoria(42L);
        verify(usuarioService).actualizar(42L, datosActualizacion(), 7L);
        verify(usuarioService).actualizarPerfil(
                eq(42L), any(DatosPerfil.class), eq(42L), eq(2L));
        verify(usuarioService).completarPrimerIngreso(42L);
        verify(usuarioService).eliminar(42L, 7L);
    }

    @Test
    void subirAvatarGuardaContenidoYDevuelveElPerfil() throws Exception {
        byte[] image = new byte[]{1, 2, 3};
        MockMultipartFile archivo = new MockMultipartFile("archivo", "avatar.png", "image/png", image);

        controller.subirAvatar(42L, archivo, 42L, 2L);

        verify(usuarioService).validarAccesoAvatar(42L, 42L, 2L);
        ArgumentCaptor<AvatarUsuario> avatar = ArgumentCaptor.forClass(AvatarUsuario.class);
        verify(avatarRepository).save(avatar.capture());
        assertEquals(42L, avatar.getValue().getUsuarioId());
        assertEquals("image/png", avatar.getValue().getTipoContenido());
        assertArrayEquals(image, avatar.getValue().getContenido());
        verify(usuarioService).obtener(42L, 42L, 2L);
    }

    @Test
    void subirAvatarRechazaArchivosVaciosONoImagenes() {
        MockMultipartFile vacio = new MockMultipartFile("archivo", "avatar.png", "image/png", new byte[0]);
        MockMultipartFile texto = new MockMultipartFile("archivo", "avatar.txt", "text/plain", new byte[]{1});

        assertThrows(ResponseStatusException.class,
                () -> controller.subirAvatar(42L, vacio, 42L, 2L));
        assertThrows(ResponseStatusException.class,
                () -> controller.subirAvatar(42L, texto, 42L, 2L));
    }

    @Test
    void descargarAvatarDevuelveElContenidoO404() {
        byte[] image = new byte[]{4, 5, 6};
        when(avatarRepository.findById(42L))
                .thenReturn(Optional.of(new AvatarUsuario(42L, image, "image/png")));

        var response = controller.obtenerAvatar(42L, 42L, 2L);

        assertEquals("image/png", response.getHeaders().getContentType().toString());
        assertArrayEquals(image, response.getBody());
        verify(usuarioService).validarAccesoAvatar(42L, 42L, 2L);

        when(avatarRepository.findById(43L)).thenReturn(Optional.empty());
        assertThrows(ResponseStatusException.class, () -> controller.obtenerAvatar(43L, 43L, 2L));
    }

    private DatosRegistro datosRegistro() {
        return new DatosRegistro(
                "Ana", "Prueba", "17.284.519-3", "ana@example.com", "+56912345678", 4L, 2L);
    }

    private DatosAltaCuenta datosAlta() {
        return new DatosAltaCuenta(
                7L, "Ana", "Prueba", "17.284.519-3", "ana@example.com", "+56912345678", 4L, 2L);
    }

    private DatosActualizacion datosActualizacion() {
        return new DatosActualizacion(
                "Ana", "Prueba", "17.284.519-3", "ana@example.com", "+56912345678", 4L, 2L);
    }
}
