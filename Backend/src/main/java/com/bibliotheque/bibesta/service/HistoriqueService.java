package com.bibliotheque.bibesta.service;

import com.bibliotheque.bibesta.exception.BusinessException;
import com.bibliotheque.bibesta.exception.ResourceNotFoundException;
import com.bibliotheque.bibesta.model.*;
import com.bibliotheque.bibesta.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class HistoriqueService {

    private final HistoriqueRepository historiqueRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final EmpruntRepository empruntRepository;
    private final LivreRepository livreRepository;
    private final ReservationRepository reservationRepository;

    // Une PAGE de tout l'historique (GET /historique).
    // Journal d'audit : la table ne cesse de grossir, c'est le cas d'usage
    // typique de la pagination.
    public Page<Historique> findAll(Pageable pageable) {
        return historiqueRepository.findAll(pageable);
    }

    // Un historique par id
    public Optional<Historique> findById(Integer id) {
        return historiqueRepository.findById(id);
    }

    // Historique d'un utilisateur (paginé)
    public Page<Historique> findByUtilisateurId(Integer utilisateurId, Pageable pageable) {
        return historiqueRepository
                .findByUtilisateurIdOrderByDateMouvementDesc(utilisateurId, pageable);
    }

    // Historique d'un livre (paginé)
    public Page<Historique> findByLivreId(Integer livreId, Pageable pageable) {
        return historiqueRepository
                .findByLivreIdOrderByDateMouvementDesc(livreId, pageable);
    }

    // Historique par type (paginé)
    public Page<Historique> findByType(String type, Pageable pageable) {
        // Le paramètre d'entrée reste une String (chemin d'URL) mais l'entité
        // Historique.type est un enum : la conversion doit être explicite, sinon
        // Hibernate lève QueryArgumentException (binding String → enum).
        Historique.Type typeEnum;
        try {
            typeEnum = Historique.Type.valueOf(type);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new BusinessException("Type d'historique inconnu : " + type);
        }
        return historiqueRepository
                .findByTypeOrderByDateMouvementDesc(typeEnum, pageable);
    }

    // ENREGISTRER UN MOUVEMENT
    // Méthode centrale appelée par tous les autres services
    @Transactional
    public Historique enregistrer(
            Integer utilisateurId,
            String type,
            String description,
            Integer empruntId,
            Integer livreId,
            Integer reservationId) {

        // 1. Vérifie que l'utilisateur existe
        Utilisateur utilisateur = utilisateurRepository
                .findById(utilisateurId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Utilisateur non trouvé"));

        // 2. Crée l'entrée historique
        Historique historique = new Historique();
        historique.setUtilisateur(utilisateur);
        // Convertit la String en enum Historique.Type
        Historique.Type typeEnum;
        try {
            typeEnum = Historique.Type.valueOf(type);
        } catch (IllegalArgumentException e) {
            // (P2.8) erreur explicite au lieu du fallback silencieux CONNEXION
            throw new BusinessException("Type d'historique inconnu : " + type);
        }
        historique.setType(typeEnum);
        historique.setDescription(description);
        historique.setDateMouvement(LocalDateTime.now());

        // 3. Associe les entités optionnelles si elles sont fournies
        if (empruntId != null) {
            empruntRepository.findById(empruntId)
                    .ifPresent(historique::setEmprunt);
        }

        if (livreId != null) {
            livreRepository.findById(livreId)
                    .ifPresent(historique::setLivre);
        }

        if (reservationId != null) {
            reservationRepository.findById(reservationId)
                    .ifPresent(historique::setReservation);
        }

        return historiqueRepository.save(historique);
    }

    // Raccourcis pour les cas les plus fréquents

    // Enregistre un emprunt
    public void enregistrerEmprunt(
            Integer utilisateurId,
            Integer empruntId,
            Integer livreId) {
        enregistrer(
                utilisateurId,
                "EMPRUNT",
                "Emprunt du livre id=" + livreId,
                empruntId,
                livreId,
                null);
    }

    // Enregistre un retour
    public void enregistrerRetour(
            Integer utilisateurId,
            Integer empruntId,
            Integer livreId) {
        enregistrer(
                utilisateurId,
                "RETOUR",
                "Retour du livre id=" + livreId,
                empruntId,
                livreId,
                null);
    }

    // Enregistre une réservation
    public void enregistrerReservation(
            Integer utilisateurId,
            Integer reservationId,
            Integer livreId) {
        enregistrer(
                utilisateurId,
                "RESERVATION",
                "Réservation du livre id=" + livreId,
                null,
                livreId,
                reservationId);
    }

    // Enregistre une connexion
    public void enregistrerConnexion(Integer utilisateurId) {
        enregistrer(
                utilisateurId,
                "CONNEXION",
                "Connexion de l'utilisateur",
                null,
                null,
                null);
    }

    // Enregistre un paiement
    public void enregistrerPaiement(
            Integer utilisateurId,
            String description) {
        enregistrer(
                utilisateurId,
                "PAIEMENT",
                description,
                null,
                null,
                null);
    }
}