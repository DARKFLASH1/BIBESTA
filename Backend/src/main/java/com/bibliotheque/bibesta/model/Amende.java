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
@Table(name = "amende")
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