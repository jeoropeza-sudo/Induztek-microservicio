package com.induztek.auth.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class CorreoServiceTests {

    private JavaMailSender mailSender;
    private CorreoService correoService;

    @BeforeEach
    void setUp() {
        mailSender = mock(JavaMailSender.class);
        correoService = new CorreoService(mailSender);
        ReflectionTestUtils.setField(correoService, "remitenteConfigurado", " ");
        ReflectionTestUtils.setField(correoService, "remitentePredeterminado", "no-reply@example.com");
    }

    @Test
    void enviaContrasenaTemporalDesdeElRemitentePredeterminado() {
        correoService.enviarContrasenaTemporal("usuario@example.com", "temporal-123");

        SimpleMailMessage mensaje = capturarMensaje();
        assertEquals("no-reply@example.com", mensaje.getFrom());
        assertEquals("usuario@example.com", mensaje.getTo()[0]);
        assertEquals("Acceso a Induztek", mensaje.getSubject());
        assertEquals("Tu cuenta fue creada. Tu contraseña temporal es: temporal-123\n"
                + "Debes cambiarla al iniciar sesión.", mensaje.getText());
    }

    @Test
    void enviaCodigoUsandoElRemitenteConfigurado() {
        ReflectionTestUtils.setField(correoService, "remitenteConfigurado", "smtp@example.com");

        correoService.enviarCodigoRestablecimiento("usuario@example.com", "654321");

        SimpleMailMessage mensaje = capturarMensaje();
        assertEquals("smtp@example.com", mensaje.getFrom());
        assertEquals("Recuperación de contraseña Induztek", mensaje.getSubject());
        assertEquals("Tu código para restablecer la contraseña es: 654321\n"
                + "El código vence en 15 minutos.", mensaje.getText());
    }

    @Test
    void fallaExplicitamenteCuandoNoHayRemitente() {
        ReflectionTestUtils.setField(correoService, "remitentePredeterminado", " ");

        assertThrows(IllegalStateException.class,
                () -> correoService.enviarCodigoRestablecimiento("usuario@example.com", "654321"));
    }

    private SimpleMailMessage capturarMensaje() {
        org.mockito.ArgumentCaptor<SimpleMailMessage> captor =
                org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        return captor.getValue();
    }
}
