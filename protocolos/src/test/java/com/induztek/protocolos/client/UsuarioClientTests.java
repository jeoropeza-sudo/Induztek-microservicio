package com.induztek.protocolos.client;

import com.induztek.protocolos.config.ServiceJwtProvider;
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

    private static final String SECRET = "protocolos-test-secret-key-that-is-at-least-32-bytes";

    @Test
    void obtieneTecnicoYManejaUsuarioInexistente() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        AtomicReference<String> autorizacion = new AtomicReference<>();
        server.createContext("/api/usuarios", exchange -> {
            autorizacion.set(exchange.getRequestHeaders().getFirst("Authorization"));
            if (exchange.getRequestURI().getPath().endsWith("/404")) {
                responder(exchange, 404, "");
            } else {
                responder(exchange, 200, "{\"id\":7,\"nombre\":\"Técnico de prueba\"}");
            }
        });
        server.start();

        try {
            UsuarioClient client = crearClient(server.getAddress().getPort());

            assertEquals("Técnico de prueba", client.obtenerPorId(7L).getNombre());
            assertNull(client.obtenerPorId(404L));
            assertTrue(autorizacion.get().startsWith("Bearer "));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void convierteLaFaltaDeConexionEn503() {
        UsuarioClient client = crearClient(1);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> client.obtenerPorId(7L)
        );

        assertEquals(503, error.getStatusCode().value());
    }

    private UsuarioClient crearClient(int port) {
        return new UsuarioClient("http://localhost:" + port, new ServiceJwtProvider(SECRET, "protocolos"));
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
