package com.bibliotheque.bibesta.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import jakarta.persistence.*;





import java.time.LocalDate;

@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true)
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "reservation")
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "dateReservation", nullable = false)
    private LocalDate dateReservation;

    // Date à laquelle la réservation a été confirmée (exemplaire disponible)
    // Null tant que la réservation est EN_ATTENTE
    // C'est cette date qui sert à calculer l'expiration des 48h
    @Column(name = "dateConfirmation", nullable = true)
    private LocalDate dateConfirmation;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut")
    private Statut statut = Statut.EN_ATTENTE;

    // Relation avec Utilisateur
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "utilisateur_id", nullable = false)
    private Utilisateur utilisateur;

    // Relation avec Livre
    // On réserve un LIVRE et non un exemplaire précis
    // C'est le système qui choisit l'exemplaire disponible
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "livre_id", nullable = false)
    private Livre livre;

    public enum Statut {
        EN_ATTENTE, // livre pas encore disponible
        CONFIRMEE, // un exemplaire est disponible
        ANNULEE // réservation annulée
    }
}