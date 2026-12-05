package com.induztek.empresas.client;

import com.induztek.empresas.config.ServiceJwtProvider;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UsuarioClientTests {

    private static final String SECRET = "empresas-test-secret-key-that-is-at-least-32-bytes";

    @Test
    void obtieneUsuarioYEnvíaTokenDeServicio() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        AtomicReference<String> autorizacion = new AtomicReference<>();
        server.createContext("/api/usuarios/42", exchange -> {
            autorizacion.set(exchange.getRequestHeaders().getFirst("Authorization"));
            responder(exchange, 200, "{\"id\":42,\"empresaId\":7,\"activo\":true}");
        });
        server.start();

        try {
            UsuarioClient client = crearClient(server.getAddress().getPort());

            UsuarioClient.UsuarioReferencia usuario = client.obtener(42L);

            assertEquals(42L, usuario.id());
            assertEquals(7L, usuario.empresaId());
            assertTrue(usuario.activo());
            assertTrue(autorizacion.get().startsWith("Bearer "));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void devuelveNullCuandoElUsuarioNoExiste() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/api/usuarios/404", exchange -> responder(exchange, 404, ""));
        server.start();

        try {
            assertNull(crearClient(server.getAddress().getPort()).obtener(404L));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void traduceLaFaltaDeConexionAErrorDeServicioNoDisponible() {
        UsuarioClient client = new UsuarioClient("http://localhost:1", new ServiceJwtProvider(SECRET, "empresas"));

        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> client.obtener(42L));

        assertEquals(503, error.getStatusCode().value());
    }

    private UsuarioClient crearClient(int port) {
        return new UsuarioClient("http://localhost:" + port, new ServiceJwtProvider(SECRET, "empresas"));
    }

    private static void responder(HttpExchange exchange, int status, String body) throws IOException {
        byte[] response = body.getBytes(StandardCharsets.UTF_8);
        if (response.length > 0) {
            exchange.getResponseHeaders().set("Content-Type", "application/json");
        }
        exchange.sendResponseHeaders(status, response.length);
        if (response.length > 0) {
            exchange.getResponseBody().write(response);
        }
        exchange.close();
    }
}
