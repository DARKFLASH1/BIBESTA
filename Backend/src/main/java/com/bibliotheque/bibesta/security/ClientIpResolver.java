package com.bibliotheque.bibesta.security;

import jakarta.servlet.http.HttpServletRequest;

/**
 * P2.4.1 — Résolution de l'adresse IP cliente d'une requête HTTP.
 *
 * <p>
 * ATTENTION (sécurité) : {@code X-Forwarded-For} et {@code X-Real-IP} sont des
 * en-têtes fournis par le client. Ils ne sont fiables que si l'application est
 * déployée DERRIÈRE un reverse-proxy de confiance (nginx, traefik…) qui les
 * écrase systématiquement. Sans ce proxy, il faut se fier à
 * {@link HttpServletRequest#getRemoteAddr()} seul. Cette logique est
 * centralisée ici pour être partagée par le rate limiting et, plus tard,
 * l'audit/journaux de sécurité.
 * </p>
 */
public final class ClientIpResolver {

    private ClientIpResolver() {
        // classe utilitaire
    }

    /** Renvoie l'IP du client (X-Forwarded-For → X-Real-IP → remoteAddr). */
    public static String resoudre(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank() && !xff.equalsIgnoreCase("unknown")) {
            // X-Forwarded-For peut contenir une chaîne "client, proxy1, proxy2" :
            // le premier élément est l'IP d'origine.
            return xff.split(",")[0].trim();
        }

        String xRealIp = request.getHeader("X-Real-IP");
        if (xRealIp != null && !xRealIp.isBlank() && !xRealIp.equalsIgnoreCase("unknown")) {
            return xRealIp.trim();
        }

        String ip = request.getRemoteAddr();
        return (ip != null && !ip.isBlank()) ? ip : "inconnu";
    }
}
