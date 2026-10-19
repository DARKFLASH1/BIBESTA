package com.bibliotheque.bibesta.repository;

import com.bibliotheque.bibesta.model.Notification;
import com.bibliotheque.bibesta.model.Notification.Statut;
import com.bibliotheque.bibesta.model.Notification.Type;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Integer> {

    // ── Fetch join : notification sérialisée avec son utilisateur ────────────
    @EntityGraph(attributePaths = "utilisateur")
    List<Notification> findByUtilisateurId(Integer utilisateurId);

    // P2.3 : variante paginée de la liste des notifications d'un utilisateur.
    // Le graphe ne contient qu'une association *ToOne → LIMIT/OFFSET reste
    // appliqué côté SQL par Hibernate.
    @EntityGraph(attributePaths = "utilisateur")
    Page<Notification> findByUtilisateurId(Integer utilisateurId, Pageable pageable);

    // Le graphe est conservé ici : NotificationController.marquerCommeLue
    // appelle notification.getUtilisateur().getId() pour le contrôle IDOR.
    @Override
    @EntityGraph(attributePaths = "utilisateur")
    Optional<Notification> findById(Integer id);

    @Override
    @EntityGraph(attributePaths = "utilisateur")
    Page<Notification> findAll(Pageable pageable);

    // Notifications non lues d'un utilisateur
    // SELECT * FROM notification WHERE utilisateur_id = ? AND statut = 'NON_LU'
    @EntityGraph(attributePaths = "utilisateur")
    List<Notification> findByUtilisateurIdAndStatut(
            Integer utilisateurId,
            Statut statut);

    // P2.3 : notifications filtrées par statut, paginées
    // (GET /notifications/utilisateur/{id}/non-lues).
    @EntityGraph(attributePaths = "utilisateur")
    Page<Notification> findByUtilisateurIdAndStatut(
            Integer utilisateurId,
            Statut statut,
            Pageable pageable);

    // P2.3 : filtre global par statut, paginé (écran admin « notifications »).
    @EntityGraph(attributePaths = "utilisateur")
    Page<Notification> findByStatut(Statut statut, Pageable pageable);

    // Compte les notifications non lues d'un utilisateur
    // Utile pour afficher un badge "3 notifications" dans Angular
    long countByUtilisateurIdAndStatut(Integer utilisateurId, Statut statut);

    // Notifications par type
    //
    // CORRECTIF : paramètre typé String alors que Notification.type est un
    // enum @Enumerated(EnumType.STRING) → Hibernate refusait le binding au
    // runtime (QueryArgumentException, même cause que Historique.type).
    @EntityGraph(attributePaths = "utilisateur")
    List<Notification> findByType(Type type);
}
