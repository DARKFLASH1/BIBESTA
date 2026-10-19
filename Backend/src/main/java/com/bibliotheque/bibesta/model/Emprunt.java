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
// ── P2.3 : index des colonnes de FILTRE / TRI de la pagination ────────────
// Source de vérité du DDL : Hibernate les crée avec ddl-auto=update (dev,
// Docker) et create-drop (tests H2). Aucune migration Flyway n'existe encore.
//  • idx_emprunt_utilisateur_statut : GET /emprunts?utilisateurId=…[&statut=…]
//    Index composite → couvre AUSSI utilisateur_id seul (préfixe gauche),
//    donc pas besoin d'un index dédié sur la seule colonne utilisateur_id.
//  • idx_emprunt_statut             : GET /emprunts?statut=… (+ les COUNT)
//  • idx_emprunt_statut_retour_prevue : findByStatutAndDateRetourPrevueBefore
//    (écran « retards », tâche planifiée)
//  • idx_emprunt_exemplaire_statut  : existsByExemplaireIdAndStatut (contrôle
//    de disponibilité exécuté à chaque emprunt)
//  • idx_emprunt_date_debut         : tri par défaut de la liste (date récente)
// ⚠️ Utiliser les noms de COLONNES physiques (@Column/name), pas les champs Java.
@Table(name = "emprunt", indexes = {
        @Index(name = "idx_emprunt_utilisateur_statut", columnList = "utilisateur_id, statut"),
        @Index(name = "idx_emprunt_statut", columnList = "statut"),
        @Index(name = "idx_emprunt_statut_retour_prevue", columnList = "statut, dateRetourPrevue"),
        @Index(name = "idx_emprunt_exemplaire_statut", columnList = "exemplaire_id, statut"),
        @Index(name = "idx_emprunt_date_debut", columnList = "dateDebut")
})
public class Emprunt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "dateDebut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "dateRetourPrevue", nullable = false)
    private LocalDate dateRetourPrevue;

    @Column(name = "dateRetourReelle")
    // Nullable : pas encore retourné au moment de l'emprunt
    private LocalDate dateRetourReelle;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut")
    private Statut statut = Statut.EN_COURS;

    // Relation avec Utilisateur
    // "Plusieurs emprunts appartiennent à un seul utilisateur"
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "utilisateur_id", nullable = false)
    private Utilisateur utilisateur;

    // Relation avec Exemplaire
    // "Plusieurs emprunts concernent un seul exemplaire"
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "exemplaire_id", nullable = false)
    private Exemplaire exemplaire;

    public enum Statut {
        EN_COURS,
        RETOURNE,
        EN_RETARD
    }
}