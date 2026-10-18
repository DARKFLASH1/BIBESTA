package com.bibliotheque.bibesta.dto.exemplaire;

import com.bibliotheque.bibesta.model.Exemplaire.EtatPhysique;
import com.bibliotheque.bibesta.model.Exemplaire.StatutDisponibilite;

// Ce qu'Angular reçoit pour un exemplaire.
// Les informations du livre sont aplaties (livreId / livreTitre / livreAuteur)
// au lieu d'exposer l'entité Livre complète.
public record ExemplaireResponse(
                Integer id,
                String numExemplaire,
                EtatPhysique etatPhysique,
                StatutDisponibilite statutDisponibilite,
                Integer livreId,
                String livreTitre,
                String livreAuteur) {
}
