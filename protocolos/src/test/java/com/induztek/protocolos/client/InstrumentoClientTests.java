package com.induztek.protocolos.client;

import com.induztek.protocolos.config.ServiceJwtProvider;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InstrumentoClientTests {

    private static final String SECRET = "protocolos-test-secret-key-that-is-at-least-32-bytes";

    @Test
    void validaInstrumentoActivoYVigenciaEnLaFechaIndicada() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        AtomicReference<String> vigenciaUrl = new AtomicReference<>();
        AtomicReference<String> autorizacion = new AtomicReference<>();
        server.createContext("/api/instrumentos", exchange -> {
            autorizacion.set(exchange.getRequestHeaders().getFirst("Authorization"));
            if (exchange.getRequestURI().getPath().endsWith("/vigencia")) {
                vigenciaUrl.set(exchange.getRequestURI().toString());
                responder(exchange, 200, "{\"vigente\":true}");
            } else {
                String body = exchange.getRequestURI().getPath().endsWith("/6")
                        ? "{\"activo\":false}"
                        : "{\"activo\":true}";
                responder(exchange, 200, body);
            }
        });
        server.start();

        try {
            InstrumentoClient client = crearClient(server.getAddress().getPort());
            LocalDate fecha = LocalDate.of(2026, 3, 5);

            client.validarVigencia(5L, fecha);

            assertTrue(vigenciaUrl.get().contains("fecha=2026-03-05"));
            assertTrue(autorizacion.get().startsWith("Bearer "));
            ResponseStatusException error = assertThrows(
                    ResponseStatusException.class,
                    () -> client.validarVigencia(6L, fecha)
            );
            assertEquals(409, error.getStatusCode().value());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void rechazaVigenciaFalsaYReportaServicioInalcanzable() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/api/instrumentos", exchange -> responder(
                exchange, 200,
                exchange.getRequestURI().getPath().endsWith("/vigencia")
                        ? "{\"vigente\":false}" : "{\"activo\":true}"));
        server.start();

        try {
            InstrumentoClient client = crearClient(server.getAddress().getPort());
            ResponseStatusException vencido = assertThrows(
                    ResponseStatusException.class,
                    () -> client.validarVigencia(7L, LocalDate.of(2026, 3, 5))
            );
            assertEquals(409, vencido.getStatusCode().value());
        } finally {
            server.stop(0);
        }

        ResponseStatusException unavailable = assertThrows(
                ResponseStatusException.class,
                () -> crearClient(1).validarVigencia(7L, LocalDate.of(2026, 3, 5))
        );
        assertEquals(503, unavailable.getStatusCode().value());
    }

    private InstrumentoClient crearClient(int port) {
        return new InstrumentoClient("http://localhost:" + port, new ServiceJwtProvider(SECRET, "protocolos"));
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
