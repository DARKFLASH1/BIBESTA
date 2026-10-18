package com.bibliotheque.bibesta.dto.historique;

import com.bibliotheque.bibesta.model.Historique.Type;
import java.time.LocalDateTime;

// Ce qu'Angular reçoit pour une entrée d'historique.
// Les relations (utilisateur, emprunt, livre, réservation) sont remplacées par
// des identifiants + le strict nécessaire d'affichage : jamais d'entité JPA.
public record HistoriqueResponse(
                Integer id,
                LocalDateTime dateMouvement,
                Type type,
                String description,
                Integer utilisateurId,
                String utilisateurNom,
                String utilisateurPrenom,
                Integer empruntId,
                Integer livreId,
                String livreTitre,
                Integer reservationId) {
}
