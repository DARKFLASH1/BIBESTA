package com.bibliotheque.bibesta.controller;

import com.bibliotheque.bibesta.dto.Mapper;
import com.bibliotheque.bibesta.dto.notification.NotificationResponse;
import com.bibliotheque.bibesta.exception.ResourceNotFoundException;
import com.bibliotheque.bibesta.model.Notification;
import com.bibliotheque.bibesta.security.SecurityUtils;
import com.bibliotheque.bibesta.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final Mapper mapper;

    // Toutes les notifications d'un utilisateur
    @GetMapping("/utilisateur/{utilisateurId}")
    public ResponseEntity<List<NotificationResponse>> findByUtilisateur(
            @PathVariable Integer utilisateurId) {
        SecurityUtils.verifierAccesPropriete(utilisateurId);
        List<NotificationResponse> reponses = notificationService
                .findByUtilisateurId(utilisateurId)
                .stream()
                .map(mapper::toNotificationResponse)
                .toList();
        return ResponseEntity.ok(reponses);
    }

    // Notifications non lues d'un utilisateur
    @GetMapping("/utilisateur/{utilisateurId}/non-lues")
    public ResponseEntity<List<NotificationResponse>> findNonLues(
            @PathVariable Integer utilisateurId) {
        SecurityUtils.verifierAccesPropriete(utilisateurId);
        List<NotificationResponse> reponses = notificationService
                .findNonLues(utilisateurId)
                .stream()
                .map(mapper::toNotificationResponse)
                .toList();
        return ResponseEntity.ok(reponses);
    }

    // Nombre de notifications non lues (badge Angular)
    @GetMapping("/utilisateur/{utilisateurId}/count")
    public ResponseEntity<Long> countNonLues(
            @PathVariable Integer utilisateurId) {
        SecurityUtils.verifierAccesPropriete(utilisateurId);
        return ResponseEntity.ok(
                notificationService.countNonLues(utilisateurId));
    }

    @PostMapping("/utilisateur/{utilisateurId}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<NotificationResponse> creer(
            @PathVariable Integer utilisateurId,
            @RequestParam String type,
            @RequestParam String contenu) {
        Notification saved = notificationService.creer(
                utilisateurId, type, contenu);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mapper.toNotificationResponse(saved));
    }

    // Marquer une notification comme lue
    // L'utilisateur marque ses propres notifications
    @PatchMapping("/{id}/lue")
    public ResponseEntity<NotificationResponse> marquerCommeLue(@PathVariable Integer id) {
        // IDOR : on vérifie que la notification appartient bien à l'utilisateur
        Notification notification = notificationService.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification non trouvée"));
        SecurityUtils.verifierAccesPropriete(notification.getUtilisateur().getId());
        return ResponseEntity.ok(
                mapper.toNotificationResponse(
                        notificationService.marquerCommeLue(id)));
    }

    // Marquer toutes les notifications comme lues
    @PatchMapping("/utilisateur/{utilisateurId}/toutes-lues")
    public ResponseEntity<String> marquerToutesCommeLues(
            @PathVariable Integer utilisateurId) {
        SecurityUtils.verifierAccesPropriete(utilisateurId);
        notificationService.marquerToutesCommeLues(utilisateurId);
        return ResponseEntity.ok("Toutes les notifications marquées comme lues");
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<Void> deleteById(@PathVariable Integer id) {
        notificationService.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
