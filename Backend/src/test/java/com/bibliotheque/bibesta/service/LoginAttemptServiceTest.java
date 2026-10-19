package com.bibliotheque.bibesta.service;

import com.bibliotheque.bibesta.model.LoginAttempt;
import com.bibliotheque.bibesta.model.LoginAttempt.Scope;
import com.bibliotheque.bibesta.repository.LoginAttemptRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests d'intégration du rate limiting login persisté (P2.4.1).
 *
 * <p>
 * H2 (profil {@code test}, {@code ddl-auto=create-drop}) fournit la table
 * {@code tentative_connexion}. Les méthodes du service ouvrent leurs propres
 * transactions ({@code REQUIRES_NEW}) : on nettoie donc la table avant chaque
 * test plutôt que de compter sur un rollback.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "app.auth.min-response-ms=40")
class LoginAttemptServiceTest {

    private static final int MAX = 5;

    @Autowired
    private LoginAttemptService service;

    @Autowired
    private LoginAttemptRepository repository;

    @BeforeEach
    void nettoyerTable() {
        repository.deleteAll();
    }

    @Test
    @DisplayName("Blocage après N échecs consécutifs (IP + identifiant)")
    void bloque_apres_n_echecs() {
        String ip = "203.0.113.10";
        String identifiant = "etudiant01";

        for (int i = 1; i < MAX; i++) {
            service.enregistrerEchec(ip, identifiant);
            assertFalse(service.estBloque(ip, identifiant),
                    "pas de blocage après seulement " + i + " échec(s)");
        }

        service.enregistrerEchec(ip, identifiant); // N-ième échec

        assertTrue(service.estBloque(ip, identifiant));
        assertTrue(service.secondesRestantes(ip, identifiant) > 0);
    }

    @Test
    @DisplayName("Un login réussi réinitialise les compteurs")
    void succes_reinitialise() {
        String ip = "203.0.113.11";
        String identifiant = "etudiant02";

        for (int i = 1; i < MAX; i++) {
            service.enregistrerEchec(ip, identifiant);
        }
        assertFalse(service.estBloque(ip, identifiant));

        service.reinitialiser(ip, identifiant);

        assertEquals(0, service.secondesRestantes(ip, identifiant));
        assertFalse(service.estBloque(ip, identifiant));

        // Une nouvelle série complète est nécessaire pour bloquer.
        for (int i = 1; i < MAX; i++) {
            service.enregistrerEchec(ip, identifiant);
            assertFalse(service.estBloque(ip, identifiant),
                    "la réinitialisation doit remettre le compteur à zéro");
        }
        service.enregistrerEchec(ip, identifiant);
        assertTrue(service.estBloque(ip, identifiant));
    }

    @Test
    @DisplayName("Le blocage par identifiant s'applique même depuis une autre IP")
    void blocage_par_identifiant() {
        String identifiant = "etudiant03";
        for (int i = 0; i < MAX; i++) {
            service.enregistrerEchec("203.0.113.12", identifiant);
        }

        assertTrue(service.estBloque("198.51.100.99", identifiant),
                "l'attaquant ne doit pas contourner le blocage en changeant d'IP");
    }

    @Test
    @DisplayName("La purge supprime les compteurs expirés")
    void purge_supprime_les_lignes_expirees() {
        LoginAttempt expiree = new LoginAttempt();
        expiree.setPortee(Scope.IP);
        expiree.setCle("203.0.113.13");
        expiree.setEchecs(1);
        expiree.setDerniereTentative(LocalDateTime.now().minusDays(2));
        expiree.setPurgeApres(LocalDateTime.now().minusDays(1));
        repository.save(expiree);

        int supprimees = service.purgerExpirees();

        assertTrue(supprimees >= 1);
        assertFalse(repository.findByPorteeAndCle(Scope.IP, "203.0.113.13").isPresent());
    }

    @Test
    @DisplayName("Le temps de réponse du login est plancherisé (anti timing side-channel)")
    void egalise_temps_de_reponse() {
        long debut = System.nanoTime();
        service.egaliserTempsReponse(debut);
        long ecouleMs = (System.nanoTime() - debut) / 1_000_000L;

        assertTrue(ecouleMs >= 30,
                "réponse attendue >= 40 ms (marge de mesure), obtenu " + ecouleMs + " ms");
    }
}
