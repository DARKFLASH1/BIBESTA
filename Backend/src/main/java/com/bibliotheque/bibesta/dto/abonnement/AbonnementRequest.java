package com.bibliotheque.bibesta.dto.abonnement;

import com.bibliotheque.bibesta.model.Abonnement.StatutPaiement;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.LocalDate;

// Ce qu'Angular envoie pour créer un abonnement
// (POST /abonnements/utilisateur/{utilisateurId}).
// Remplace la désérialisation directe de l'entité JPA Abonnement : le client ne
// peut donc pas définir lui-même l'utilisateur ni l'id.
public record AbonnementRequest(
                @NotNull(message = "Le type d'abonnement est obligatoire")
                String type,
                @NotNull(message = "La date de début est obligatoire")
                LocalDate dateDebut,
                @NotNull(message = "La date de fin est obligatoire")
                LocalDate dateFin,
                StatutPaiement statutPaiement,
                @NotNull(message = "Le montant est obligatoire")
                @Positive(message = "Le montant doit être supérieur à 0")
                BigDecimal montant) {
}
