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
//  • idx_amende_statut : GET /amendes?statut=… (+ COUNT du dashboard)
//  • idx_amende_date   : tri chronologique de la liste
// NB : amende n'a PAS de colonne utilisateur_id (l'utilisateur passe par
// emprunt.utilisateur_id). Le filtre « amendes d'un utilisateur »
// (findByEmpruntUtilisateurId) est donc servi par idx_emprunt_utilisateur_statut.
// emprunt_id est déjà couvert par la contrainte unique (1 amende / emprunt).
@Table(name = "amende", indexes = {
        @Index(name = "idx_amende_statut", columnList = "statut"),
        @Index(name = "idx_amende_date", columnList = "date")
})
public class Amende {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "montant", nullable = false, precision = 10, scale = 2)
    private BigDecimal montant;

    @Column(name = "raison", length = 255)
    private String raison;

    @Column(name = "date", nullable = false)
    private LocalDate date;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut")
    private Statut statut = Statut.EN_ATTENTE;

    // Relation avec Emprunt
    // "Une amende concerne exactement un emprunt"
    @OneToOne(fetch = FetchType.LAZY)
    // @OneToOne = un emprunt a au maximum une amende
    // unique = true : contrainte DB en plus du modèle JPA (empêche 2 amendes
    // pour un même emprunt, même en cas de course de transactions)
    @JoinColumn(name = "emprunt_id", nullable = false, unique = true)
    private Emprunt emprunt;

    public enum Statut {
        EN_ATTENTE, // amende créée mais pas encore payée
        PAYEE, // amende réglée
        ANNULEE // amende annulée par le bibliothécaire
    }
}