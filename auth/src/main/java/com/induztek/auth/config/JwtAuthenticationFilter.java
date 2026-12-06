package com.induztek.auth.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final List<String> PUBLIC_ENDPOINTS = List.of(
            "/api/auth/login",
            "/api/auth/olvide",
            "/api/auth/restablecer"
    );

    private final SecretKey secretKey;
    private static final List<String> SERVICE_NAMES = List.of(
            "auth", "usuarios", "empresas", "equipos", "instrumentos", "protocolos"
    );

    public JwtAuthenticationFilter(
            @Value("${jwt.secreto}") String secret
    ) {
        secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return path.equals("/swagger-ui") || path.startsWith("/swagger-ui/")
                || path.equals("/swagger-ui.html")
                || path.equals("/v3/api-docs") || path.startsWith("/v3/api-docs/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getServletPath();
        if (PUBLIC_ENDPOINTS.contains(path)) {
            chain.doFilter(request, response);
            return;
        }

        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            responder(response, HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        try {
            Claims claims = Jwts.parser().verifyWith(secretKey).build()
                    .parseSignedClaims(header.substring(7).trim()).getPayload();
            String serviceName = claims.get("service", String.class);
            Number roleClaim = claims.get("rol", Number.class);
            if (serviceName != null) {
                if (!SERVICE_NAMES.contains(serviceName)
                        || !serviceName.equals(claims.getIssuer())
                        || roleClaim == null
                        || roleClaim.longValue() != 4L) {
                    responder(response, HttpServletResponse.SC_UNAUTHORIZED);
                    return;
                }
                request.setAttribute("actorRoleId", 4L);
                chain.doFilter(request, response);
                return;
            }

            String subject = claims.getSubject();
            if (subject == null || roleClaim == null) {
                responder(response, HttpServletResponse.SC_UNAUTHORIZED);
                return;
            }
            Long roleId = roleClaim.longValue();
            if (Boolean.TRUE.equals(claims.get("primerIngreso", Boolean.class))
                    && !("/api/auth/configurar".equals(path) && HttpMethod.POST.matches(request.getMethod()))) {
                responder(response, HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            boolean cambiarContrasena = "/api/auth/configurar".equals(path)
                    && HttpMethod.POST.matches(request.getMethod())
                    && List.of(1L, 2L, 3L, 4L).contains(roleId);
            if (!cambiarContrasena && !Long.valueOf(3L).equals(roleId) && !Long.valueOf(4L).equals(roleId)) {
                responder(response, HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            request.setAttribute("actorId", Long.valueOf(subject));
            request.setAttribute("actorRoleId", roleId);
            chain.doFilter(request, response);
        } catch (io.jsonwebtoken.JwtException | IllegalArgumentException e) {
            responder(response, HttpServletResponse.SC_UNAUTHORIZED);
        }
    }

    private void responder(HttpServletResponse response, int status) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"error\":\"Acceso no autorizado\",\"status\":" + status + "}");
    }
}
