package com.bibliotheque.bibesta.dto.paiement;

import com.bibliotheque.bibesta.model.Paiement.MethodePaiement;
import com.bibliotheque.bibesta.model.Paiement.Statut;
import java.math.BigDecimal;
import java.time.LocalDate;

// Ce qu'Angular reçoit pour un paiement.
// abonnementId / amendeId sont aplatis : un paiement est lié soit à un
// abonnement, soit à une amende, jamais les deux (règle métier).
public record PaiementResponse(
                Integer id,
                BigDecimal montant,
                LocalDate datePaiement,
                MethodePaiement methodePaiement,
                Statut statut,
                Integer abonnementId,
                Integer amendeId,
                Integer utilisateurId) {
}
