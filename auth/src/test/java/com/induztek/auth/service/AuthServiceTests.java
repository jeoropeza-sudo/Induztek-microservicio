package com.induztek.auth.service;

import com.induztek.auth.client.UsuarioClient;
import com.induztek.auth.dto.DatosLogin;
import com.induztek.auth.dto.UsuarioDto;
import com.induztek.auth.model.Credencial;
import com.induztek.auth.model.IntentoAcceso;
import com.induztek.auth.model.TokenRestablecimiento;
import com.induztek.auth.repository.CredencialRepository;
import com.induztek.auth.repository.IntentoAccesoRepository;
import com.induztek.auth.repository.TokenRestablecimientoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.List;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTests {

    @Mock
    private CredencialRepository credencialRepository;
    @Mock
    private TokenRestablecimientoRepository tokenRepository;
    @Mock
    private IntentoAccesoRepository intentoAccesoRepository;
    @Mock
    private PasswordEncoder cifradorContrasenas;
    @Mock
    private JwtService jwtService;
    @Mock
    private UsuarioClient usuarioClient;
    @Mock
    private CorreoService correoService;
    @InjectMocks
    private AuthService authService;

    @Test
    void iniciarSesionEntregaTokenYReiniciaIntentosTrasAutenticar() {
        Credencial credencial = Credencial.builder()
                .usuarioId(15L)
                .correo("cliente@example.com")
                .contrasena("hash")
                .primerIngreso(false)
                .build();
        IntentoAcceso intento = new IntentoAcceso();
        intento.setCorreo("cliente@example.com");
        intento.setFallos(2);
        when(intentoAccesoRepository.findByCorreo("cliente@example.com")).thenReturn(Optional.of(intento));
        when(credencialRepository.findByCorreo("cliente@example.com")).thenReturn(Optional.of(credencial));
        when(cifradorContrasenas.matches("clave-correcta", "hash")).thenReturn(true);
        when(usuarioClient.obtener(15L)).thenReturn(new UsuarioDto(15L, 2L, "cliente@example.com", true, false));
        when(jwtService.crearToken(15L, 2L, false)).thenReturn("jwt-valido");

        var respuesta = authService.iniciarSesion(new DatosLogin(" CLIENTE@example.com ", "clave-correcta"));

        assertEquals("jwt-valido", respuesta.token());
        assertEquals(15L, respuesta.usuarioId());
        verify(intentoAccesoRepository).delete(intento);
    }

    @Test
    void iniciarSesionConContrasenaTemporalDevuelvePrimerIngresoObligatorio() {
        Credencial credencial = Credencial.builder()
                .usuarioId(15L)
                .correo("cliente@example.com")
                .contrasena("hash-temporal")
                .primerIngreso(true)
                .build();
        when(intentoAccesoRepository.findByCorreo("cliente@example.com")).thenReturn(Optional.empty());
        when(credencialRepository.findByCorreo("cliente@example.com")).thenReturn(Optional.of(credencial));
        when(cifradorContrasenas.matches("clave-temporal", "hash-temporal")).thenReturn(true);
        when(usuarioClient.obtener(15L)).thenReturn(new UsuarioDto(15L, 2L, "cliente@example.com", true, true));
        when(jwtService.crearToken(15L, 2L, true)).thenReturn("jwt-primer-ingreso");

        var respuesta = authService.iniciarSesion(new DatosLogin("cliente@example.com", "clave-temporal"));

        assertEquals("jwt-primer-ingreso", respuesta.token());
        assertTrue(respuesta.primerIngreso());
        verify(jwtService).crearToken(15L, 2L, true);
    }

    @Test
    void iniciarSesionConClaveIncorrectaRegistraFallo() {
        when(intentoAccesoRepository.findByCorreo("cliente@example.com")).thenReturn(Optional.empty());
        when(credencialRepository.findByCorreo("cliente@example.com")).thenReturn(Optional.empty());

        assertThrows(ResponseStatusException.class, () ->
                authService.iniciarSesion(new DatosLogin("cliente@example.com", "incorrecta")));

        verify(intentoAccesoRepository).save(any(IntentoAcceso.class));
    }

    @Test
    void iniciarSesionBloqueadoNoConsultaCredenciales() {
        IntentoAcceso intento = new IntentoAcceso();
        intento.setCorreo("cliente@example.com");
        intento.setFallos(5);
        intento.setBloqueadoHasta(LocalDateTime.now().plusMinutes(1));
        when(intentoAccesoRepository.findByCorreo("cliente@example.com")).thenReturn(Optional.of(intento));

        ResponseStatusException error = assertThrows(ResponseStatusException.class, () ->
                authService.iniciarSesion(new DatosLogin("cliente@example.com", "clave-correcta")));

        assertEquals(429, error.getStatusCode().value());
        verify(credencialRepository, never()).findByCorreo("cliente@example.com");
    }

    @Test
    void iniciarSesionRechazaCuentaSinUsuarioAsociado() {
        Credencial credencial = Credencial.builder()
                .usuarioId(15L)
                .correo("cliente@example.com")
                .contrasena("hash")
                .build();
        when(intentoAccesoRepository.findByCorreo("cliente@example.com")).thenReturn(Optional.empty());
        when(credencialRepository.findByCorreo("cliente@example.com")).thenReturn(Optional.of(credencial));
        when(cifradorContrasenas.matches("clave-correcta", "hash")).thenReturn(true);
        when(usuarioClient.obtener(15L)).thenReturn(null);

        ResponseStatusException error = assertThrows(ResponseStatusException.class, () ->
                authService.iniciarSesion(new DatosLogin("cliente@example.com", "clave-correcta")));

        assertEquals(401, error.getStatusCode().value());
        verify(intentoAccesoRepository, never()).delete(any(IntentoAcceso.class));
    }

    @Test
    void iniciarSesionRechazaUsuarioInactivo() {
        Credencial credencial = Credencial.builder()
                .usuarioId(15L)
                .correo("cliente@example.com")
                .contrasena("hash")
                .build();
        when(intentoAccesoRepository.findByCorreo("cliente@example.com")).thenReturn(Optional.empty());
        when(credencialRepository.findByCorreo("cliente@example.com")).thenReturn(Optional.of(credencial));
        when(cifradorContrasenas.matches("clave-correcta", "hash")).thenReturn(true);
        when(usuarioClient.obtener(15L)).thenReturn(new UsuarioDto(15L, 2L, "cliente@example.com", false, false));

        ResponseStatusException error = assertThrows(ResponseStatusException.class, () ->
                authService.iniciarSesion(new DatosLogin("cliente@example.com", "clave-correcta")));

        assertEquals(401, error.getStatusCode().value());
        verify(intentoAccesoRepository, never()).delete(any(IntentoAcceso.class));
    }

    @Test
    void crearCredencialNormalizaCorreoYGuardaHash() {
        when(credencialRepository.existsByCorreo("cliente@example.com")).thenReturn(false);
        when(credencialRepository.existsByUsuarioId(15L)).thenReturn(false);
        when(usuarioClient.obtener(15L)).thenReturn(
                new UsuarioDto(15L, 2L, "cliente@example.com", true, true));
        when(cifradorContrasenas.encode("clave-segura")).thenReturn("hash-seguro");

        authService.crearCredencial(new com.induztek.auth.dto.DatosCredencial(
                15L, " CLIENTE@example.com ", "clave-segura"));

        ArgumentCaptor<Credencial> credencial = ArgumentCaptor.forClass(Credencial.class);
        verify(credencialRepository).save(credencial.capture());
        assertEquals("cliente@example.com", credencial.getValue().getCorreo());
        assertEquals("hash-seguro", credencial.getValue().getContrasena());
        assertTrue(credencial.getValue().isPrimerIngreso());
    }

    @Test
    void crearCredencialTemporalEnviaUnaContrasenaTemporal() {
        when(usuarioClient.obtener(15L)).thenReturn(
                new UsuarioDto(15L, 2L, "cliente@example.com", true, true));
        when(credencialRepository.existsByCorreo("cliente@example.com")).thenReturn(false);
        when(credencialRepository.existsByUsuarioId(15L)).thenReturn(false);
        when(cifradorContrasenas.encode(any(String.class))).thenReturn("hash-temporal");

        authService.crearCredencialTemporal(new com.induztek.auth.dto.DatosCredencial(
                15L, "cliente@example.com", null));

        ArgumentCaptor<Credencial> credencial = ArgumentCaptor.forClass(Credencial.class);
        verify(credencialRepository).save(credencial.capture());
        ArgumentCaptor<String> claveTemporal = ArgumentCaptor.forClass(String.class);
        verify(cifradorContrasenas).encode(claveTemporal.capture());
        verify(correoService).enviarContrasenaTemporal("cliente@example.com", claveTemporal.getValue());
        assertTrue(claveTemporal.getValue().startsWith("Indz"));
        assertEquals(13, claveTemporal.getValue().length());
        assertTrue(credencial.getValue().isPrimerIngreso());
    }

    @Test
    void configurarActualizaContrasenaCompletaPrimerIngresoYDevuelveToken() {
        Credencial credencial = Credencial.builder()
                .usuarioId(15L)
                .correo("cliente@example.com")
                .contrasena("hash-anterior")
                .primerIngreso(true)
                .build();
        when(credencialRepository.findByCorreo("cliente@example.com")).thenReturn(Optional.of(credencial));
        when(cifradorContrasenas.matches("clave-anterior", "hash-anterior")).thenReturn(true);
        when(cifradorContrasenas.encode("clave-nueva")).thenReturn("hash-nuevo");
        when(jwtService.crearToken(15L, 2L, false)).thenReturn("jwt-nuevo");

        var respuesta = authService.configurar(
                new com.induztek.auth.dto.DatosCambioContrasena(
                        " CLIENTE@example.com ", "clave-anterior", "clave-nueva"),
                15L,
                2L
        );

        assertEquals("jwt-nuevo", respuesta.token());
        assertEquals("hash-nuevo", credencial.getContrasena());
        assertEquals(false, credencial.isPrimerIngreso());
        verify(usuarioClient).completarPrimerIngreso(15L);
    }

    @Test
    void olvideInvalidaCodigosPreviosYEnviaNuevoCodigo() {
        Credencial credencial = Credencial.builder()
                .usuarioId(15L)
                .correo("cliente@example.com")
                .contrasena("hash")
                .build();
        TokenRestablecimiento anterior = TokenRestablecimiento.builder()
                .usuarioId(15L)
                .codigo("codigo-hash")
                .venceEn(LocalDateTime.now().plusMinutes(5))
                .usado(false)
                .build();
        when(credencialRepository.findByCorreo("cliente@example.com")).thenReturn(Optional.of(credencial));
        when(tokenRepository.findByUsuarioIdAndUsadoFalse(15L)).thenReturn(List.of(anterior));
        when(cifradorContrasenas.encode(any(String.class))).thenReturn("nuevo-hash");

        authService.olvide(new com.induztek.auth.dto.DatosOlvide(" CLIENTE@example.com "));

        assertTrue(anterior.isUsado());
        ArgumentCaptor<TokenRestablecimiento> nuevoToken = ArgumentCaptor.forClass(TokenRestablecimiento.class);
        verify(tokenRepository, org.mockito.Mockito.times(2)).save(nuevoToken.capture());
        TokenRestablecimiento creado = nuevoToken.getAllValues().get(1);
        assertTrue(creado.getVenceEn().isAfter(LocalDateTime.now()));
        verify(correoService).enviarCodigoRestablecimiento(
                org.mockito.ArgumentMatchers.eq("cliente@example.com"),
                org.mockito.ArgumentMatchers.anyString()
        );
    }

    @Test
    void restablecerConsumeCodigoYCompletaPrimerIngreso() {
        Credencial credencial = Credencial.builder()
                .usuarioId(15L)
                .correo("cliente@example.com")
                .contrasena("hash-antiguo")
                .primerIngreso(true)
                .build();
        TokenRestablecimiento token = TokenRestablecimiento.builder()
                .usuarioId(15L)
                .codigo("codigo-hash")
                .venceEn(LocalDateTime.now().plusMinutes(5))
                .usado(false)
                .build();
        when(credencialRepository.findByCorreo("cliente@example.com")).thenReturn(Optional.of(credencial));
        when(tokenRepository.findByUsuarioIdAndUsadoFalse(15L)).thenReturn(List.of(token));
        when(cifradorContrasenas.matches("123456", "codigo-hash")).thenReturn(true);
        when(cifradorContrasenas.encode("clave-nueva")).thenReturn("hash-nuevo");

        authService.restablecer(new com.induztek.auth.dto.DatosRestablecer(
                "cliente@example.com", "123456", "clave-nueva"));

        assertTrue(token.isUsado());
        assertEquals("hash-nuevo", credencial.getContrasena());
        assertEquals(false, credencial.isPrimerIngreso());
        verify(usuarioClient).completarPrimerIngreso(15L);
    }
}
