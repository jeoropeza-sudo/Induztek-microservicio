package com.induztek.protocolos.config;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class JwtAuthenticationFilterTests {

    private static final String SECRET = "protocolos-test-secret-key-that-is-at-least-32-bytes";

    private JwtAuthenticationFilter filter;
    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        filter = new JwtAuthenticationFilter(SECRET);
        signingKey = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void omiteSwaggerYOpenApiYRechazaFaltaDeBearer() throws Exception {
        for (String path : new String[]{"/swagger-ui", "/swagger-ui.html", "/swagger-ui/index.html", "/v3/api-docs"}) {
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            filter.doFilter(request("GET", path), response, chain);

            assertEquals(200, response.getStatus());
            verify(chain).doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.same(response));
        }

        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);
        filter.doFilter(request("GET", "/api/protocolos"), response, chain);
        assertEquals(401, response.getStatus());
        verifyNoInteractions(chain);
    }

    @Test
    void aceptaJwtDeServicioYRechazaClaimsInvalidos() throws Exception {
        MockHttpServletRequest request = request("POST", "/api/protocolos");
        request.addHeader("Authorization", "Bearer " + serviceToken("protocolos", "protocolos", 4));
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertEquals(200, response.getStatus());
        assertEquals(4L, request.getAttribute("actorRoleId"));
        verify(chain).doFilter(request, response);

        for (String token : new String[]{
                serviceToken("auth", "otro-servicio", 4),
                serviceToken("auth", "auth", 3)
        }) {
            MockHttpServletRequest invalidRequest = request("POST", "/api/protocolos");
            invalidRequest.addHeader("Authorization", "Bearer " + token);
            MockHttpServletResponse invalidResponse = new MockHttpServletResponse();
            FilterChain invalidChain = mock(FilterChain.class);

            filter.doFilter(invalidRequest, invalidResponse, invalidChain);

            assertEquals(401, invalidResponse.getStatus());
            verifyNoInteractions(invalidChain);
        }
    }

    @Test
    void autorizaOperacionesSegunElRolYElMetodo() throws Exception {
        assertUserAllowed("GET", 2, 200);
        assertUserAllowed("POST", 2, 403);
        assertUserAllowed("POST", 1, 200);
        assertUserAllowed("PATCH", 1, 200);
        assertUserAllowed("GET", 1, 403);
        assertUserAllowed("DELETE", 3, 200);
        assertUserAllowed("DELETE", 4, 200);
        assertUserAllowed("GET", 5, 403);
    }

    @Test
    void bloqueaUsuariosQueAunDebenCambiarContrasena() throws Exception {
        MockHttpServletRequest request = request("GET", "/api/protocolos");
        request.addHeader("Authorization", "Bearer " + userToken(2, true));
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertEquals(403, response.getStatus());
        verifyNoInteractions(chain);
    }

    private void assertUserAllowed(String method, int role, int expectedStatus) throws Exception {
        MockHttpServletRequest request = request(method, "/api/protocolos");
        request.addHeader("Authorization", "Bearer " + userToken(role, false));
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertEquals(expectedStatus, response.getStatus());
        if (expectedStatus == 200) {
            assertEquals(42L, request.getAttribute("actorId"));
            verify(chain).doFilter(request, response);
        } else {
            verifyNoInteractions(chain);
        }
    }

    private MockHttpServletRequest request(String method, String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setServletPath(path);
        return request;
    }

    private String serviceToken(String issuer, String service, int role) {
        return Jwts.builder()
                .issuer(issuer)
                .claim("service", service)
                .claim("rol", role)
                .signWith(signingKey)
                .compact();
    }

    private String userToken(int role, boolean firstLogin) {
        return Jwts.builder()
                .subject("42")
                .claim("rol", role)
                .claim("primerIngreso", firstLogin)
                .signWith(signingKey)
                .compact();
    }
}
