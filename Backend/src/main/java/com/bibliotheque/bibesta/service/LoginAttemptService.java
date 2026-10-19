package com.bibliotheque.bibesta.service;

import com.bibliotheque.bibesta.model.LoginAttempt;
import com.bibliotheque.bibesta.model.LoginAttempt.Scope;
import com.bibliotheque.bibesta.repository.LoginAttemptRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * P2.4.1 — Service anti-brute-force du endpoint {@code POST /api/auth/login}.
 *
 * <h2>Règle métier</h2>
 * Après {@code app.rate-limit.max-attempts} échecs consécutifs (défaut 5),
 * la clé concernée (IP et/ou identifiant) est verrouillée pendant
 * {@code app.rate-limit.block-ms} (défaut 15 min). Un login réussi réinitialise
 * le compteur. Les échecs plus vieux que {@code app.rate-limit.window-ms}
 * sont oubliés (fenêtre glissante) : ce sont bien des échecs <em>consécutifs</em>.
 *
 * <h2>Pourquoi une implémentation persistée (Option A)</h2>
 * Le compteur survit à un redémarrage (un redéploiement ne doit pas remettre à
 * zéro la protection) et reste cohérent si l'application tourne en plusieurs
 * instances sur la même base. Détails dans RAPPORT_P24_RATE_LIMITING.md.
 *
 * <h2>Concurrence</h2>
 * L'incrément lit la ligne en {@code SELECT … FOR UPDATE} puis la met à jour,
 * le tout dans une transaction {@code REQUIRES_NEW} par clé. La contrainte
 * UNIQUE ({@code portee}, {@code cle}) couvre la course du tout premier échec :
 * si deux requêtes insèrent la même clé simultanément, la seconde échoue et le
 * service retente (la ligne existe alors). Le {@code self} injecté en
 * {@code @Lazy} permet de passer par le proxy Spring pour ouvrir une vraie
 * transaction (un appel interne {@code this.} l'ignorerait).
 */
@Service
public class LoginAttemptService {

    private static final Logger log = LoggerFactory.getLogger(LoginAttemptService.class);

    private final LoginAttemptRepository repository;

    /** Auto-référence proxifiée : nécessaire pour que @Transactional s'applique. */
    private final LoginAttemptService self;

    private final int maxTentatives;
    private final Duration fenetre;
    private final Duration blocage;
    private final long dureeMinimaleReponseMs;

    public LoginAttemptService(
            LoginAttemptRepository repository,
            @Lazy LoginAttemptService self,
            @Value("${app.rate-limit.max-attempts:5}") int maxTentatives,
            @Value("${app.rate-limit.window-ms:900000}") long fenetreMs,
            @Value("${app.rate-limit.block-ms:900000}") long blocageMs,
            @Value("${app.auth.min-response-ms:300}") long dureeMinimaleReponseMs) {
        this.repository = repository;
        this.self = self;
        this.maxTentatives = maxTentatives;
        this.fenetre = Duration.ofMillis(fenetreMs);
        this.blocage = Duration.ofMillis(blocageMs);
        this.dureeMinimaleReponseMs = dureeMinimaleReponseMs;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Lecture : la clé est-elle bloquée ?
    // ─────────────────────────────────────────────────────────────────────────

    /** Vrai si l'IP OU l'identifiant est actuellement en période de blocage. */
    @Transactional(readOnly = true)
    public boolean estBloque(String ip, String identifiant) {
        return secondesRestantes(ip, identifiant) > 0;
    }

    /**
     * Secondes restantes avant déblocage (0 si aucune des deux clés n'est
     * bloquée). Sert à renseigner l'en-tête HTTP {@code Retry-After}.
     */
    @Transactional(readOnly = true)
    public long secondesRestantes(String ip, String identifiant) {
        LocalDateTime maintenant = LocalDateTime.now();
        long restantIp = restant(repository.findByPorteeAndCle(Scope.IP, cleIp(ip)), maintenant);
        long restantId = restant(
                repository.findByPorteeAndCle(Scope.IDENTIFIANT, cleIdentifiant(identifiant)),
                maintenant);
        return Math.max(restantIp, restantId);
    }

    private long restant(Optional<LoginAttempt> ligne, LocalDateTime maintenant) {
        if (ligne.isEmpty() || ligne.get().getBloqueJusqua() == null) {
            return 0;
        }
        LocalDateTime fin = ligne.get().getBloqueJusqua();
        if (!fin.isAfter(maintenant)) {
            return 0; // blocage expiré
        }
        // Arrondi au supérieur : on ne renvoie jamais 0 pour un blocage actif.
        return Math.max(1, Duration.between(maintenant, fin).getSeconds() + 1);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Écriture
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Enregistre un échec d'authentification sur les deux dimensions (IP et
     * identifiant). Volontairement NON transactionnel au niveau méthode : chaque
     * incrément ouvre sa propre transaction isolée, ce qui permet la reprise sur
     * violation de contrainte unique sans corrompre une transaction englobante.
     */
    public void enregistrerEchec(String ip, String identifiant) {
        incrementerAvecReprise(Scope.IP, cleIp(ip));
        incrementerAvecReprise(Scope.IDENTIFIANT, cleIdentifiant(identifiant));
    }

    private void incrementerAvecReprise(Scope portee, String cle) {
        if (cle == null || cle.isBlank()) {
            return;
        }
        try {
            self.incrementerEnTransaction(portee, cle);
        } catch (DataIntegrityViolationException e) {
            // Course sur le tout premier échec : une autre requête vient
            // d'insérer la ligne. On retente : elle existe désormais.
            self.incrementerEnTransaction(portee, cle);
        }
    }

    /**
     * Incrémente le compteur d'une clé dans sa propre transaction, puis pose ou
     * prolonge le blocage si le seuil est atteint.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void incrementerEnTransaction(Scope portee, String cle) {
        LocalDateTime maintenant = LocalDateTime.now();
        LoginAttempt ligne = repository.findPourMiseAJour(portee, cle).orElse(null);

        if (ligne != null) {
            boolean blocageExpire = ligne.getBloqueJusqua() != null
                    && !ligne.getBloqueJusqua().isAfter(maintenant);
            boolean fenetreExpiree = ligne.getDerniereTentative() != null
                    && ligne.getDerniereTentative().isBefore(maintenant.minus(fenetre));

            if (blocageExpire || fenetreExpiree) {
                // Nouvelle série d'échecs : on repart de zéro.
                ligne.setEchecs(1);
            } else {
                ligne.setEchecs(ligne.getEchecs() + 1);
            }
            ligne.setBloqueJusqua(null); // recalculé juste après
        } else {
            ligne = new LoginAttempt();
            ligne.setPortee(portee);
            ligne.setCle(cle);
            ligne.setEchecs(1);
        }

        ligne.setDerniereTentative(maintenant);
        if (ligne.getEchecs() >= maxTentatives) {
            ligne.setBloqueJusqua(maintenant.plus(blocage));
            log.warn("Anti-brute-force : blocage de {} '{}' après {} échecs",
                    portee, cle, ligne.getEchecs());
        }
        // Purgeable une fois le blocage ET la fenêtre écoulés.
        ligne.setPurgeApres(maintenant.plus(blocage).plus(fenetre));

        // flush → la contrainte UNIQUE est vérifiée immédiatement (course détectée ici).
        repository.saveAndFlush(ligne);
    }

    /** Login réussi : efface les compteurs des deux dimensions. */
    @Transactional
    public void reinitialiser(String ip, String identifiant) {
        supprimer(Scope.IP, cleIp(ip));
        supprimer(Scope.IDENTIFIANT, cleIdentifiant(identifiant));
    }

    private void supprimer(Scope portee, String cle) {
        if (cle != null && !cle.isBlank()) {
            repository.supprimerParPorteeEtCle(portee, cle);
        }
    }

    /** Purge les lignes expirées. Appelée par ScheduledTasks. */
    @Transactional
    public int purgerExpirees() {
        return repository.supprimerPurgeables(LocalDateTime.now());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Timing uniforme (anti side-channel)
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Garantit une durée de réponse minimale pour la tentative de login :
     * la réponse prend au moins {@code app.auth.min-response-ms} millisecondes,
     * quel que soit le chemin (identifiant inconnu, mot de passe faux, …). Couplé
     * au hash BCrypt factice du contrôleur, cela empêche de déduire l'existence
     * d'un compte par la mesure du temps de réponse.
     *
     * @param debutNanos {@code System.nanoTime()} pris au tout début du login.
     */
    public void egaliserTempsReponse(long debutNanos) {
        if (dureeMinimaleReponseMs <= 0) {
            return;
        }
        long ecouleMs = (System.nanoTime() - debutNanos) / 1_000_000L;
        long attenteMs = dureeMinimaleReponseMs - ecouleMs;
        if (attenteMs > 0) {
            try {
                Thread.sleep(attenteMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Normalisation des clés
    // ─────────────────────────────────────────────────────────────────────────

    /** Clé IP : on trim (IPv6 et IPv4 sont comparés tels quels). */
    private static String cleIp(String ip) {
        return (ip == null) ? null : ip.trim();
    }

    /**
     * Clé identifiant : trim + minuscules, pour qu'une variation de casse ne
     * permette pas de contourner le compteur.
     */
    private static String cleIdentifiant(String identifiant) {
        return (identifiant == null) ? null : identifiant.trim().toLowerCase();
    }
}
