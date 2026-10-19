package com.bibliotheque.bibesta.repository;

import com.bibliotheque.bibesta.model.Historique;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface HistoriqueRepository extends JpaRepository<Historique, Integer> {

    // ── Graphe volontairement MINIMAL (P2.2 → DTOs) ─────────────────────────
    // GET /historique renvoie HistoriqueResponse, un DTO PLAT :
    // utilisateurId/empruntId/livreId/reservationId + nom, prénom, titre.
    // Seules les associations dont le Mapper lit un CHAMP — et pas seulement
    // l'identifiant — doivent donc être pré-chargées :
    //   • utilisateur → nom, prénom (affichage)
    //   • livre       → titre (affichage)
    // emprunt et reservation ne sont lus que par getId() : sur un proxy non
    // initialisé, getId() restitue l'identifiant déjà connu SANS SELECT
    // (prouvé par FetchPlanIntegrityTest#getId_sur_proxy_ne_declenche_pas_de_requete).
    //
    // Historiquement le graphe portait 9 chemins (emprunt.exemplaire.livre,
    // reservation.*) : héritage de la sérialisation directe de l'entité, qui
    // échouait en LazyInitializationException avec open-in-view=false.
    // Depuis le passage aux DTOs ces jointures sont 100 % inutiles
    // (≈7 jointures / ≈30 colonnes en moins par ligne sur un endpoint volumineux).
    // Régression couverte par FetchPlanIntegrityTest :
    //  - historique_graphe_minimal_sans_jointure_superflue (SQL émis)
    //  - historique_dto_serialisable_hors_transaction (aucune LIE)
    // ⚠️ Si un DTO expose un jour un CHAMP de emprunt / reservation (ex. une date
    // d'emprunt), il faudra rajouter le chemin correspondant ici, sinon
    // LazyInitializationException en production (open-in-view=false).
    @EntityGraph(attributePaths = {"utilisateur", "livre"})
    List<Historique> findAll();

    @Override
    @EntityGraph(attributePaths = {"utilisateur", "livre"})
    Optional<Historique> findById(Integer id);

    // P2.3 : liste paginée de l'historique. Le graphe ne contient que des
    // associations *ToOne : Hibernate peut donc appliquer LIMIT/OFFSET côté SQL
    // (aucune pagination en mémoire). Ne JAMAIS ajouter de collection ici.
    @Override
    @EntityGraph(attributePaths = {"utilisateur", "livre"})
    Page<Historique> findAll(Pageable pageable);

    // Tout l'historique d'un utilisateur
    // SELECT * FROM historique WHERE utilisateur_id = ?
    // ORDER BY dateMouvement DESC
    @EntityGraph(attributePaths = {"utilisateur", "livre"})
    List<Historique> findByUtilisateurIdOrderByDateMouvementDesc(
            Integer utilisateurId);

    // P2.3 : variantes paginées des filtres de l'historique (journal d'audit à
    // croissance non bornée → le meilleur candidat à la pagination).
    // Graphe *ToOne uniquement : LIMIT/OFFSET reste appliqué en SQL.
    @EntityGraph(attributePaths = {"utilisateur", "livre"})
    Page<Historique> findByUtilisateurIdOrderByDateMouvementDesc(
            Integer utilisateurId,
            Pageable pageable);

    @EntityGraph(attributePaths = {"utilisateur", "livre"})
    Page<Historique> findByLivreIdOrderByDateMouvementDesc(
            Integer livreId,
            Pageable pageable);

    @EntityGraph(attributePaths = {"utilisateur", "livre"})
    Page<Historique> findByTypeOrderByDateMouvementDesc(
            Historique.Type type,
            Pageable pageable);

    // Historique par type d'action
    // Ex: tous les EMPRUNT, tous les RETOUR...
    //
    // CORRECTIF : le paramètre était typé String alors que Historique.type est
    // un enum @Enumerated(EnumType.STRING). Hibernate refuse ce binding au
    // runtime :
    //   QueryArgumentException: Argument [EMPRUNT] of type [java.lang.String]
    //   did not match parameter type [...Historique$Type]
    // → GET /historique/type/{type} renvoyait une 500.
    @EntityGraph(attributePaths = {"utilisateur", "livre"})
    List<Historique> findByTypeOrderByDateMouvementDesc(Historique.Type type);

    // Historique d'un livre précis
    @EntityGraph(attributePaths = {"utilisateur", "livre"})
    List<Historique> findByLivreIdOrderByDateMouvementDesc(Integer livreId);

    // Historique entre deux dates
    @EntityGraph(attributePaths = {"utilisateur", "livre"})
    List<Historique> findByDateMouvementBetweenOrderByDateMouvementDesc(
            LocalDateTime debut,
            LocalDateTime fin);

    // Historique d'un utilisateur par type
    @EntityGraph(attributePaths = {"utilisateur", "livre"})
    List<Historique> findByUtilisateurIdAndTypeOrderByDateMouvementDesc(
            Integer utilisateurId,
            Historique.Type type);
}