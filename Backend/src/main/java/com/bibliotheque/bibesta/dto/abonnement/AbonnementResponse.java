package com.bibliotheque.bibesta.dto.abonnement;

import com.bibliotheque.bibesta.model.Abonnement.StatutPaiement;
import java.math.BigDecimal;
import java.time.LocalDate;

// Ce qu'Angular reçoit pour un abonnement.
// Aucune entité JPA : uniquement des types simples + une sous-fiche utilisateur
// "aplatie" (le frontend lit a.utilisateur.prenom / a.utilisateur.nom /
// a.utilisateur.identifiant).
public record AbonnementResponse(
                Integer id,
                String type,
                LocalDate dateDebut,
                LocalDate dateFin,
                StatutPaiement statutPaiement,
                BigDecimal montant,
                UtilisateurInfo utilisateur) {

        // Sous-fiche : uniquement les champs affichés, jamais l'entité Utilisateur
        // (qui contient le mot de passe haché).
        public record UtilisateurInfo(
                        Integer id,
                        String nom,
                        String prenom,
                        String identifiant) {
        }
}
