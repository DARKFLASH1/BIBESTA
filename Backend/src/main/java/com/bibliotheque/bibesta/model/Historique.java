package com.bibliotheque.bibesta.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import jakarta.persistence.*;





import java.time.LocalDateTime;

@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true)
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "historique", indexes = {
        // ── P2.3 : l'historique est paginé (Page<Historique>) ────────────────
        //  • idx_historique_utilisateur_date : findByUtilisateurId…OrderByDateMouvementDesc
        //    (couvre aussi utilisateur_id seul)
        //  • idx_historique_type            : findByType… (+ COUNT)
        //  • idx_historique_livre_date      : findByLivreIdOrderByDateMouvementDesc
        @Index(name = "idx_historique_utilisateur_date", columnList = "utilisateur_id, dateMouvement"),
        @Index(name = "idx_historique_type", columnList = "type"),
        @Index(name = "idx_historique_livre_date", columnList = "livre_id, dateMouvement")
})
public class Historique {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "dateMouvement", nullable = false)
    // LocalDateTime = date ET heure (ex: 2024-01-15 14:30:00)
    private LocalDateTime dateMouvement;
    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 50)
    // Types possibles : EMPRUNT | RETOUR | RESERVATION
    // | ANNULATION | PAIEMENT | CONNEXION
    private Type type;

    public enum Type {
        EMPRUNT, RETOUR, RESERVATION, ANNULATION, PAIEMENT, CONNEXION
    }

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    // Relation obligatoire avec Utilisateur
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "utilisateur_id", nullable = false)
    private Utilisateur utilisateur;

    // Relations optionnelles
    // Un historique peut tracer un emprunt, un livre, ou une réservation
    // mais pas forcément tous en même temps

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "emprunt_id", nullable = true)
    private Emprunt emprunt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "livre_id", nullable = true)
    private Livre livre;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reservation_id", nullable = true)
    private Reservation reservation;
}