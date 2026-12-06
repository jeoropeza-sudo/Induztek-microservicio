package com.induztek.instrumentos.config;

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

    private static final String SECRET = "instrumentos-test-secret-key-that-is-at-least-32-bytes";

    private JwtAuthenticationFilter filter;
    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        filter = new JwtAuthenticationFilter(SECRET);
        signingKey = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void rechazaSolicitudesSinToken() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request("GET", "/api/instrumentos"), response, chain);

        assertEquals(401, response.getStatus());
        verifyNoInteractions(chain);
    }

    @Test
    void permiteSolicitudesConTokenDeServicioValido() throws Exception {
        MockHttpServletRequest request = request("POST", "/api/instrumentos");
        request.addHeader("Authorization", "Bearer " + serviceToken("instrumentos", "instrumentos", 4));
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertEquals(200, response.getStatus());
        assertEquals(4L, request.getAttribute("actorRoleId"));
        verify(chain).doFilter(request, response);
    }

    @Test
    void rechazaTokensDeServicioConRolOEmisorIncorrecto() throws Exception {
        for (String token : new String[]{
                serviceToken("auth", "auth", 3),
                serviceToken("auth", "instrumentos", 4)
        }) {
            MockHttpServletRequest request = request("GET", "/api/instrumentos");
            request.addHeader("Authorization", "Bearer " + token);
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            filter.doFilter(request, response, chain);

            assertEquals(401, response.getStatus());
            verifyNoInteractions(chain);
        }
    }

    @Test
    void permiteLecturaDeClientePeroRechazaEscritura() throws Exception {
        MockHttpServletRequest lectura = request("GET", "/api/instrumentos");
        lectura.addHeader("Authorization", "Bearer " + userToken(2, false));
        MockHttpServletResponse lecturaResponse = new MockHttpServletResponse();
        FilterChain lecturaChain = mock(FilterChain.class);

        filter.doFilter(lectura, lecturaResponse, lecturaChain);

        assertEquals(200, lecturaResponse.getStatus());
        assertEquals(42L, lectura.getAttribute("actorId"));
        verify(lecturaChain).doFilter(lectura, lecturaResponse);

        MockHttpServletRequest escritura = request("POST", "/api/instrumentos");
        escritura.addHeader("Authorization", "Bearer " + userToken(2, false));
        MockHttpServletResponse escrituraResponse = new MockHttpServletResponse();
        FilterChain escrituraChain = mock(FilterChain.class);

        filter.doFilter(escritura, escrituraResponse, escrituraChain);

        assertEquals(403, escrituraResponse.getStatus());
        verifyNoInteractions(escrituraChain);
    }

    @Test
    void bloqueaElPrimerIngresoYPermiteRolesAdministrativos() throws Exception {
        MockHttpServletRequest primerIngreso = request("GET", "/api/instrumentos");
        primerIngreso.addHeader("Authorization", "Bearer " + userToken(3, true));
        MockHttpServletResponse primerIngresoResponse = new MockHttpServletResponse();
        FilterChain primerIngresoChain = mock(FilterChain.class);

        filter.doFilter(primerIngreso, primerIngresoResponse, primerIngresoChain);

        assertEquals(403, primerIngresoResponse.getStatus());
        verifyNoInteractions(primerIngresoChain);

        MockHttpServletRequest administrador = request("DELETE", "/api/instrumentos/7");
        administrador.addHeader("Authorization", "Bearer " + userToken(3, false));
        MockHttpServletResponse administradorResponse = new MockHttpServletResponse();
        FilterChain administradorChain = mock(FilterChain.class);

        filter.doFilter(administrador, administradorResponse, administradorChain);

        assertEquals(200, administradorResponse.getStatus());
        verify(administradorChain).doFilter(administrador, administradorResponse);
    }

    @Test
    void omiteSwaggerUiYOpenApi() throws Exception {
        for (String path : new String[]{"/swagger-ui", "/swagger-ui.html", "/swagger-ui/index.html", "/v3/api-docs"}) {
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            filter.doFilter(request("GET", path), response, chain);

            assertEquals(200, response.getStatus());
            verify(chain).doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.same(response));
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
