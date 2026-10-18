package com.bibliotheque.bibesta.service;

import com.bibliotheque.bibesta.dto.statistique.StatistiqueResponse;
import com.bibliotheque.bibesta.dto.statistique.StatistiqueResponse.EmpruntsParMois;
import com.bibliotheque.bibesta.dto.statistique.StatistiqueResponse.LivrePopulaire;
import com.bibliotheque.bibesta.model.Amende;
import com.bibliotheque.bibesta.model.Emprunt;
import com.bibliotheque.bibesta.model.Exemplaire.StatutDisponibilite;
import com.bibliotheque.bibesta.model.Reservation;
import com.bibliotheque.bibesta.model.Utilisateur;
import com.bibliotheque.bibesta.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.data.domain.PageRequest;

@Service
@RequiredArgsConstructor // Lombok génère le constructeur avec tous les "final" ci-dessous
public class StatistiqueService {

    // On injecte tous les repositories dont on a besoin, comme dans tes
    // autres services (EmpruntService, ReservationService...)
    private final LivreRepository livreRepository;
    private final ExemplaireRepository exemplaireRepository;
    private final EmpruntRepository empruntRepository;
    private final ReservationRepository reservationRepository;
    private final AmendeRepository amendeRepository;
    private final UtilisateurRepository utilisateurRepository;

    public StatistiqueResponse getDashboard() {

        return new StatistiqueResponse(
                // Livres & exemplaires
                // COUNT en base (1 requête) au lieu de charger tous les livres
                // en mémoire pour appeler .size().
                livreRepository.countByActifTrue(),
                exemplaireRepository.count(),
                exemplaireRepository.countByStatutDisponibilite(StatutDisponibilite.DISPONIBLE),
                exemplaireRepository.countByStatutDisponibilite(StatutDisponibilite.EMPRUNTE),
                exemplaireRepository.countByStatutDisponibilite(StatutDisponibilite.RESERVE),
                exemplaireRepository.countByStatutDisponibilite(StatutDisponibilite.EN_REPARATION),

                // Emprunts
                empruntRepository.countByStatut(Emprunt.Statut.EN_COURS),
                empruntRepository.countByStatut(Emprunt.Statut.EN_RETARD),
                empruntRepository.countByStatut(Emprunt.Statut.RETOURNE),

                // Réservations
                reservationRepository.countByStatut(Reservation.Statut.EN_ATTENTE),

                // Amendes
                amendeRepository.sommeMontantParStatut(Amende.Statut.EN_ATTENTE),
                amendeRepository.sommeMontantParStatut(Amende.Statut.PAYEE),

                // Utilisateurs actifs par rôle
                utilisateurRepository.countByRoleAndStatut(Utilisateur.Role.ETUDIANT, Utilisateur.Statut.ACTIF),
                utilisateurRepository.countByRoleAndStatut(Utilisateur.Role.ENSEIGNANT, Utilisateur.Statut.ACTIF),
                utilisateurRepository.countByRoleAndStatut(Utilisateur.Role.PUBLIC, Utilisateur.Statut.ACTIF),
                utilisateurRepository.countByRoleAndStatut(Utilisateur.Role.BIBLIOTHECAIRE, Utilisateur.Statut.ACTIF),

                // Graphiques
                calculerEmpruntsParMois(),
                calculerTopLivres());
    }

    // ── Graphique 1 : nombre d'emprunts démarrés, mois par mois ──────────
    private List<EmpruntsParMois> calculerEmpruntsParMois() {
        LocalDate ilYA6Mois = LocalDate.now().minusMonths(5).withDayOfMonth(1);

        // L'agrégation se fait en base (GROUP BY YEAR/MONTH) : une seule requête
        // SQL au lieu du chargement de TOUS les emprunts en mémoire.
        Map<String, Long> comptageParMois = empruntRepository
                .countEmpruntsParMois(ilYA6Mois)
                .stream()
                .collect(Collectors.toMap(
                        ligne -> ligne[0] + "-" + String.format("%02d", ((Number) ligne[1]).intValue()),
                        ligne -> ((Number) ligne[2]).longValue(),
                        Long::sum));

        // On force l'affichage des 6 derniers mois même s'il y a 0 emprunt
        // certains mois (sinon un mois sans emprunt disparaîtrait du graphique)
        return IntStream.range(0, 6)
                .mapToObj(i -> ilYA6Mois.plusMonths(i))
                .map(date -> new EmpruntsParMois(
                        libelleMois(date),
                        comptageParMois.getOrDefault(cleMois(date), 0L)))
                .toList();
    }

    // "2026-08" → utilisé comme clé de regroupement (unique et triable)
    private String cleMois(LocalDate date) {
        return date.getYear() + "-" + String.format("%02d", date.getMonthValue());
    }

    // "Août" → utilisé pour l'affichage dans le graphique
    private String libelleMois(LocalDate date) {
        return date.getMonth().getDisplayName(TextStyle.SHORT, Locale.FRENCH);
    }

    // ── Graphique 2 : les 5 livres les plus empruntés (tous statuts) ─────
    private List<LivrePopulaire> calculerTopLivres() {
        // Tri + limite(5) directement en SQL : plus de chargement en mémoire de
        // tous les emprunts pour les regrouper côté Java.
        return empruntRepository.findTopLivresEmpruntes(PageRequest.of(0, 5))
                .stream()
                .map(ligne -> new LivrePopulaire(
                        (String) ligne[0],
                        ((Number) ligne[1]).longValue()))
                .toList();
    }
}