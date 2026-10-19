package com.bibliotheque.bibesta.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import jakarta.persistence.*;





import java.time.LocalDate;
import java.math.BigDecimal;

@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true)
@NoArgsConstructor
@AllArgsConstructor
@Entity
// ── P2.3 : index de pagination ───────────────────────────────────────────
//  • idx_abonnement_utilisateur_statut : GET /abonnements?utilisateurId=…[&statut=…]
//    (couvre aussi utilisateur_id seul)
//  • idx_abonnement_statut            : GET /abonnements?statut=…
//  • idx_abonnement_date_fin          : findByDateFinBefore + job d'expiration
@Table(name = "abonnement", indexes = {
        @Index(name = "idx_abonnement_utilisateur_statut", columnList = "utilisateur_id, statutPaiement"),
        @Index(name = "idx_abonnement_statut", columnList = "statutPaiement"),
        @Index(name = "idx_abonnement_date_fin", columnList = "dateFin")
})
public class Abonnement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "type", nullable = false, length = 50)
    private String type; // Ex: "MENSUEL", "ANNUEL", "TRIMESTRIEL"

    @Column(name = "dateDebut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "dateFin", nullable = false)
    private LocalDate dateFin;

    @Enumerated(EnumType.STRING)
    @Column(name = "statutPaiement")
    private StatutPaiement statutPaiement = StatutPaiement.EN_ATTENTE;

    @Column(name = "montant", nullable = false, precision = 10, scale = 2)
    // precision = nombre total de chiffres, scale = chiffres après la virgule
    // Ex: 2000.00 → precision=10, scale=2
    private BigDecimal montant;

    // Relation avec Utilisateur
    // "Plusieurs abonnements appartiennent à un seul utilisateur"
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "utilisateur_id", nullable = false)
    private Utilisateur utilisateur;

    // Les 3 statuts possibles d'un paiement d'abonnement
    public enum StatutPaiement {
        EN_ATTENTE,
        PAYE,
        EXPIRE
    }
}