package com.induztek.gateway.config;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtAuthenticationFilterTests {

    private static final String SECRET = "jwt-test-secret-key-that-is-at-least-32-bytes";
    private final JwtAuthenticationFilter filter =
            new JwtAuthenticationFilter(SECRET);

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

    @Test
    void allowsOnlyOwnProfileReadDuringFirstLogin() {
        assertFirstLoginRequest(HttpMethod.GET, "/api/usuarios/42", HttpStatus.OK);
        assertFirstLoginRequest(HttpMethod.GET, "/api/usuarios/43", HttpStatus.FORBIDDEN);
        assertFirstLoginRequest(HttpMethod.GET, "/api/empresas", HttpStatus.FORBIDDEN);
        assertFirstLoginRequest(HttpMethod.PATCH, "/api/usuarios/42/perfil", HttpStatus.FORBIDDEN);
    }

    private void assertFirstLoginRequest(HttpMethod method, String path, HttpStatus expectedStatus) {
        AtomicBoolean continued = new AtomicBoolean();
        GatewayFilterChain chain = exchange -> {
            continued.set(true);
            return Mono.empty();
        };
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.method(method, path)
                        .header("Authorization", "Bearer " + firstLoginToken(42L, 2L))
                        .build()
        );

        filter.filter(exchange, chain).block();

        assertEquals(expectedStatus == HttpStatus.OK ? null : expectedStatus,
                exchange.getResponse().getStatusCode());
        assertEquals(expectedStatus == HttpStatus.OK, continued.get());
    }

    private String firstLoginToken(Long userId, Long roleId) {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .subject(userId.toString())
                .claim("rol", roleId)
                .claim("primerIngreso", true)
                .signWith(key)
                .compact();
    }
}
