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

    // ── Fetch joins : tous les champs lazy sérialisés d'un Historique ────────
    // L'entité Historique expose utilisateur, emprunt, livre et réservation :
    // on pré-charge le tout en une seule requête (colonnes propres + LEFT JOIN).
    //
    // IMPORTANT (open-in-view=false) : le graphe doit couvrir TOUTE la
    // profondeur réellement sérialisée. `emprunt.utilisateur`,
    // `reservation.utilisateur` et `reservation.livre` étaient manquants :
    // la sérialisation JSON de GET /historique échouait avec
    // LazyInitializationException (proxy chargé hors Session).
    // Quand HistoriqueResponse (DTO plat : utilisateurId/empruntId/livreId/
    // reservationId) remplacera l'entité, seuls "utilisateur" restera
    // nécessaire (les getters d'ID sur proxy ne déclenchent pas de SELECT).
    @EntityGraph(attributePaths = {
            "utilisateur",
            "emprunt",
            "emprunt.utilisateur",
            "emprunt.exemplaire",
            "emprunt.exemplaire.livre",
            "livre",
            "reservation",
            "reservation.utilisateur",
            "reservation.livre"})
    List<Historique> findAll();

    @Override
    @EntityGraph(attributePaths = {
            "utilisateur",
            "emprunt",
            "emprunt.utilisateur",
            "emprunt.exemplaire",
            "emprunt.exemplaire.livre",
            "livre",
            "reservation",
            "reservation.utilisateur",
            "reservation.livre"})
    Optional<Historique> findById(Integer id);

    // P2.3 : liste paginée de l'historique. Le graphe ne contient que des
    // associations *ToOne : Hibernate peut donc appliquer LIMIT/OFFSET côté SQL
    // (aucune pagination en mémoire). Ne JAMAIS ajouter de collection ici.
    @Override
    @EntityGraph(attributePaths = {
            "utilisateur",
            "emprunt",
            "emprunt.utilisateur",
            "emprunt.exemplaire",
            "emprunt.exemplaire.livre",
            "livre",
            "reservation",
            "reservation.utilisateur",
            "reservation.livre"})
    Page<Historique> findAll(Pageable pageable);

    // Tout l'historique d'un utilisateur
    // SELECT * FROM historique WHERE utilisateur_id = ?
    // ORDER BY dateMouvement DESC
    @EntityGraph(attributePaths = {
            "utilisateur",
            "emprunt",
            "emprunt.utilisateur",
            "emprunt.exemplaire",
            "emprunt.exemplaire.livre",
            "livre",
            "reservation",
            "reservation.utilisateur",
            "reservation.livre"})
    List<Historique> findByUtilisateurIdOrderByDateMouvementDesc(
            Integer utilisateurId);

    // Historique par type d'action
    // Ex: tous les EMPRUNT, tous les RETOUR...
    //
    // CORRECTIF : le paramètre était typé String alors que Historique.type est
    // un enum @Enumerated(EnumType.STRING). Hibernate refuse ce binding au
    // runtime :
    //   QueryArgumentException: Argument [EMPRUNT] of type [java.lang.String]
    //   did not match parameter type [...Historique$Type]
    // → GET /historique/type/{type} renvoyait une 500.
    @EntityGraph(attributePaths = {
            "utilisateur",
            "emprunt",
            "emprunt.utilisateur",
            "emprunt.exemplaire",
            "emprunt.exemplaire.livre",
            "livre",
            "reservation",
            "reservation.utilisateur",
            "reservation.livre"})
    List<Historique> findByTypeOrderByDateMouvementDesc(Historique.Type type);

    // Historique d'un livre précis
    @EntityGraph(attributePaths = {
            "utilisateur",
            "emprunt",
            "emprunt.utilisateur",
            "emprunt.exemplaire",
            "emprunt.exemplaire.livre",
            "livre",
            "reservation",
            "reservation.utilisateur",
            "reservation.livre"})
    List<Historique> findByLivreIdOrderByDateMouvementDesc(Integer livreId);

    // Historique entre deux dates
    @EntityGraph(attributePaths = {
            "utilisateur",
            "emprunt",
            "emprunt.utilisateur",
            "emprunt.exemplaire",
            "emprunt.exemplaire.livre",
            "livre",
            "reservation",
            "reservation.utilisateur",
            "reservation.livre"})
    List<Historique> findByDateMouvementBetweenOrderByDateMouvementDesc(
            LocalDateTime debut,
            LocalDateTime fin);

    // Historique d'un utilisateur par type
    @EntityGraph(attributePaths = {
            "utilisateur",
            "emprunt",
            "emprunt.utilisateur",
            "emprunt.exemplaire",
            "emprunt.exemplaire.livre",
            "livre",
            "reservation",
            "reservation.utilisateur",
            "reservation.livre"})
    List<Historique> findByUtilisateurIdAndTypeOrderByDateMouvementDesc(
            Integer utilisateurId,
            Historique.Type type);
}