package com.bibliotheque.bibesta.dto.notification;

import com.bibliotheque.bibesta.model.Notification.Statut;
import com.bibliotheque.bibesta.model.Notification.Type;
import java.time.LocalDate;

// Ce qu'Angular reçoit pour une notification.
public record NotificationResponse(
                Integer id,
                Type type,
                String contenu,
                LocalDate date,
                Statut statut,
                Integer utilisateurId,
                String utilisateurNom,
                String utilisateurPrenom) {
}
