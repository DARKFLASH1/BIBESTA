package com.bibliotheque.bibesta.service;

import com.bibliotheque.bibesta.exception.BusinessException;
import com.bibliotheque.bibesta.exception.ResourceNotFoundException;
import com.bibliotheque.bibesta.model.Notification;
import com.bibliotheque.bibesta.model.Notification.Statut;
import com.bibliotheque.bibesta.model.Utilisateur;
import com.bibliotheque.bibesta.repository.NotificationRepository;
import com.bibliotheque.bibesta.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UtilisateurRepository utilisateurRepository;

    // Retourne une PAGE des notifications d'un utilisateur
    // (GET /notifications/utilisateur/{id}).
    public Page<Notification> findByUtilisateurId(Integer utilisateurId, Pageable pageable) {
        return notificationRepository.findByUtilisateurId(utilisateurId, pageable);
    }

    // Retourne une PAGE des notifications non lues d'un utilisateur
    // (GET /notifications/utilisateur/{id}/non-lues).
    public Page<Notification> findNonLues(Integer utilisateurId, Pageable pageable) {
        return notificationRepository.findByUtilisateurIdAndStatut(
                utilisateurId,
                Statut.NON_LU,
                pageable);
    }

    // Compte les notifications non lues (pour le badge dans Angular)
    public long countNonLues(Integer utilisateurId) {
        return notificationRepository.countByUtilisateurIdAndStatut(
                utilisateurId,
                Statut.NON_LU);
    }

    // Retourne une notification par son id
    public Optional<Notification> findById(Integer id) {
        return notificationRepository.findById(id);
    }

    // Crée une nouvelle notification pour un utilisateur
    // Cette méthode sera appelée automatiquement par les autres services
    // Ex: EmpruntService appellera cette méthode en cas de retard
    @Transactional
    public Notification creer(Integer utilisateurId, String typeStr, String contenu) {

        // Vérifie que l'utilisateur existe
        Utilisateur utilisateur = utilisateurRepository.findById(utilisateurId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Utilisateur non trouvé avec l'id : " + utilisateurId));

        // Convertit la String en enum Notification.Type
        // (P2.8) : si le type n'est pas reconnu → erreur explicite au lieu
        // d'un fallback silencieux qui crée des données incohérentes.
        Notification.Type type;
        try {
            type = Notification.Type.valueOf(typeStr);
        } catch (IllegalArgumentException e) {
            throw new BusinessException(
                    "Type de notification inconnu : " + typeStr);
        }

        // Crée la notification
        Notification notification = new Notification();
        notification.setUtilisateur(utilisateur);
        notification.setType(type);
        notification.setContenu(contenu);
        notification.setDate(LocalDate.now()); // date d'aujourd'hui
        notification.setStatut(Statut.NON_LU); // non lue par défaut

        return notificationRepository.save(notification);
    }

    // Marque une notification comme lue
    public Notification marquerCommeLue(Integer id) {

        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification non trouvée"));

        notification.setStatut(Statut.LU);
        return notificationRepository.save(notification);
    }

    // Marque toutes les notifications d'un utilisateur comme lues
    @Transactional
    public void marquerToutesCommeLues(Integer utilisateurId) {

        List<Notification> nonLues = notificationRepository
                .findByUtilisateurIdAndStatut(utilisateurId, Statut.NON_LU);

        // Pour chaque notification non lue → on la marque comme lue
        for (Notification n : nonLues) {
            n.setStatut(Statut.LU);
            notificationRepository.save(n);
        }
    }

    // Supprime une notification
    @Transactional
    public void deleteById(Integer id) {
        if (!notificationRepository.existsById(id)) {
            throw new ResourceNotFoundException("Notification non trouvée");
        }
        notificationRepository.deleteById(id);
    }
}