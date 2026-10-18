package com.bibliotheque.bibesta.dto.exemplaire;

import com.bibliotheque.bibesta.model.Exemplaire.EtatPhysique;
import com.bibliotheque.bibesta.model.Exemplaire.StatutDisponibilite;

// Ce qu'Angular envoie pour créer un exemplaire
// (POST /exemplaires/livre/{livreId}).
// Remplace la désérialisation directe de l'entité JPA Exemplaire.
public record ExemplaireRequest(
                String numExemplaire,
                EtatPhysique etatPhysique,
                StatutDisponibilite statutDisponibilite) {
}
