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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EquipoClientTests {

    private static final String SECRET = "protocolos-test-secret-key-that-is-at-least-32-bytes";
    private static final String EQUIPO = "{\"idEquipo\":7,\"codigo\":\"EQ-7\",\"tipo\":\"BOMBA\",\"instalacion\":\"Principal\"}";

    @Test
    void obtieneYListaEquiposYCompruebaLaRelacionConVisitas() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        AtomicReference<String> autorizacion = new AtomicReference<>();
        server.createContext("/", exchange -> {
            autorizacion.set(exchange.getRequestHeaders().getFirst("Authorization"));
            String path = exchange.getRequestURI().getPath();
            if (path.endsWith("/404")) {
                responder(exchange, 404, "");
            } else if (path.startsWith("/api/visitas/")) {
                responder(exchange, 200, "[{\"idEquipo\":7}]");
            } else if (path.contains("/cliente/") || path.contains("/tecnico/")) {
                responder(exchange, 200, "[" + EQUIPO + "]");
            } else {
                responder(exchange, 200, EQUIPO);
            }
        });
        server.start();

        try {
            EquipoClient client = crearClient(server.getAddress().getPort());

            assertEquals(7L, client.obtenerPorId(7L).getIdEquipo());
            assertNull(client.obtenerPorId(404L));
            assertEquals(1, client.listarPorCliente(3L).size());
            assertEquals(1, client.listarPorTecnico(4L).size());
            assertTrue(client.visitaContieneEquipo(9L, 7L));
            assertFalse(client.visitaContieneEquipo(9L, 8L));
            assertTrue(autorizacion.get().startsWith("Bearer "));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void traduceErroresDeConexionA503() {
        EquipoClient client = crearClient(1);

        assertThrows(ResponseStatusException.class, () -> client.obtenerPorId(7L));
        assertThrows(ResponseStatusException.class, () -> client.listarPorCliente(3L));
        assertThrows(ResponseStatusException.class, () -> client.listarPorTecnico(4L));
        assertThrows(ResponseStatusException.class, () -> client.visitaContieneEquipo(9L, 7L));
    }

    private EquipoClient crearClient(int port) {
        return new EquipoClient("http://localhost:" + port, new ServiceJwtProvider(SECRET, "protocolos"));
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
