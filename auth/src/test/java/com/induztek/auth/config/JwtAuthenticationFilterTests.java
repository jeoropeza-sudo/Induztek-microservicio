package com.induztek.auth.config;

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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class JwtAuthenticationFilterTests {

    private static final String SECRET = "auth-test-secret-key-that-is-at-least-32-bytes";

    private JwtAuthenticationFilter filter;
    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        filter = new JwtAuthenticationFilter(SECRET);
        signingKey = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void rechazaSolicitudesSinBearer() throws Exception {
        MockHttpServletRequest request = request("GET", "/api/auth/credenciales");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertEquals(401, response.getStatus());
        assertEquals("application/json;charset=UTF-8", response.getContentType());
        verifyNoInteractions(chain);
    }

    @Test
    void rechazaTokensInvalidos() throws Exception {
        MockHttpServletRequest request = request("GET", "/api/auth/credenciales");
        request.addHeader("Authorization", "Bearer no-es-un-jwt");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertEquals(401, response.getStatus());
        verifyNoInteractions(chain);
    }

    @Test
    void permiteTokenDeServicioValidoYAsignaRol() throws Exception {
        MockHttpServletRequest request = request("GET", "/api/auth/credenciales");
        request.addHeader("Authorization", "Bearer " + serviceToken("auth", "auth", 4));
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertEquals(200, response.getStatus());
        assertEquals(4L, request.getAttribute("actorRoleId"));
        verify(chain).doFilter(request, response);
    }

    @Test
    void rechazaTokenDeServicioQueNoEsEmisorValido() throws Exception {
        MockHttpServletRequest request = request("GET", "/api/auth/credenciales");
        request.addHeader("Authorization", "Bearer " + serviceToken("auth", "desconocido", 4));
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertEquals(401, response.getStatus());
        verifyNoInteractions(chain);
    }

    @Test
    void bloqueaPrimerIngresoFueraDeConfiguracionDeContrasena() throws Exception {
        MockHttpServletRequest request = request("GET", "/api/auth/credenciales");
        request.addHeader("Authorization", "Bearer " + userToken(2, true));
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertEquals(403, response.getStatus());
        verifyNoInteractions(chain);
    }

    @Test
    void permiteConfigurarContrasenaDurantePrimerIngreso() throws Exception {
        MockHttpServletRequest request = request("POST", "/api/auth/configurar");
        request.addHeader("Authorization", "Bearer " + userToken(2, true));
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertEquals(200, response.getStatus());
        assertEquals(42L, request.getAttribute("actorId"));
        assertEquals(2L, request.getAttribute("actorRoleId"));
        verify(chain).doFilter(request, response);
    }

    @Test
    void permiteRutasPublicasYDocumentacionSinToken() throws Exception {
        for (String path : new String[]{
                "/api/auth/login", "/api/auth/olvide", "/api/auth/restablecer",
                "/v3/api-docs", "/v3/api-docs/auth", "/swagger-ui", "/swagger-ui.html"
        }) {
            MockHttpServletRequest request = request("POST", path);
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            filter.doFilter(request, response, chain);

            assertEquals(200, response.getStatus());
            assertNull(request.getAttribute("actorId"));
            verify(chain).doFilter(request, response);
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
