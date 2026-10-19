package com.bibliotheque.bibesta.service;

import com.bibliotheque.bibesta.exception.BusinessException;
import com.bibliotheque.bibesta.exception.ResourceNotFoundException;
import com.bibliotheque.bibesta.model.*;
import com.bibliotheque.bibesta.model.Reservation.Statut;
import com.bibliotheque.bibesta.model.Exemplaire.StatutDisponibilite;
import com.bibliotheque.bibesta.model.Exemplaire.StatutDisponibilite;
import com.bibliotheque.bibesta.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReservationService {

        private final ReservationRepository reservationRepository;
        private final UtilisateurRepository utilisateurRepository;
        private final LivreRepository livreRepository;
        private final ExemplaireRepository exemplaireRepository;
        private final NotificationService notificationService;
        private final HistoriqueService historiqueService;

        // Retourne une PAGE de toutes les réservations (GET /reservations).
        public Page<Reservation> findAll(Pageable pageable) {
                return reservationRepository.findAll(pageable);
        }

        // Une réservation par id
        public Optional<Reservation> findById(Integer id) {
                return reservationRepository.findById(id);
        }

        // Retourne une PAGE des réservations d'un utilisateur
        // (GET /reservations/utilisateur/{id}).
        public Page<Reservation> findByUtilisateurId(Integer utilisateurId, Pageable pageable) {
                return reservationRepository.findByUtilisateurId(utilisateurId, pageable);
        }

        // Retourne une PAGE des réservations EN_ATTENTE d'un utilisateur
        // (GET /reservations/utilisateur/{id}/en-attente).
        public Page<Reservation> findEnAttenteByUtilisateurId(
                        Integer utilisateurId,
                        Pageable pageable) {
                return reservationRepository.findByUtilisateurIdAndStatut(
                                utilisateurId,
                                Statut.EN_ATTENTE,
                                pageable);
        }

        // CRÉER UNE RÉSERVATION
        @Transactional
        public Reservation creerReservation(Integer utilisateurId, Integer livreId) {

                // 1. Vérifie que l'utilisateur existe
                Utilisateur utilisateur = utilisateurRepository.findById(utilisateurId)
                                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur non trouvé"));

                // 1.1 Vérifie que le compte est ACTIF (RG5)
                if (utilisateur.getStatut() != Utilisateur.Statut.ACTIF) {
                        throw new BusinessException(
                                        "Ce compte est " + utilisateur.getStatut().name().toLowerCase() +
                                                        ". Il ne peut pas réserver.");
                }

                // 2. Vérifie que le livre existe
                Livre livre = livreRepository.findById(livreId)
                                .orElseThrow(() -> new ResourceNotFoundException("Livre non trouvé"));

                // 3. Vérifie que l'utilisateur n'a pas déjà réservé ce livre
                if (reservationRepository.existsByUtilisateurIdAndLivreIdAndStatut(
                                utilisateurId, livreId, Statut.EN_ATTENTE)) {
                        throw new BusinessException(
                                        "Vous avez déjà une réservation en attente pour ce livre");
                }

                // 4. Crée la réservation
                Reservation reservation = new Reservation();
                reservation.setUtilisateur(utilisateur);
                reservation.setLivre(livre);
                reservation.setDateReservation(LocalDate.now());
                reservation.setStatut(Statut.EN_ATTENTE);

                Reservation saved = reservationRepository.save(reservation);

                // 5. Notification de confirmation (une seule fois)
                notificationService.creer(
                                utilisateurId,
                                "RESERVATION",
                                "Votre réservation pour '" + livre.getTitre() +
                                                "' est enregistrée. Nous vous préviendrons dès qu'un exemplaire est disponible.");

                // Enregistre dans l'historique
                historiqueService.enregistrerReservation(
                                utilisateurId,
                                saved.getId(),
                                livreId);

                return saved;
        }

        // CONFIRMER UNE RÉSERVATION
        // Appelée automatiquement quand un exemplaire devient disponible
        @Transactional
        public void confirmerReservationsSiDisponible(Integer livreId) {

                // Cherche les exemplaires disponibles du livre
                List<Exemplaire> disponibles = exemplaireRepository
                                .findByLivreIdAndStatutDisponibilite(livreId, StatutDisponibilite.DISPONIBLE);

                if (disponibles.isEmpty()) {
                        // Pas d'exemplaire disponible → on ne fait rien
                        return;
                }

                // Cherche la première réservation EN_ATTENTE pour ce livre
                // Triée par date de réservation (FIFO - premier arrivé, premier servi)
                List<Reservation> enAttente = reservationRepository
                                .findByLivreIdAndStatutOrderByDateReservationAsc(livreId, Statut.EN_ATTENTE);

                if (enAttente.isEmpty()) {
                        // Personne n'attend ce livre
                        return;
                }

                // Confirme la première réservation en attente
                Reservation premiere = enAttente.get(0);
                premiere.setStatut(Statut.CONFIRMEE);
                premiere.setDateConfirmation(LocalDate.now());
                reservationRepository.save(premiere);

                // Verrouille l'exemplaire disponible → RESERVE
                // pour que personne d'autre ne puisse l'emprunter entre-temps
                Exemplaire exemplaire = disponibles.get(0);
                exemplaire.setStatutDisponibilite(StatutDisponibilite.RESERVE);
                exemplaireRepository.save(exemplaire);

                // Notifie l'utilisateur
                notificationService.creer(
                                premiere.getUtilisateur().getId(),
                                "RESERVATION_DISPONIBLE",
                                "Bonne nouvelle ! Le livre '" + premiere.getLivre().getTitre() +
                                                "' est disponible. Venez le récupérer dans les 48h.");
        }

        // EXPIRER LES RÉSERVATIONS CONFIRMÉES NON RETIRÉES APRÈS 48H
        // Appelée automatiquement chaque jour par ScheduledTasks
        @Transactional
        public void expirerReservationsConfirmees() {

                // Trouve toutes les réservations confirmées
                List<Reservation> confirmees = reservationRepository.findByStatut(Statut.CONFIRMEE);

                for (Reservation reservation : confirmees) {
                        // Si la réservation a plus de 48h (2 jours) → elle expire
                        if (reservation.getDateConfirmation() == null)
                                continue;

                        if (reservation.getDateConfirmation().plusDays(2).isBefore(LocalDate.now())) {
                                reservation.setStatut(Statut.ANNULEE);
                                reservationRepository.save(reservation);

                                // Libère le nombre d'exemplaires correspondant au nombre de
                                // réservations CONFIRMEE encore actives (1 réservation
                                // CONFIRMEE = 1 exemplaire RESERVE).
                                Integer livreId = reservation.getLivre().getId();
                                long confirmationsRestantes = reservationRepository
                                                .countByLivreIdAndStatut(livreId, Statut.CONFIRMEE);
                                List<Exemplaire> reserves = exemplaireRepository
                                                .findByLivreIdAndStatutDisponibilite(
                                                                livreId,
                                                                StatutDisponibilite.RESERVE);
                                int aLiberer = (int) Math.min(confirmationsRestantes, reserves.size());
                                for (int i = 0; i < aLiberer; i++) {
                                        Exemplaire ex = reserves.get(i);
                                        ex.setStatutDisponibilite(StatutDisponibilite.DISPONIBLE);
                                        exemplaireRepository.save(ex);
                                }

                                // Notifie l'utilisateur
                                notificationService.creer(
                                                reservation.getUtilisateur().getId(),
                                                "RESERVATION_EXPIREE",
                                                "Votre réservation pour '" + reservation.getLivre().getTitre() +
                                                                "' a expiré. Vous ne l'avez pas récupérée dans les 48h.");

                                // Relance la confirmation pour le lecteur suivant
                                confirmerReservationsSiDisponible(reservation.getLivre().getId());
                        }
                }
        }

        // ANNULER UNE RÉSERVATION
        @Transactional
        public Reservation annuler(Integer reservationId) {

                Reservation reservation = reservationRepository.findById(reservationId)
                                .orElseThrow(() -> new ResourceNotFoundException("Réservation non trouvée"));

                if (reservation.getStatut() == Statut.ANNULEE) {
                        throw new BusinessException("Cette réservation est déjà annulée");
                }

                boolean etaitConfirmee = reservation.getStatut() == Statut.CONFIRMEE;

                reservation.setStatut(Statut.ANNULEE);

                // Si la réservation était CONFIRMEE, l'exemplaire réservé est
                // libéré avant de relancer la file (P2.3)
                if (etaitConfirmee) {
                        Integer livreId = reservation.getLivre().getId();
                        List<Exemplaire> reserves = exemplaireRepository
                                        .findByLivreIdAndStatutDisponibilite(
                                                        livreId,
                                                        StatutDisponibilite.RESERVE);
                        if (!reserves.isEmpty()) {
                                Exemplaire ex = reserves.get(0);
                                ex.setStatutDisponibilite(StatutDisponibilite.DISPONIBLE);
                                exemplaireRepository.save(ex);
                        }

                        Reservation saved = reservationRepository.save(reservation);

                        notificationService.creer(
                                        reservation.getUtilisateur().getId(),
                                        "ANNULATION",
                                        "Votre réservation pour '" +
                                                        reservation.getLivre().getTitre() + "' a été annulée.");

                        // Relance la confirmation pour le lecteur suivant dans la file
                        confirmerReservationsSiDisponible(livreId);
                        return saved;
                }

                // Réservation EN_ATTENTE : annulation simple
                notificationService.creer(
                                reservation.getUtilisateur().getId(),
                                "ANNULATION",
                                "Votre réservation pour '" +
                                                reservation.getLivre().getTitre() + "' a été annulée.");

                return reservationRepository.save(reservation);
        }
}