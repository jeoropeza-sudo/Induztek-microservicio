package com.induztek.empresas.service;

import com.induztek.empresas.client.UsuarioClient;
import com.induztek.empresas.dto.DatosEmpresa;
import com.induztek.empresas.model.Empresa;
import com.induztek.empresas.repository.EmpresaRepository;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmpresaServiceTests {

    @Mock
    private EmpresaRepository empresaRepository;
    @Mock
    private UsuarioClient usuarioClient;
    @InjectMocks
    private EmpresaService empresaService;

    @Test
    void crearEmpresaValidaNormalizaCorreoYPersiste() {
        DatosEmpresa datos = new DatosEmpresa(
                "Empresa de prueba",
                "11.111.111-1",
                "Servicios",
                "Av. Central 123",
                "Contacto",
                " CONTACTO@EXAMPLE.COM ",
                "+56912345678"
        );
        when(empresaRepository.save(any(Empresa.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        Empresa creada = empresaService.crear(datos);

        assertEquals("contacto@example.com", creada.getContactoCorreo());
        assertEquals("11.111.111-1", creada.getRut());
        verify(empresaRepository).save(any(Empresa.class));
    }

    @Test
    void crearEmpresaRechazaRutInvalidoSinGuardar() {
        DatosEmpresa datos = new DatosEmpresa(
                "Empresa de prueba",
                "11.111.111-2",
                "Servicios",
                "Av. Central 123",
                "Contacto",
                "contacto@example.com",
                "+56912345678"
        );

        assertThrows(ResponseStatusException.class, () -> empresaService.crear(datos));
    }

    @Test
    void listarEmpresasPermiteConsultaAdministrativaSinUsuarioRemoto() {
        List<Empresa> empresas = List.of(Empresa.builder().id(1L).nombre("Empresa A").build());
        when(empresaRepository.findAllByOrderByNombreAsc()).thenReturn(empresas);

        assertEquals(empresas, empresaService.listar(null, 3L));

        verify(usuarioClient, never()).obtener(any());
    }

    @Test
    void listarEmpresasLimitaClienteASuEmpresa() {
        Empresa empresa = Empresa.builder().id(4L).nombre("Empresa cliente").build();
        when(usuarioClient.obtener(20L)).thenReturn(new UsuarioClient.UsuarioReferencia(20L, 4L, true));
        when(empresaRepository.findById(4L)).thenReturn(Optional.of(empresa));

        assertEquals(List.of(empresa), empresaService.listar(20L, 2L));
    }

    @Test
    void listarEmpresasRechazaUsuarioSinEmpresaActiva() {
        when(usuarioClient.obtener(20L)).thenReturn(new UsuarioClient.UsuarioReferencia(20L, null, false));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> empresaService.listar(20L, 2L)
        );

        assertEquals(403, error.getStatusCode().value());
    }

    @Test
    void obtenerEmpresaPermiteConsultaDelMismoCliente() {
        Empresa empresa = Empresa.builder().id(4L).nombre("Empresa cliente").build();
        when(empresaRepository.findById(4L)).thenReturn(Optional.of(empresa));
        when(usuarioClient.obtener(20L)).thenReturn(new UsuarioClient.UsuarioReferencia(20L, 4L, true));

        assertEquals(empresa, empresaService.obtener(4L, 20L, 2L));
    }

    @Test
    void obtenerEmpresaRechazaAccesoDeOtroCliente() {
        when(empresaRepository.findById(4L)).thenReturn(Optional.of(Empresa.builder().id(4L).build()));
        when(usuarioClient.obtener(20L)).thenReturn(new UsuarioClient.UsuarioReferencia(20L, 9L, true));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> empresaService.obtener(4L, 20L, 2L)
        );

        assertEquals(403, error.getStatusCode().value());
    }

    @Test
    void crearEmpresaRechazaNombreDuplicado() {
        DatosEmpresa datos = datosEmpresa();
        when(empresaRepository.existsByNombreIgnoreCase("Empresa de prueba")).thenReturn(true);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> empresaService.crear(datos)
        );

        assertEquals(409, error.getStatusCode().value());
        verify(empresaRepository, never()).save(any(Empresa.class));
    }

    @Test
    void actualizarEmpresaNormalizaCorreoYGuardaLosCambios() {
        Empresa existente = Empresa.builder().id(4L).nombre("Nombre anterior").build();
        when(empresaRepository.findById(4L)).thenReturn(Optional.of(existente));
        when(empresaRepository.save(any(Empresa.class))).thenAnswer(invocacion -> invocacion.getArgument(0));
        DatosEmpresa datos = new DatosEmpresa(
                " Empresa actualizada ",
                "11.111.111-1",
                " Servicios ",
                " Av. Central 123 ",
                " Contacto ",
                " CONTACTO@EXAMPLE.COM ",
                "+56912345678"
        );

        Empresa actualizada = empresaService.actualizar(4L, datos);

        assertEquals("Empresa actualizada", actualizada.getNombre());
        assertEquals("contacto@example.com", actualizada.getContactoCorreo());
        assertEquals("Servicios", actualizada.getGiro());
        verify(empresaRepository).save(existente);
    }

    private DatosEmpresa datosEmpresa() {
        return new DatosEmpresa(
                "Empresa de prueba",
                "11.111.111-1",
                "Servicios",
                "Av. Central 123",
                "Contacto",
                "contacto@example.com",
                "+56912345678"
        );
    }
}
