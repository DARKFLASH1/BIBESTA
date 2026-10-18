package com.bibliotheque.bibesta.repository;

import com.bibliotheque.bibesta.model.Exemplaire;
import com.bibliotheque.bibesta.model.Exemplaire.StatutDisponibilite;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ExemplaireRepository extends JpaRepository<Exemplaire, Integer> {

        // ── Fetch join : l'exemplaire est sérialisé avec son livre ────────────
        // (frontend : e.livre.titre).
        @EntityGraph(attributePaths = "livre")
        List<Exemplaire> findAll();

        // P2.3 : liste paginée — graphe *ToOne (pagination SQL sûre).
        @Override
        @EntityGraph(attributePaths = "livre")
        Page<Exemplaire> findAll(Pageable pageable);

        @EntityGraph(attributePaths = "livre")
        Page<Exemplaire> findByLivreId(Integer livreId, Pageable pageable);

        // ── Comptage groupé des exemplaires disponibles par livre ─────────────
        // Utilisé pour construire LivreResponse.exemplairesDisponibles sans N+1 :
        // 1 seule requête pour N livres (GROUP BY), au lieu d'un COUNT par livre.
        // Remarque : Livre n'a volontairement PAS de collection @OneToMany
        // vers Exemplaire (relation unidirectionnelle) — c'est ce qui garantit
        // que la pagination de /livres reste faite en SQL.
        @Query("SELECT x.livre.id, COUNT(x) FROM Exemplaire x "
                        + "WHERE x.livre.id IN :livreIds AND x.statutDisponibilite = :statut "
                        + "GROUP BY x.livre.id")
        List<Object[]> countDisponiblesParLivreIds(
                        @Param("livreIds") Collection<Integer> livreIds,
                        @Param("statut") StatutDisponibilite statut);

        @Override
        @EntityGraph(attributePaths = "livre")
        Optional<Exemplaire> findById(Integer id);

        // Verrou pessimiste : sérialise l'emprunt d'un même exemplaire (TOCTOU).
        // Deux requêtes concurrentes sur le même exemplaire se mettent en file ;
        // la seconde voit l'état mis à jour par la première (PESSIMISTIC_WRITE).
        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("SELECT x FROM Exemplaire x WHERE x.id = :id")
        Optional<Exemplaire> findByIdVerrouille(@Param("id") Integer id);

        // Tous les exemplaires d'un livre
        // SELECT * FROM exemplaire WHERE livre_id = ?
        @EntityGraph(attributePaths = "livre")
        List<Exemplaire> findByLivreId(Integer livreId);

        // Tous les exemplaires disponibles d'un livre
        // SELECT * FROM exemplaire WHERE livre_id = ? AND statut_disponibilite =
        // 'DISPONIBLE'
        @EntityGraph(attributePaths = "livre")
        List<Exemplaire> findByLivreIdAndStatutDisponibilite(
                        Integer livreId, StatutDisponibilite statutDisponibilite);

        // Compte les exemplaires disponibles d'un livre
        long countByLivreIdAndStatutDisponibilite(
                        Integer livreId, StatutDisponibilite statutDisponibilite);

        // Tous les exemplaires par statut de disponibilité
        @EntityGraph(attributePaths = "livre")
        List<Exemplaire> findByStatutDisponibilite(StatutDisponibilite statutDisponibilite);

        // Compte les exemplaires par statut de disponibilité (toutes exemplaires
        // confondues)
        long countByStatutDisponibilite(StatutDisponibilite statutDisponibilite);
}