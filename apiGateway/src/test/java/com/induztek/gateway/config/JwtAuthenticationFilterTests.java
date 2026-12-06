package com.induztek.gateway.config;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtAuthenticationFilterTests {

    private final JwtAuthenticationFilter filter =
            new JwtAuthenticationFilter("jwt-test-secret-key-that-is-at-least-32-bytes");

    @Test
    void allowsSwaggerRedirectAndOpenApiEndpointsWithoutToken() {
        for (String path : List.of(
                "/swagger-ui",
                "/swagger-ui.html",
                "/swagger-ui/index.html",
                "/v3/api-docs",
                "/v3/api-docs/usuarios"
        )) {
            AtomicBoolean continued = new AtomicBoolean();
            GatewayFilterChain chain = exchange -> {
                continued.set(true);
                return Mono.empty();
            };
            MockServerWebExchange exchange = MockServerWebExchange.from(
                    MockServerHttpRequest.get(path).build()
            );

            filter.filter(exchange, chain).block();

            assertTrue(continued.get(), path);
        }
    }

    @Test
    void stillRejectsProtectedRoutesWithoutToken() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/usuarios").build()
        );
        GatewayFilterChain chain = ignored -> Mono.empty();

        filter.filter(exchange, chain).block();

        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
    }
}
