package com.induztek.usuarios.client;

import com.induztek.usuarios.config.ServiceJwtProvider;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AuthClientTests {

    private static final String SECRET = "usuarios-test-secret-key-that-is-at-least-32-bytes";

    @Test
    void creaYEliminaCredencialesConAutenticacionDeServicio() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        List<String> solicitudes = new ArrayList<>();
        AtomicReference<String> cuerpo = new AtomicReference<>();
        AtomicReference<String> autorizacion = new AtomicReference<>();
        server.createContext("/api/auth/credenciales", exchange -> {
            solicitudes.add(exchange.getRequestMethod() + " " + exchange.getRequestURI());
            autorizacion.set(exchange.getRequestHeaders().getFirst("Authorization"));
            if ("POST".equals(exchange.getRequestMethod())) {
                cuerpo.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            }
            responder(exchange, 204, "");
        });
        server.start();

        try {
            AuthClient client = crearClient(server.getAddress().getPort());

            client.crearCredencialTemporal(42L, "usuario@example.com");
            client.eliminarCredencial(42L);

            assertEquals(List.of(
                    "POST /api/auth/credenciales/alta",
                    "DELETE /api/auth/credenciales/usuario/42"), solicitudes);
            assertTrue(cuerpo.get().contains("\"usuarioId\":42"));
            assertTrue(cuerpo.get().contains("\"correo\":\"usuario@example.com\""));
            assertTrue(autorizacion.get().startsWith("Bearer "));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void traduceErroresDeConexionDeAmbasOperaciones() {
        AuthClient client = crearClient(1);

        assertThrows(ResponseStatusException.class,
                () -> client.crearCredencialTemporal(42L, "usuario@example.com"));
        assertThrows(ResponseStatusException.class, () -> client.eliminarCredencial(42L));
    }

    private AuthClient crearClient(int port) {
        return new AuthClient("http://localhost:" + port, new ServiceJwtProvider(SECRET, "usuarios"));
    }

    private static void responder(HttpExchange exchange, int status, String body) throws IOException {
        byte[] response = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, status == 204 ? -1 : response.length);
        if (response.length > 0) {
            exchange.getResponseBody().write(response);
        }
        exchange.close();
    }
}
