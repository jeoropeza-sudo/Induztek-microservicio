package com.induztek.equipos.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ActorContextTests {

    private final ActorContext actorContext = new ActorContext();

    @AfterEach
    void clearRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void devuelveValoresNulosSinSolicitudHttp() {
        assertNull(actorContext.usuarioId());
        assertNull(actorContext.rolId());
        assertFalse(actorContext.esAdministrador());
    }

    @Test
    void leeElActorDesdeLaSolicitudActual() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute("actorId", 42L);
        request.setAttribute("actorRoleId", 3L);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        assertEquals(42L, actorContext.usuarioId());
        assertEquals(3L, actorContext.rolId());
        assertTrue(actorContext.esAdministrador());
    }
}
