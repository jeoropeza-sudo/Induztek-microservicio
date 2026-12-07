package com.induztek.usuarios.config;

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

    private static final String SECRET = "usuarios-test-secret-key-that-is-at-least-32-bytes";

    private JwtAuthenticationFilter filter;
    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        filter = new JwtAuthenticationFilter(SECRET);
        signingKey = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void permiteRutasPublicasYDocumentacionSinToken() throws Exception {
        for (String path : new String[]{
                "/api/auth/login", "/api/auth/olvide", "/v3/api-docs", "/swagger-ui", "/swagger-ui.html"
        }) {
            MockHttpServletRequest request = request("GET", path);
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            filter.doFilter(request, response, chain);

            assertEquals(200, response.getStatus());
            verify(chain).doFilter(request, response);
        }
    }

    @Test
    void rechazaSolicitudesSinBearerOTokenValido() throws Exception {
        for (String token : new String[]{null, "Bearer invalido"}) {
            MockHttpServletRequest request = request("GET", "/api/usuarios");
            if (token != null) {
                request.addHeader("Authorization", token);
            }
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            filter.doFilter(request, response, chain);

            assertEquals(401, response.getStatus());
            verifyNoInteractions(chain);
        }
    }

    @Test
    void aceptaJwtDeServicioYRechazaEmisorORolIncorrecto() throws Exception {
        MockHttpServletRequest request = request("POST", "/api/usuarios");
        request.addHeader("Authorization", "Bearer " + serviceToken("auth", "auth", 4));
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertEquals(200, response.getStatus());
        assertEquals(4L, request.getAttribute("actorRoleId"));
        verify(chain).doFilter(request, response);

        for (String token : new String[]{
                serviceToken("auth", "auth", 3),
                serviceToken("auth", "desconocido", 4)
        }) {
            MockHttpServletResponse rejectedResponse = new MockHttpServletResponse();
            FilterChain rejectedChain = mock(FilterChain.class);
            MockHttpServletRequest rejectedRequest = request("POST", "/api/usuarios");
            rejectedRequest.addHeader("Authorization", "Bearer " + token);

            filter.doFilter(rejectedRequest, rejectedResponse, rejectedChain);

            assertEquals(401, rejectedResponse.getStatus());
            verifyNoInteractions(rejectedChain);
        }
    }

    @Test
    void restringeCompletarPrimerIngresoAlServicioAuth() throws Exception {
        MockHttpServletRequest fromUser = request("PATCH", "/api/usuarios/42/primer-ingreso");
        fromUser.addHeader("Authorization", "Bearer " + userToken(4, false));
        MockHttpServletResponse userResponse = new MockHttpServletResponse();
        FilterChain userChain = mock(FilterChain.class);

        filter.doFilter(fromUser, userResponse, userChain);

        assertEquals(403, userResponse.getStatus());
        verifyNoInteractions(userChain);

        MockHttpServletRequest fromOtherService = request("PATCH", "/api/usuarios/42/primer-ingreso");
        fromOtherService.addHeader("Authorization", "Bearer " + serviceToken("equipos", "equipos", 4));
        MockHttpServletResponse serviceResponse = new MockHttpServletResponse();
        FilterChain serviceChain = mock(FilterChain.class);

        filter.doFilter(fromOtherService, serviceResponse, serviceChain);

        assertEquals(403, serviceResponse.getStatus());
        verifyNoInteractions(serviceChain);
    }

    @Test
    void autorizaPrimerIngresoSoloConJwtDeAuth() throws Exception {
        MockHttpServletRequest request = request("PATCH", "/api/usuarios/42/primer-ingreso");
        request.addHeader("Authorization", "Bearer " + serviceToken("auth", "auth", 4));
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertEquals(200, response.getStatus());
        verify(chain).doFilter(request, response);
    }

    @Test
    void bloqueaPrimerIngresoDelUsuarioFueraDeConfiguracion() throws Exception {
        MockHttpServletRequest request = request("GET", "/api/usuarios");
        request.addHeader("Authorization", "Bearer " + userToken(2, true));
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertEquals(403, response.getStatus());
        verifyNoInteractions(chain);
    }

    @Test
    void permiteSoloConsultarElPerfilPropioDurantePrimerIngreso() throws Exception {
        assertFirstLoginRequest("GET", "/api/usuarios/42", 2, 200);
        assertFirstLoginRequest("GET", "/api/usuarios/43", 2, 403);
        assertFirstLoginRequest("GET", "/api/usuarios", 2, 403);
        assertFirstLoginRequest("PATCH", "/api/usuarios/42/perfil", 2, 403);
    }

    @Test
    void limitaEscriturasPorRolYPermiteLecturasDeCliente() throws Exception {
        assertUserAllowed("GET", "/api/usuarios", 2, 200);
        assertUserAllowed("POST", "/api/usuarios", 2, 403);
        assertUserAllowed("POST", "/api/empresas", 1, 403);
        assertUserAllowed("POST", "/api/protocolos", 1, 200);
        assertUserAllowed("DELETE", "/api/usuarios/42", 3, 200);
        assertUserAllowed("DELETE", "/api/usuarios/42", 4, 200);
        assertUserAllowed("GET", "/api/usuarios", 5, 403);
    }

    private void assertUserAllowed(String method, String path, int role, int expectedStatus) throws Exception {
        MockHttpServletRequest request = request(method, path);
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

    private void assertFirstLoginRequest(String method, String path, int role, int expectedStatus) throws Exception {
        MockHttpServletRequest request = request(method, path);
        request.addHeader("Authorization", "Bearer " + userToken(role, true));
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
