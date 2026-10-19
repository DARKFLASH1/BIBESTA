package com.bibliotheque.bibesta.repository;

import com.bibliotheque.bibesta.model.Reservation;
import com.bibliotheque.bibesta.model.Reservation.Statut;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface ReservationRepository extends JpaRepository<Reservation, Integer> {

        // ── Fetch joins : charger utilisateur + livre en une requête ─────────
        // Mapper.toReservationResponse lit r.getUtilisateur() et r.getLivre() :
        // sans ça, une requête SQL par ligne serait nécessaire (N+1).
        @EntityGraph(attributePaths = {"utilisateur", "livre"})
        List<Reservation> findAll();

        // P2.3 : liste paginée — graphe *ToOne (pagination SQL sûre).
        @Override
        @EntityGraph(attributePaths = {"utilisateur", "livre"})
        Page<Reservation> findAll(Pageable pageable);

        @EntityGraph(attributePaths = {"utilisateur", "livre"})
        Page<Reservation> findByUtilisateurId(Integer utilisateurId, Pageable pageable);

        @EntityGraph(attributePaths = {"utilisateur", "livre"})
        Page<Reservation> findByStatut(Statut statut, Pageable pageable);

        @Override
        @EntityGraph(attributePaths = {"utilisateur", "livre"})
        Optional<Reservation> findById(Integer id);

        // ── P2.3 : variantes paginées (écrans de liste) ────────────────────
        @EntityGraph(attributePaths = {"utilisateur", "livre"})
        Page<Reservation> findByLivreId(Integer livreId, Pageable pageable);

        @EntityGraph(attributePaths = {"utilisateur", "livre"})
        Page<Reservation> findByLivreIdAndStatut(
                        Integer livreId,
                        Statut statut,
                        Pageable pageable);

        // File d'attente FIFO d'un livre, paginée (aligné sur
        // idx_reservation_livre_statut_date).
        @EntityGraph(attributePaths = {"utilisateur", "livre"})
        Page<Reservation> findByLivreIdAndStatutOrderByDateReservationAsc(
                        Integer livreId,
                        Statut statut,
                        Pageable pageable);

        @EntityGraph(attributePaths = {"utilisateur", "livre"})
        List<Reservation> findByUtilisateurId(Integer utilisateurId);

        // P2.3 : réservations d'un utilisateur filtrées par statut, paginées
        // (GET /reservations/utilisateur/{id}/en-attente).
        @EntityGraph(attributePaths = {"utilisateur", "livre"})
        Page<Reservation> findByUtilisateurIdAndStatut(
                        Integer utilisateurId,
                        Statut statut,
                        Pageable pageable);

        @EntityGraph(attributePaths = {"utilisateur", "livre"})
        List<Reservation> findByUtilisateurIdAndStatut(
                        Integer utilisateurId,
                        Statut statut);

        @EntityGraph(attributePaths = {"utilisateur", "livre"})
        List<Reservation> findByLivreIdAndStatut(
                        Integer livreId,
                        Statut statut);

        @EntityGraph(attributePaths = {"utilisateur", "livre"})
        List<Reservation> findByLivreIdAndStatutOrderByDateReservationAsc(
                        Integer livreId,
                        Statut statut);

        // Vérifie si un utilisateur a déjà réservé ce livre
        boolean existsByUtilisateurIdAndLivreIdAndStatut(
                        Integer utilisateurId,
                        Integer livreId,
                        Statut statut);

        @EntityGraph(attributePaths = {"utilisateur", "livre"})
        List<Reservation> findByStatut(Statut statut);

        // Compte les réservations par statut
        long countByStatut(Statut statut);

        // Compte les réservations d'un livre par statut (1 réservation CONFIRMEE
        // = 1 exemplaire RESERVE → permet de ne libérer que le bon nombre
        // d'exemplaires lors d'une expiration/annulation).
        long countByLivreIdAndStatut(Integer livreId, Statut statut);
}