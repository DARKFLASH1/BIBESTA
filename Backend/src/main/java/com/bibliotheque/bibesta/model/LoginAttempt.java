package com.bibliotheque.bibesta.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * P2.4.1 — Compteur d'échecs d'authentification (anti-brute-force sur /api/auth/login).
 *
 * <p>
 * Chaque ligne représente l'état d'une « clé » de comptage :
 * </p>
 * <ul>
 *   <li>{@link Scope#IP} → une adresse IP cliente ({@code cle} = "203.0.113.7") ;</li>
 *   <li>{@link Scope#IDENTIFIANT} → un identifiant de connexion
 *       ({@code cle} = "etudiant01", toujours normalisé en minuscules).</li>
 * </ul>
 *
 * <p>
 * Le couple ({@code portee}, {@code cle}) est UNIQUE : c'est ce qui garantit,
 * au niveau base, qu'une même clé ne peut pas être comptée deux fois en
 * parallèle (deux INSERT concurrents → la contrainte rejette le second, le
 * service retente alors un UPDATE).
 * </p>
 *
 * <p>
 * Persistance : contrairement à un compteur en mémoire, cette table survit à un
 * redémarrage de l'application et reste cohérente si plusieurs instances
 * partagent la même base (voir RAPPORT_P24_RATE_LIMITING.md pour l'arbitrage).
 * </p>
 *
 * <p>
 * Convention de nommage : table et colonnes en français, comme le reste du
 * schéma BIBESTA (emprunt, reservation, notification…). La classe garde le nom
 * demandé par le brief ({@code LoginAttempt}).
 * </p>
 */
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true)
@NoArgsConstructor
@Entity
// @ToString : uniquement l'id — on n'expose jamais l'identifiant/IP dans les logs
// applicatifs (donnée potentiellement personnelle) ni les compteurs.
@Table(name = "tentative_connexion",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_tentative_connexion_portee_cle",
                columnNames = { "portee", "cle" }),
        indexes = @Index(
                name = "idx_tentative_connexion_purge",
                columnList = "purge_apres"))
public class LoginAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @ToString.Include
    private Integer id;

    /** Dimension de comptage : par IP ou par identifiant. */
    @Enumerated(EnumType.STRING)
    @Column(name = "portee", nullable = false, length = 20)
    private Scope portee;

    /** Valeur de la clé : l'IP (portee=IP) ou l'identifiant (portee=IDENTIFIANT). */
    @Column(name = "cle", nullable = false, length = 255)
    private String cle;

    /** Nombre d'échecs consécutifs depuis la dernière réinitialisation/fenêtre. */
    @Column(name = "echecs", nullable = false)
    private int echecs;

    /** Horodatage du dernier échec enregistré (sert à la fenêtre glissante). */
    @Column(name = "derniere_tentative", nullable = false)
    private LocalDateTime derniereTentative;

    /** Fin du blocage ; {@code null} tant que la clé n'est pas verrouillée. */
    @Column(name = "bloque_jusqua")
    private LocalDateTime bloqueJusqua;

    /**
     * Date après laquelle la ligne peut être purgée par le job planifié
     * (= fin de blocage + durée de fenêtre). Évite que la table croisse
     * indéfiniment sous un flot de tentatives.
     */
    @Column(name = "purge_apres", nullable = false)
    private LocalDateTime purgeApres;

    /** Dimension de comptage d'un échec de connexion. */
    public enum Scope {
        IP,
        IDENTIFIANT
    }
}
