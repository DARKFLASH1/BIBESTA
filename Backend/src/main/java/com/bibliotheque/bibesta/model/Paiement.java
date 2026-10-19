package com.bibliotheque.bibesta.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import jakarta.persistence.*;





import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true)
@NoArgsConstructor
@AllArgsConstructor
@Entity
// ── P2.3 : index de pagination ───────────────────────────────────────────
//  • idx_paiement_statut      : GET /paiements?statut=…
//  • idx_paiement_abonnement  : branche « paiement d'abonnement »
//    (findAllByUtilisateurId, findByAbonnementId/UtilisateurId)
//  • idx_paiement_amende      : branche « paiement d'amende »
//    (findAllByUtilisateurId, existsByAmendeId)
//  • idx_paiement_date        : tri chronologique
// NB : paiement n'a PAS de colonne utilisateur_id : le filtre utilisateur
// passe par abonnement.utilisateur_id OU amende→emprunt.utilisateur_id
// (jointure servie par idx_abonnement_utilisateur_statut et
// idx_emprunt_utilisateur_statut).
@Table(name = "paiement", indexes = {
        @Index(name = "idx_paiement_statut", columnList = "statut"),
        @Index(name = "idx_paiement_abonnement", columnList = "abonnement_id"),
        @Index(name = "idx_paiement_amende", columnList = "amende_id"),
        @Index(name = "idx_paiement_date", columnList = "datePaiement")
})
public class Paiement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "montant", nullable = false, precision = 10, scale = 2)
    private BigDecimal montant;

    @Column(name = "datePaiement", nullable = false)
    private LocalDate datePaiement;

    @Enumerated(EnumType.STRING)
    @Column(name = "methodePaiement", nullable = false, length = 50)
    // Ex: "ESPECES", "MOBILE_MONEY", "CARTE_BANCAIRE"
    // Le TYPE est en PascalCase (MethodePaiement) — convention Java pour les
    // enums/classes.
    // La VARIABLE reste en camelCase (methodePaiement) — convention Java pour les
    // champs.
    // Aucun impact sur la base (colonne "methodePaiement" inchangée) ni sur le JSON
    // envoyé
    // à Angular (clé "methodePaiement" inchangée, car c'est le nom de la VARIABLE
    // qui compte).
    private MethodePaiement methodePaiement;

    public enum MethodePaiement {
        ESPECES, MOBILE_MONEY, CARTE_BANCAIRE
    }

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false)
    private Statut statut = Statut.EFFECTUE;

    // Relation avec Abonnement (optionnelle)
    // nullable = true : peut être null si c'est un paiement d'amende
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "abonnement_id", nullable = true)
    private Abonnement abonnement;

    // Relation avec Amende (optionnelle)
    // nullable = true : peut être null si c'est un paiement d'abonnement
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "amende_id", nullable = true)
    private Amende amende;

    public enum Statut {
        EFFECTUE, // paiement réussi
        ANNULE, // paiement annulé
        EN_ATTENTE // paiement en attente de confirmation
    }
}