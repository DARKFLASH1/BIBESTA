package com.bibliotheque.bibesta.service;

import com.bibliotheque.bibesta.exception.BusinessException;
import com.bibliotheque.bibesta.exception.ResourceNotFoundException;
import com.bibliotheque.bibesta.model.*;
import com.bibliotheque.bibesta.model.Paiement.Statut;
import com.bibliotheque.bibesta.model.Abonnement.StatutPaiement;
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
public class PaiementService {

        private final PaiementRepository paiementRepository;
        private final AbonnementRepository abonnementRepository;
        private final AmendeRepository amendeRepository;
        private final NotificationService notificationService;
        private final AmendeService amendeService;
        private final HistoriqueService historiqueService;

        // Retourne une PAGE de tous les paiements (GET /paiements).
        public Page<Paiement> findAll(Pageable pageable) {
                return paiementRepository.findAll(pageable);
        }

        // Un paiement par id
        public Optional<Paiement> findById(Integer id) {
                return paiementRepository.findById(id);
        }

        // Retourne une PAGE de tous les paiements d'un utilisateur
        // (abonnements + amendes) — GET /paiements/utilisateur/{id}.
        public Page<Paiement> findByUtilisateurId(Integer utilisateurId, Pageable pageable) {
                return paiementRepository.findAllByUtilisateurId(utilisateurId, pageable);
                // Avant : findByAbonnementUtilisateurId() — ne retournait que les paiements
                // d'abonnements
        }

        // PAYER UN ABONNEMENT
        @Transactional
        public Paiement payerAbonnement(
                        Integer abonnementId,
                        String methodePaiement) {

                // 1. Vérifie que l'abonnement existe
                Abonnement abonnement = abonnementRepository.findById(abonnementId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Abonnement non trouvé"));

                // 2. Vérifie que l'abonnement n'est pas déjà payé
                if (abonnement.getStatutPaiement() == StatutPaiement.PAYE) {
                        throw new BusinessException(
                                        "Cet abonnement est déjà payé");
                }

                // 3. Crée le paiement
                // RÈGLE : abonnement renseigné, amende = null
                Paiement paiement = new Paiement();
                paiement.setAbonnement(abonnement);
                paiement.setAmende(null); // jamais les deux à la fois
                paiement.setMontant(abonnement.getMontant());
                paiement.setDatePaiement(LocalDate.now());
                paiement.setMethodePaiement(Paiement.MethodePaiement.valueOf(methodePaiement));
                paiement.setStatut(Statut.EFFECTUE);

                // 4. Met à jour le statut de l'abonnement → PAYE
                abonnement.setStatutPaiement(StatutPaiement.PAYE);
                abonnementRepository.save(abonnement);

                Paiement saved = paiementRepository.save(paiement);
                // Enregistre dans l'historique
                historiqueService.enregistrerPaiement(
                                abonnement.getUtilisateur().getId(),
                                "Paiement abonnement : " + abonnement.getMontant() + " FCFA");
                // 5. Notifie l'utilisateur
                notificationService.creer(
                                abonnement.getUtilisateur().getId(),
                                "PAIEMENT",
                                "Votre abonnement a été payé avec succès. " +
                                                "Montant : " + abonnement.getMontant() + " FCFA. " +
                                                "Valable jusqu'au : " + abonnement.getDateFin());

                return saved;
        }

        // PAYER UNE AMENDE
        @Transactional
        public Paiement payerAmende(
                        Integer amendeId,
                        String methodePaiement) {

                // 1. Vérifie que l'amende existe
                Amende amende = amendeRepository.findById(amendeId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Amende non trouvée"));

                // 2. Vérifie que l'amende n'est pas déjà payée
                if (paiementRepository.existsByAmendeId(amendeId)) {
                        throw new BusinessException(
                                        "Cette amende a déjà été payée");
                }

                // 3. Vérifie que l'amende n'est pas annulée
                if (amende.getStatut() == Amende.Statut.ANNULEE) {
                        throw new BusinessException(
                                        "Impossible de payer une amende annulée");
                }

                // 4. Crée le paiement
                // RÈGLE : amende renseignée, abonnement = null
                Paiement paiement = new Paiement();
                paiement.setAmende(amende);
                paiement.setAbonnement(null); // jamais les deux à la fois
                paiement.setMontant(amende.getMontant());
                paiement.setDatePaiement(LocalDate.now());
                paiement.setMethodePaiement(Paiement.MethodePaiement.valueOf(methodePaiement));
                paiement.setStatut(Statut.EFFECTUE);

                // 5. Marque l'amende comme payée
                amendeService.marquerPayee(amendeId);

                return paiementRepository.save(paiement);
        }

        // ANNULER UN PAIEMENT
        @Transactional
        public Paiement annuler(Integer paiementId) {

                Paiement paiement = paiementRepository.findById(paiementId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Paiement non trouvé"));

                if (paiement.getStatut() != Statut.EFFECTUE) {
                        throw new BusinessException(
                                        "Impossible d'annuler ce paiement : "
                                                        + paiement.getStatut());
                }

                paiement.setStatut(Statut.ANNULE);
                Paiement annule = paiementRepository.save(paiement);

                // Si le paiement finançait un abonnement, on revient à EN_ATTENTE
                // (sauf si un autre paiement EFFECTUE subsiste pour le même abonnement)
                if (paiement.getAbonnement() != null) {
                        Abonnement abonnement = paiement.getAbonnement();
                        boolean autrePaiementEffectue = paiementRepository
                                        .findByAbonnementId(abonnement.getId())
                                        .stream()
                                        .anyMatch(p -> !p.getId().equals(paiementId)
                                                        && p.getStatut() == Statut.EFFECTUE);
                        if (!autrePaiementEffectue
                                        && abonnement.getStatutPaiement() == StatutPaiement.PAYE) {
                                abonnement.setStatutPaiement(StatutPaiement.EN_ATTENTE);
                                abonnementRepository.save(abonnement);
                        }
                }

                // Si le paiement finançait une amende, on la remet en attente
                // (sauf si un autre paiement EFFECTUE subsiste pour la même amende)
                if (paiement.getAmende() != null) {
                        Amende amende = paiement.getAmende();
                        boolean autrePaiementEffectue = paiementRepository
                                        .findByAmendeId(amende.getId())
                                        .stream()
                                        .anyMatch(p -> !p.getId().equals(paiementId)
                                                        && p.getStatut() == Statut.EFFECTUE);
                        if (!autrePaiementEffectue
                                        && amende.getStatut() == Amende.Statut.PAYEE) {
                                amende.setStatut(Amende.Statut.EN_ATTENTE);
                                amendeRepository.save(amende);
                        }
                }

                return annule;
        }
}