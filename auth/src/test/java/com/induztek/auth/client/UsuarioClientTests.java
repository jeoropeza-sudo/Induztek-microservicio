package com.induztek.auth.client;

import com.induztek.auth.config.ServiceJwtProvider;
import com.induztek.auth.dto.UsuarioDto;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UsuarioClientTests {

    private HttpServer server;
    private UsuarioClient usuarioClient;

    @BeforeEach
    void iniciarServidor() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.start();
        ServiceJwtProvider jwtProvider = new ServiceJwtProvider(
                "auth-test-secret-key-that-is-at-least-32-bytes",
                "auth"
        );
        usuarioClient = new UsuarioClient(
                "http://localhost:" + server.getAddress().getPort(),
                jwtProvider
        );
    }

    @AfterEach
    void detenerServidor() {
        server.stop(0);
    }

    @Test
    void obtenerDevuelveUsuarioYEnvíaTokenDeServicio() {
        AtomicReference<String> autorizacion = new AtomicReference<>();
        server.createContext("/api/usuarios/42", exchange -> {
            autorizacion.set(exchange.getRequestHeaders().getFirst("Authorization"));
            responder(exchange, 200,
                    "{\"id\":42,\"rolId\":2,\"correo\":\"cliente@example.com\",\"activo\":true,\"debeCambiarClave\":false}");
        });

        UsuarioDto usuario = usuarioClient.obtener(42L);

        assertEquals(42L, usuario.id());
        assertEquals("cliente@example.com", usuario.correo());
        assertTrue(usuario.activo());
        assertFalse(usuario.debeCambiarClave());
        assertTrue(autorizacion.get().startsWith("Bearer "));
    }

    @Test
    void obtenerRetornaNullCuandoElUsuarioNoExiste() {
        server.createContext("/api/usuarios/404", exchange -> responder(exchange, 404, ""));

        assertNull(usuarioClient.obtener(404L));
    }

    @Test
    void obtenerTraduceLaFaltaDeConexionAServicioNoDisponible() {
        server.stop(0);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> usuarioClient.obtener(42L)
        );

        assertEquals(503, error.getStatusCode().value());
    }

    @Test
    void completarPrimerIngresoEnvíaPatch() {
        AtomicReference<String> metodo = new AtomicReference<>();
        server.createContext("/api/usuarios/42/primer-ingreso", exchange -> {
            metodo.set(exchange.getRequestMethod());
            responder(exchange, 204, "");
        });

        usuarioClient.completarPrimerIngreso(42L);

        assertEquals("PATCH", metodo.get());
    }

    @Test
    void completarPrimerIngresoPropagaNoEncontrado() {
        server.createContext("/api/usuarios/404/primer-ingreso", exchange -> responder(exchange, 404, ""));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> usuarioClient.completarPrimerIngreso(404L)
        );

        assertEquals(404, error.getStatusCode().value());
    }

    private void responder(com.sun.net.httpserver.HttpExchange exchange, int status, String body)
            throws IOException {
        byte[] respuesta = body.getBytes(StandardCharsets.UTF_8);
        if (respuesta.length > 0) {
            exchange.getResponseHeaders().set("Content-Type", "application/json");
        }
        exchange.sendResponseHeaders(status, respuesta.length);
        if (respuesta.length > 0) {
            exchange.getResponseBody().write(respuesta);
        }
        exchange.close();
    }
}
