package com.bibliotheque.bibesta.dto.amende;

import com.bibliotheque.bibesta.model.Amende.Statut;
import java.math.BigDecimal;
import java.time.LocalDate;

// Ce qu'Angular reçoit pour une amende.
// La structure imbriquée (emprunt > utilisateur / exemplaire > livre) est celle
// qu'attend déjà fines-list.page.ts :
//   amende.emprunt?.utilisateur?.prenom
//   amende.emprunt?.exemplaire?.livre?.titre
public record AmendeResponse(
                Integer id,
                BigDecimal montant,
                String raison,
                LocalDate date,
                Statut statut,
                EmpruntInfo emprunt) {

        // Sous-fiche "emprunt" : uniquement les champs lus par le frontend.
        public record EmpruntInfo(
                        Integer id,
                        UtilisateurInfo utilisateur,
                        ExemplaireInfo exemplaire) {
        }

        public record UtilisateurInfo(
                        Integer id,
                        String nom,
                        String prenom) {
        }

        public record ExemplaireInfo(
                        String numExemplaire,
                        LivreInfo livre) {
        }

        public record LivreInfo(
                        String titre) {
        }
}
