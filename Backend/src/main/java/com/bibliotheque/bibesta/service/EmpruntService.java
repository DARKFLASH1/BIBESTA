package com.bibliotheque.bibesta.service;

import com.bibliotheque.bibesta.exception.BusinessException;
import com.bibliotheque.bibesta.exception.ConflictException;
import com.bibliotheque.bibesta.exception.ResourceNotFoundException;
import com.bibliotheque.bibesta.model.*;
import com.bibliotheque.bibesta.model.Emprunt.Statut;
import com.bibliotheque.bibesta.model.Exemplaire.StatutDisponibilite;
import com.bibliotheque.bibesta.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import com.bibliotheque.bibesta.service.AmendeService;
import com.bibliotheque.bibesta.service.ReservationService;
import com.bibliotheque.bibesta.service.HistoriqueService;
import com.bibliotheque.bibesta.service.AbonnementService;
import java.time.temporal.ChronoUnit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EmpruntService {

        private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(EmpruntService.class);

        private final EmpruntRepository empruntRepository;
        private final UtilisateurRepository utilisateurRepository;
        private final ExemplaireRepository exemplaireRepository;
        private final NotificationService notificationService;
        private final AmendeService amendeService;
        private final ReservationService reservationService;
        private final HistoriqueService historiqueService;
        private final AbonnementService abonnementService;
        private final AmendeRepository amendeRepository;
        // NotificationService : on envoie des notifications automatiques

        // Retourne une PAGE de tous les emprunts (GET /emprunts).
        // P2.3 : la table emprunt croît indéfiniment — on ne matérialise plus
        // jamais la liste complète en mémoire.
        public Page<Emprunt> findAll(Pageable pageable) {
                return empruntRepository.findAll(pageable);
        }

        // Retourne un emprunt par son id
        public Optional<Emprunt> findById(Integer id) {
                return empruntRepository.findById(id);
        }

        // Retourne une PAGE des emprunts d'un utilisateur
        // (GET /emprunts/utilisateur/{id}).
        public Page<Emprunt> findByUtilisateurId(Integer utilisateurId, Pageable pageable) {
                return empruntRepository.findByUtilisateurId(utilisateurId, pageable);
        }

        // Retourne une PAGE des emprunts en cours d'un utilisateur
        // (GET /emprunts/utilisateur/{id}/en-cours).
        public Page<Emprunt> findEnCoursByUtilisateurId(
                        Integer utilisateurId,
                        Pageable pageable) {
                return empruntRepository.findByUtilisateurIdAndStatut(
                                utilisateurId,
                                Statut.EN_COURS,
                                pageable);
        }

        // Retourne une PAGE de tous les emprunts en retard
        // (GET /emprunts/en-retard).
        public Page<Emprunt> findEnRetard(Pageable pageable) {
                return empruntRepository.findByStatutAndDateRetourPrevueBefore(
                                Statut.EN_COURS,
                                LocalDate.now(),
                                pageable);
        }

        // Liste (non paginée) des emprunts en retard, à usage INTERNE :
        // seul le traitement par lot quotidien (mettreAJourRetards) en a besoin,
        // et il doit de toute façon parcourir l'intégralité des retards.
        // Jamais exposée par un contrôleur.
        private List<Emprunt> listerEmpruntsEnRetard() {
                return empruntRepository.findByStatutAndDateRetourPrevueBefore(
                                Statut.EN_COURS,
                                LocalDate.now());
        }

        // CRÉER UN EMPRUNT
        @Transactional
        public Emprunt creerEmprunt(Integer utilisateurId, Integer exemplaireId) {

                // 1. Vérifie que l'utilisateur existe
                Utilisateur utilisateur = utilisateurRepository.findById(utilisateurId)
                                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur non trouvé"));

                // 1.1 Vérifie que le compte est ACTIF (RG5)
                if (utilisateur.getStatut() != Utilisateur.Statut.ACTIF) {
                        throw new BusinessException(
                                        "Ce compte est " + utilisateur.getStatut().name().toLowerCase() +
                                                        ". Il ne peut pas emprunter.");
                }

                // 2. Vérifie que l'exemplaire existe
                // Verrou pessimiste : 2 bibliothécaires ne peuvent pas emprunter le
                // même exemplaire en même temps (la 2e requête attend la 1re et
                // voit alors l'état déjà passé à EMPRUNTE).
                Exemplaire exemplaire = exemplaireRepository.findByIdVerrouille(exemplaireId)
                                .orElseThrow(() -> new ResourceNotFoundException("Exemplaire non trouvé"));

                // 3. Vérifie que l'exemplaire est disponible
                if (exemplaire.getStatutDisponibilite() != StatutDisponibilite.DISPONIBLE) {
                        throw new BusinessException(
                                        "Cet exemplaire n'est pas disponible : " + exemplaire.getStatutDisponibilite());
                }

                // 4. Vérifie que l'exemplaire n'est pas déjà emprunté
                if (empruntRepository.existsByExemplaireIdAndStatut(
                                exemplaireId, Statut.EN_COURS)) {
                        throw new BusinessException(
                                        "Cet exemplaire est déjà en cours d'emprunt");
                }

                // 5. Vérifie que l'utilisateur a un abonnement actif et payé (RG2)
                if (!abonnementService.hasAbonnementActif(utilisateurId)) {
                        throw new BusinessException(
                                        "L'utilisateur doit avoir un abonnement actif et payé pour emprunter");
                }

                // 6. Vérifie que l'utilisateur n'a pas d'amende impayée (RG3)
                List<Amende> amendesImpayees = amendeRepository
                                .findByEmpruntUtilisateurIdAndStatut(
                                                utilisateurId,
                                                Amende.Statut.EN_ATTENTE);
                if (!amendesImpayees.isEmpty()) {
                        throw new BusinessException(
                                        "L'utilisateur a des amendes impayées. Veuillez les régler avant d'emprunter.");
                }

                // 7. Vérifie le quota d'emprunts simultanés (RG4)
                // Quota par rôle : PUBLIC=3, ETUDIANT=5, ENSEIGNANT=10, BIBLIOTHECAIRE=10
                int quota = switch (utilisateur.getRole()) {
                        case PUBLIC -> 3;
                        case ETUDIANT -> 5;
                        case ENSEIGNANT -> 10;
                        case BIBLIOTHECAIRE -> 10;
                };
                long empruntsEnCours = empruntRepository
                                .findByUtilisateurIdAndStatut(utilisateurId, Statut.EN_COURS)
                                .size();
                if (empruntsEnCours >= quota) {
                        throw new BusinessException(
                                        "Quota d'emprunts simultanés atteint (" + quota + "). " +
                                                        "Veuillez retourner un livre avant d'en emprunter un nouveau.");
                }

                // 8. Crée l'emprunt
                Emprunt emprunt = new Emprunt();
                emprunt.setUtilisateur(utilisateur);
                emprunt.setExemplaire(exemplaire);
                emprunt.setDateDebut(LocalDate.now());
                emprunt.setDateRetourPrevue(LocalDate.now().plusDays(14));
                emprunt.setStatut(Statut.EN_COURS);

                // 9. Change la disponibilité de l'exemplaire → EMPRUNTE
                exemplaire.setStatutDisponibilite(StatutDisponibilite.EMPRUNTE);
                exemplaireRepository.save(exemplaire);

                // 10. Sauvegarde l'emprunt
                Emprunt saved = empruntRepository.save(emprunt);

                // 11. Enregistre dans l'historique
                historiqueService.enregistrerEmprunt(
                                utilisateurId,
                                saved.getId(),
                                exemplaire.getLivre().getId());

                // 12. Notification de confirmation
                notificationService.creer(
                                utilisateurId,
                                "EMPRUNT",
                                "Vous avez emprunté '" + exemplaire.getLivre().getTitre() +
                                                "'. Date de retour prévue : " + emprunt.getDateRetourPrevue());

                return saved;
        }

        // ENREGISTRER UN RETOUR
        @Transactional
        public Emprunt enregistrerRetour(Integer empruntId) {

                // 1. Vérifie que l'emprunt existe
                Emprunt emprunt = empruntRepository.findById(empruntId)
                                .orElseThrow(() -> new ResourceNotFoundException("Emprunt non trouvé"));

                // 2. Vérifie que l'emprunt est EN_COURS
                if (emprunt.getStatut() != Statut.EN_COURS &&
                                emprunt.getStatut() != Statut.EN_RETARD) {
                        throw new BusinessException(
                                        "Cet emprunt est déjà clôturé : " + emprunt.getStatut());
                }

                // 3. Enregistre la date de retour réelle
                emprunt.setDateRetourReelle(LocalDate.now());
                emprunt.setStatut(Statut.RETOURNE);

                // 4. Remet l'exemplaire → DISPONIBLE
                Exemplaire exemplaire = emprunt.getExemplaire();
                exemplaire.setStatutDisponibilite(StatutDisponibilite.DISPONIBLE);
                exemplaireRepository.save(exemplaire);

                // 5. Sauvegarde l'emprunt
                Emprunt saved = empruntRepository.save(emprunt);

                // 6. Vérifie s'il y a un retard
                long joursRetard = ChronoUnit.DAYS.between(
                                emprunt.getDateRetourPrevue(),
                                LocalDate.now());

                if (joursRetard > 0) {
                        // Retard détecté → crée une amende automatiquement
                        try {
                                amendeService.creerAmende(empruntId);
                        } catch (ConflictException e) {
                                // Amende déjà existante pour cet emprunt → on ignore
                                log.warn("Amende déjà existante pour l'emprunt {} : {}", empruntId, e.getMessage());
                        }
                } else {
                        // Pas de retard → notification de retour normal
                        notificationService.creer(
                                        emprunt.getUtilisateur().getId(),
                                        "RETOUR",
                                        "Retour enregistré avec succès. Merci !");
                }

                // 7. Vérifie s'il y a une réservation en attente pour ce livre
                Integer livreId = exemplaire.getLivre().getId();
                reservationService.confirmerReservationsSiDisponible(livreId);

                // 8. Enregistre dans l'historique
                historiqueService.enregistrerRetour(
                                emprunt.getUtilisateur().getId(),
                                empruntId,
                                livreId);

                return saved;
        }

        // METTRE À JOUR LES EMPRUNTS EN RETARD
        // Cette méthode sera appelée automatiquement chaque jour
        @Transactional
        public void mettreAJourRetards() {

                List<Emprunt> enRetard = listerEmpruntsEnRetard();

                for (Emprunt emprunt : enRetard) {
                        // Change le statut → EN_RETARD
                        emprunt.setStatut(Statut.EN_RETARD);
                        empruntRepository.save(emprunt);

                        // Envoie une notification de retard
                        notificationService.creer(
                                        emprunt.getUtilisateur().getId(),
                                        "RETARD",
                                        "Votre emprunt est en retard ! " +
                                                        "Date limite dépassée : " + emprunt.getDateRetourPrevue());
                }
        }
        
        // Récupère les derniers emprunts triés par date décroissante
        public List<Emprunt> findRecent(int size) {
                return empruntRepository.findTopByOrderByDateDebutDesc(
                        org.springframework.data.domain.PageRequest.of(0, size));
        }
}