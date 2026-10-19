package com.bibliotheque.bibesta.repository;

import com.bibliotheque.bibesta.model.Paiement;
import com.bibliotheque.bibesta.model.Paiement.Statut;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface PaiementRepository extends JpaRepository<Paiement, Integer> {

    // ── Fetch joins : sérialisation complète abonnement ET amende ────────────
    // Un paiement peut être lié à un abonnement (→utilisateur) ou à une amende
    // (→emprunt→exemplaire→livre). On pré-charge les deux branches en une requête.
    @EntityGraph(attributePaths = {
            "abonnement",
            "abonnement.utilisateur",
            "amende",
            "amende.emprunt",
            "amende.emprunt.utilisateur",
            "amende.emprunt.exemplaire",
            "amende.emprunt.exemplaire.livre"})
    List<Paiement> findAll();

    // P2.3 : liste paginée. Toutes les branches du graphe sont *ToOne et la FK
    // opposée (abonnement/amende) est nullable → LEFT JOIN, 0 ligne dupliquée,
    // donc LIMIT/OFFSET reste exact côté SQL.
    @Override
    @EntityGraph(attributePaths = {
            "abonnement",
            "abonnement.utilisateur",
            "amende",
            "amende.emprunt",
            "amende.emprunt.utilisateur",
            "amende.emprunt.exemplaire",
            "amende.emprunt.exemplaire.livre"})
    Page<Paiement> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {
            "abonnement",
            "abonnement.utilisateur",
            "amende",
            "amende.emprunt",
            "amende.emprunt.utilisateur",
            "amende.emprunt.exemplaire",
            "amende.emprunt.exemplaire.livre"})
    Page<Paiement> findByStatut(Statut statut, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {
            "abonnement",
            "abonnement.utilisateur",
            "amende",
            "amende.emprunt",
            "amende.emprunt.utilisateur",
            "amende.emprunt.exemplaire",
            "amende.emprunt.exemplaire.livre"})
    Optional<Paiement> findById(Integer id);

    // Paiements d'un abonnement
    @EntityGraph(attributePaths = {"abonnement", "abonnement.utilisateur"})
    List<Paiement> findByAbonnementId(Integer abonnementId);

    // Paiement d'une amende
    @EntityGraph(attributePaths = {
            "amende",
            "amende.emprunt",
            "amende.emprunt.utilisateur",
            "amende.emprunt.exemplaire",
            "amende.emprunt.exemplaire.livre"})
    Optional<Paiement> findByAmendeId(Integer amendeId);

    // Paiements par statut
    @EntityGraph(attributePaths = {
            "abonnement",
            "abonnement.utilisateur",
            "amende",
            "amende.emprunt",
            "amende.emprunt.utilisateur",
            "amende.emprunt.exemplaire",
            "amende.emprunt.exemplaire.livre"})
    List<Paiement> findByStatut(Statut statut);

    // Vérifie si une amende a déjà été payée
    boolean existsByAmendeId(Integer amendeId);

    // Paiements d'un utilisateur via son abonnement
    @EntityGraph(attributePaths = {"abonnement", "abonnement.utilisateur"})
    List<Paiement> findByAbonnementUtilisateurId(Integer utilisateurId);
    // Retourne TOUS les paiements d'un utilisateur :
    // ceux liés à ses abonnements + ceux liés à ses amendes
    // @Query = requête JPQL personnalisée car on cherche dans deux relations
    // différentes. LEFT JOIN FETCH = toutes les relations lazy sont chargées
    // dans la même requête SQL (pas de N+1 à la sérialisation).
    //
    // P2.3 : version paginée. Sur une requête @Query comportant des JOIN FETCH,
    // Spring Data ne sait pas toujours dériver la requête de comptage : on la
    // fournit explicitement (countQuery) sans les fetch → COUNT léger, et
    // 2 requêtes SQL par appel (page + total) comme toute Page<X>.
    //
    // ⚠️ CORRECTIF BASE DE DONNÉES (audit P2.3) : les jointures du countQuery
    // doivent être ÉCRITES EXPLICITEMENT en LEFT JOIN. La forme courte
    //
    //   countQuery = "SELECT COUNT(p) FROM Paiement p "
    //       + "WHERE (p.abonnement IS NOT NULL AND p.abonnement.utilisateur.id = :id) "
    //       + "OR (p.amende IS NOT NULL AND p.amende.emprunt.utilisateur.id = :id)"
    //
    // fait rendre à Hibernate des jointures IMPLICITES en INNER JOIN. Or un
    // paiement n'a QUE abonnement OU QUE amende (l'autre FK est NULL) : l'INNER
    // JOIN élimine les lignes des deux branches et le COUNT s'effondre
    // (mesuré : totalElements = 3 au lieu de 4 → le compteur et totalPages de
    // la pagination frontend étaient faux). Les LEFT JOIN explicites + garde
    // « IS NOT NULL » reproduisent exactement la sémantique du OR.
    // Coût maîtrisé : 5 jointures de PRÉDICAT, ni exemplaire ni livre (branches
    // utiles seulement à la sérialisation), donc COUNT indexé via
    // idx_paiement_abonnement / idx_paiement_amende.
    @Query(value = "SELECT p FROM Paiement p "
            + "LEFT JOIN FETCH p.abonnement a "
            + "LEFT JOIN FETCH a.utilisateur au "
            + "LEFT JOIN FETCH p.amende am "
            + "LEFT JOIN FETCH am.emprunt e "
            + "LEFT JOIN FETCH e.utilisateur eu "
            + "LEFT JOIN FETCH e.exemplaire ex "
            + "LEFT JOIN FETCH ex.livre l "
            + "WHERE (p.abonnement IS NOT NULL AND p.abonnement.utilisateur.id = :utilisateurId) "
            + "OR (p.amende IS NOT NULL AND p.amende.emprunt.utilisateur.id = :utilisateurId)",
            countQuery = "SELECT COUNT(p) FROM Paiement p "
                    + "LEFT JOIN p.abonnement a "
                    + "LEFT JOIN a.utilisateur au "
                    + "LEFT JOIN p.amende am "
                    + "LEFT JOIN am.emprunt e "
                    + "LEFT JOIN e.utilisateur eu "
                    + "WHERE (a IS NOT NULL AND au.id = :utilisateurId) "
                    + "OR (am IS NOT NULL AND eu.id = :utilisateurId)")
    Page<Paiement> findAllByUtilisateurId(
            @Param("utilisateurId") Integer utilisateurId,
            Pageable pageable);
}