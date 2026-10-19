package com.bibliotheque.bibesta.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests unitaires de la résolution d'IP cliente (P2.4.1). */
class ClientIpResolverTest {

    @Test
    @DisplayName("X-Forwarded-For : on retient la première IP (client d'origine)")
    void priorite_x_forwarded_for() {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        requete.addHeader("X-Forwarded-For", "203.0.113.7, 10.0.0.1, 10.0.0.2");
        requete.addHeader("X-Real-IP", "192.0.2.1");
        requete.setRemoteAddr("127.0.0.1");

        assertEquals("203.0.113.7", ClientIpResolver.resoudre(requete));
    }

    @Test
    @DisplayName("X-Real-IP utilisé en l'absence de X-Forwarded-For")
    void repli_x_real_ip() {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        requete.addHeader("X-Real-IP", "192.0.2.55");
        requete.setRemoteAddr("127.0.0.1");

        assertEquals("192.0.2.55", ClientIpResolver.resoudre(requete));
    }

    @Test
    @DisplayName("Repli sur remoteAddr quand aucun en-tête de proxy n'est présent")
    void repli_remote_addr() {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        requete.setRemoteAddr("198.51.100.42");

        assertEquals("198.51.100.42", ClientIpResolver.resoudre(requete));
    }

    @Test
    @DisplayName("En-têtes 'unknown' ignorés")
    void ignore_unknown() {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        requete.addHeader("X-Forwarded-For", "unknown");
        requete.addHeader("X-Real-IP", "unknown");
        requete.setRemoteAddr("198.51.100.43");

        assertEquals("198.51.100.43", ClientIpResolver.resoudre(requete));
    }
}
