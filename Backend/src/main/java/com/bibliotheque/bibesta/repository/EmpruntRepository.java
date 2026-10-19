package com.bibliotheque.bibesta.repository;

import com.bibliotheque.bibesta.model.Emprunt;
import com.bibliotheque.bibesta.model.Emprunt.Statut;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface EmpruntRepository extends JpaRepository<Emprunt, Integer> {

        // ── Fetch joins : chargement eagerly des relations lazy nécessaires ───
        // Evite les N+1 pour les listes sérialisées par Jackson (EmpruntResponse
        // lit e.getUtilisateur(), e.getExemplaire().getLivre()). Les appels
        // @EntityGraph déclenchent des LEFT JOIN  en une seule requête SQL
        // au lieu d'une requête par ligne × relation.
        @EntityGraph(attributePaths = {"utilisateur", "exemplaire", "exemplaire.livre"})
        List<Emprunt> findAll();

        // P2.3 : liste paginée. Graphe *ToOne uniquement → LIMIT/OFFSET appliqué
        // côté SQL (pas de pagination en mémoire). Le count query généré par
        // Spring Data n'embarque pas le graphe (1 SELECT COUNT léger).
        @Override
        @EntityGraph(attributePaths = {"utilisateur", "exemplaire", "exemplaire.livre"})
        Page<Emprunt> findAll(Pageable pageable);

        @Override
        @EntityGraph(attributePaths = {"utilisateur", "exemplaire", "exemplaire.livre"})
        Optional<Emprunt> findById(Integer id);

        // P2.3 : filtres paginés supplémentaires fournis par l'audit base de
        // données (les variantes utilisateur / retard ont été ajoutées côté
        // backend-developer, on ne les duplique pas).
        @EntityGraph(attributePaths = {"utilisateur", "exemplaire", "exemplaire.livre"})
        Page<Emprunt> findByStatut(Statut statut, Pageable pageable);

        @EntityGraph(attributePaths = {"utilisateur", "exemplaire", "exemplaire.livre"})
        List<Emprunt> findByUtilisateurId(Integer utilisateurId);

        // P2.3 : variante paginée (GET /emprunts/utilisateur/{id}?page=0&size=10).
        // Le graphe ne contient que des associations *ToOne → Hibernate applique
        // LIMIT/OFFSET côté SQL (aucune pagination en mémoire) et Spring Data
        // génère un COUNT léger pour totalElements (le graphe n'est pas reporté
        // sur la requête de comptage).
        @EntityGraph(attributePaths = {"utilisateur", "exemplaire", "exemplaire.livre"})
        Page<Emprunt> findByUtilisateurId(Integer utilisateurId, Pageable pageable);

        @EntityGraph(attributePaths = {"utilisateur", "exemplaire", "exemplaire.livre"})
        List<Emprunt> findByUtilisateurIdAndStatut(
                        Integer utilisateurId,
                        Statut statut);

        // P2.3 : emprunts en cours d'un utilisateur, paginés
        // (GET /emprunts/utilisateur/{id}/en-cours).
        @EntityGraph(attributePaths = {"utilisateur", "exemplaire", "exemplaire.livre"})
        Page<Emprunt> findByUtilisateurIdAndStatut(
                        Integer utilisateurId,
                        Statut statut,
                        Pageable pageable);

        @EntityGraph(attributePaths = {"utilisateur", "exemplaire", "exemplaire.livre"})
        List<Emprunt> findByStatut(Statut statut);

        @EntityGraph(attributePaths = {"utilisateur", "exemplaire", "exemplaire.livre"})
        List<Emprunt> findByStatutAndDateRetourPrevueBefore(
                        Statut statut,
                        LocalDate date);

        // P2.3 : emprunts en retard paginés (GET /emprunts/en-retard).
        // Table à croissance non bornée : c'est le cas d'usage prioritaire de la
        // pagination (une bibliothèque accumule les retards sur des années).
        @EntityGraph(attributePaths = {"utilisateur", "exemplaire", "exemplaire.livre"})
        Page<Emprunt> findByStatutAndDateRetourPrevueBefore(
                        Statut statut,
                        LocalDate date,
                        Pageable pageable);

        // Vérifie si un exemplaire est actuellement emprunté
        boolean existsByExemplaireIdAndStatut(
                        Integer exemplaireId,
                        Statut statut);

        // ── Requête unique : existe-t-il un emprunt EN_COURS pour ce livre ? ─
        // Remplace la boucle N+1 dans LivreService.isLivreEmprunte.
        @Query("SELECT COUNT(e) > 0 FROM Emprunt e "
                        + "JOIN e.exemplaire x "
                        + "WHERE x.livre.id = :livreId AND e.statut = :statut")
        boolean existsByLivreIdAndStatut(
                        @Param("livreId") Integer livreId,
                        @Param("statut") Statut statut);

        // Compte les emprunts par statut (raccourci plus léger que
        // findByStatut().size())
        long countByStatut(Statut statut);
        
        // Récupère les derniers emprunts triés par date décroissante
        // JOIN FETCH = charge utilisateur + exemplaire.livre dans la même requête
        // (au lieu d'une requête par emprunt × relation = N+1).
        @Query("SELECT e FROM Emprunt e "
                + "JOIN FETCH e.utilisateur u "
                + "JOIN FETCH e.exemplaire x "
                + "JOIN FETCH x.livre l "
                + "ORDER BY e.dateDebut DESC")
        List<Emprunt> findTopByOrderByDateDebutDesc(Pageable pageable);

        // ── Agrégations JPQL (StatistiqueService) ─────────────────────────────
        // Groupe par mois les emprunts démarrés depuis une date donnée.
        // Renvoie des lignes [year (int), month (int), count (long)].
        // Fonctionne sur H2 (tests) et MySQL (prod) grâce à YEAR()/MONTH() standards.
        @Query("SELECT YEAR(e.dateDebut), MONTH(e.dateDebut), COUNT(e) "
                + "FROM Emprunt e "
                + "WHERE e.dateDebut >= :debut "
                + "GROUP BY YEAR(e.dateDebut), MONTH(e.dateDebut)")
        List<Object[]> countEmpruntsParMois(
                @Param("debut") LocalDate debut);

        // Top 5 des titres les plus empruntés (tous statuts confondus).
        // Pageable permet de borner avec setMaxResults(5) → top 5.
        @Query("SELECT l.titre, COUNT(e) FROM Emprunt e "
                + "JOIN e.exemplaire x "
                + "JOIN x.livre l "
                + "GROUP BY l.titre "
                + "ORDER BY COUNT(e) DESC")
        List<Object[]> findTopLivresEmpruntes(Pageable pageable);
}