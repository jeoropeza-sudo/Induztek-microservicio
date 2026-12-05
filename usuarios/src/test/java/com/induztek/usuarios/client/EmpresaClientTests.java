package com.induztek.usuarios.client;

import com.induztek.usuarios.config.ServiceJwtProvider;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmpresaClientTests {

    private static final String SECRET = "usuarios-test-secret-key-that-is-at-least-32-bytes";

    @Test
    void listaYConsultaEmpresasYManeja404() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        AtomicReference<String> autorizacion = new AtomicReference<>();
        server.createContext("/api/empresas", exchange -> {
            autorizacion.set(exchange.getRequestHeaders().getFirst("Authorization"));
            if (exchange.getRequestURI().getPath().endsWith("/404")) {
                responder(exchange, 404, "");
            } else if (exchange.getRequestURI().getPath().endsWith("/7")) {
                responder(exchange, 200, "{\"id\":7,\"nombre\":\"Empresa cliente\"}");
            } else {
                responder(exchange, 200, "[{\"id\":7,\"nombre\":\"Empresa cliente\"}]");
            }
        });
        server.start();

        try {
            EmpresaClient client = crearClient(server.getAddress().getPort());

            List<com.induztek.usuarios.dto.EmpresaDto> empresas = client.listar();
            var empresa = client.obtener(7L);

            assertEquals(1, empresas.size());
            assertEquals("Empresa cliente", empresas.get(0).nombre());
            assertEquals(7L, empresa.id());
            assertNull(client.obtener(404L));
            assertTrue(autorizacion.get().startsWith("Bearer "));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void traduceErroresDeConexionAlServicioNoDisponible() {
        EmpresaClient client = crearClient(1);

        assertThrows(ResponseStatusException.class, client::listar);
        assertThrows(ResponseStatusException.class, () -> client.obtener(7L));
    }

    private EmpresaClient crearClient(int port) {
        return new EmpresaClient("http://localhost:" + port, new ServiceJwtProvider(SECRET, "usuarios"));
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
