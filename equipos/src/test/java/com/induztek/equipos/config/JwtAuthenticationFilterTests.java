package com.induztek.equipos.config;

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

    private static final String SECRET = "equipos-test-secret-key-that-is-at-least-32-bytes";

    private JwtAuthenticationFilter filter;
    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        filter = new JwtAuthenticationFilter(SECRET);
        signingKey = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void omiteSwaggerYOpenApiYRechazaSolicitudesSinBearer() throws Exception {
        for (String path : new String[]{"/swagger-ui", "/swagger-ui.html", "/swagger-ui/index.html", "/v3/api-docs"}) {
            MockHttpServletRequest request = request("GET", path);
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            filter.doFilter(request, response, chain);

            assertEquals(200, response.getStatus());
            verify(chain).doFilter(request, response);
        }

        assertRejected("GET", "/api/equipos", null, 401);
        assertRejected("GET", "/api/equipos", "Bearer invalid", 401);
    }

    @Test
    void aceptaJwtDeServicioYRechazaClaimsDeServicioInvalidos() throws Exception {
        MockHttpServletRequest request = request("POST", "/api/equipos");
        request.addHeader("Authorization", "Bearer " + serviceToken("equipos", "equipos", 4));
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertEquals(200, response.getStatus());
        assertEquals(4L, request.getAttribute("actorRoleId"));
        verify(chain).doFilter(request, response);

        assertRejected("GET", "/api/equipos", serviceToken("auth", "otro", 4), 401);
        assertRejected("GET", "/api/equipos", serviceToken("auth", "auth", 3), 401);
    }

    @Test
    void validaClaimsDeUsuarioYBloqueaPrimerIngreso() throws Exception {
        assertRejected("GET", "/api/equipos", token(null, null, false), 401);
        assertRejected("GET", "/api/equipos", token("42", null, false), 401);
        assertRejected("GET", "/api/equipos", token("42", 2, true), 403);
    }

    @Test
    void permiteMetodosPorRolYDeleteDeEquipoEnVisita() throws Exception {
        assertUserAllowed("GET", "/api/equipos", 2, 200);
        assertUserAllowed("POST", "/api/equipos", 2, 403);
        assertUserAllowed("GET", "/api/visitas", 1, 200);
        assertUserAllowed("HEAD", "/api/visitas/1", 1, 200);
        assertUserAllowed("POST", "/api/visitas", 1, 200);
        assertUserAllowed("DELETE", "/api/visitas/1", 1, 403);
        assertUserAllowed("DELETE", "/api/visitas/1/equipos/2", 1, 200);
        assertUserAllowed("POST", "/api/equipos", 1, 403);
        assertUserAllowed("DELETE", "/api/equipos/1", 3, 200);
        assertUserAllowed("DELETE", "/api/equipos/1", 4, 200);
        assertUserAllowed("GET", "/api/equipos", 5, 403);
    }

    private void assertUserAllowed(String method, String path, int role, int status) throws Exception {
        assertRejected(method, path, token("42", role, false), status);
    }

    private void assertRejected(String method, String path, String token, int status) throws Exception {
        MockHttpServletRequest request = request(method, path);
        if (token != null) {
            request.addHeader("Authorization", token.startsWith("Bearer ") ? token : "Bearer " + token);
        }
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertEquals(status, response.getStatus());
        if (status == 200) {
            verify(chain).doFilter(request, response);
            if (request.getAttribute("actorId") != null) {
                assertEquals(42L, request.getAttribute("actorId"));
            }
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
        return Jwts.builder().issuer(issuer).claim("service", service).claim("rol", role)
                .signWith(signingKey).compact();
    }

    private String token(String subject, Integer role, boolean firstLogin) {
        var builder = Jwts.builder().claim("primerIngreso", firstLogin);
        if (subject != null) {
            builder.subject(subject);
        }
        if (role != null) {
            builder.claim("rol", role);
        }
        return builder.signWith(signingKey).compact();
    }
}
