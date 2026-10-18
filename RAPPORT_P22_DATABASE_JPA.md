# 🔎 RAPPORT `database-developer` — P2.2 : DTOs + `open-in-view=false` + `@EntityGraph` / `JOIN FETCH`

**Projet :** BIBESTA — Système de Gestion de Bibliothèque
**Branche :** `dev` (HEAD = `02c373a` « P2.2: DTOs partout + open-in-view=false + @EntityGraph/JOIN FETCH »)
**Rôle :** `database-developer` (support requêtes JPA/JPQL, validation des fetch plans, préparation P2.3)
**Lead :** `backend-developer`
**Statut :** ✅ **Validé** — 76 tests, 0 échec, 0 erreur. Aucune `LazyInitializationException`, aucun N+1 sur les endpoints de liste, aucune jointure superflue.

---

## 1. Verdict en une ligne

Le fetch plan est **correct et prouvé empiriquement** : chaque endpoint de liste tient en **1 requête SQL**, tout DTO est sérialisable **hors transaction** (`open-in-view=false` réellement actif), et les 25 endpoints de liste testés en HTTP renvoient **200**.

---

## 2. Méthode de validation (preuves, pas d'avis)

| Outil | Ce qu'il prouve |
|-------|-----------------|
| Compteur Hibernate `prepareStatementCount` (`Statistics`) | Nombre **exact** de requêtes SQL par appel de repository → détection N+1 |
| Test **non `@Transactional`** (chaque appel = sa propre transaction, comme en prod) | Toute relation lazy non pré-chargée lève `LazyInitializationException` au mapping DTO / à la sérialisation |
| `MockMvc` + filtres de sécurité + **JWT réel** | Le JSON est produit **après** fermeture de la transaction, exactement comme en production ; vérifie aussi le contrat de clés attendu par Angular |
| `spring.jpa.show-sql=true` (ponctuel) | Vérifie que la pagination est bien **SQL** (`offset ? rows fetch first ? rows only`) et que le **count n'embarque pas le graphe** |
| **`StatementInspector` de test (`SqlCapture`)** | Le **SQL réellement émis** : le compteur de requêtes ne détecte pas les **jointures superflues** (même nombre de requêtes, 60 colonnes de trop) → utilisé pour prouver le trim du graphe `Historique` (§6.1) |

Nouveaux tests ajoutés :

- `Backend/src/test/java/com/bibliotheque/bibesta/repository/FetchPlanIntegrityTest.java` (31 tests)
  garde-fou N+1 / OSIV=false / pagination / forme du SQL + subtilité `getId()` sur proxy.
- `Backend/src/test/java/com/bibliotheque/bibesta/controller/ApiDtoContractTest.java` (14 tests)
  garde-fou **contrat API** : 25 endpoints de liste en HTTP + clés JSON attendues par le frontend.

```
Tests run: 76, Failures: 0, Errors: 0, Skipped: 0
```

---

## 3. Preuves chiffrées (nombre de requêtes SQL)

| Appel repository | Requêtes | Verdict |
|---|---:|:--:|
| `EmpruntRepository.findAll()` | **1** | ✅ |
| `EmpruntRepository.findByUtilisateurId()` | **1** | ✅ |
| `EmpruntRepository.findTopByOrderByDateDebutDesc(Pageable)` (`JOIN FETCH`) | **1** | ✅ |
| `AmendeRepository.findAll()` | **1** | ✅ |
| `AmendeRepository.findByEmpruntUtilisateurId()` (dérivation imbriquée) | **1** | ✅ |
| `PaiementRepository.findAll()` | **1** | ✅ |
| `PaiementRepository.findAllByUtilisateurId()` (2 branches `LEFT JOIN FETCH`) | **1** | ✅ |
| `ReservationRepository.findAll()` | **1** | ✅ |
| `AbonnementRepository.findAll()` | **1** | ✅ |
| `NotificationRepository.findByUtilisateurId()` | **1** | ✅ |
| `ExemplaireRepository.findAll()` | **1** | ✅ |
| `HistoriqueRepository.findByUtilisateurIdOrderByDateMouvementDesc()` (graphe minimal `utilisateur`+`livre`) | **1** | ✅ |
| `ExemplaireRepository.countDisponiblesParLivreIds()` (comptage groupé livres) | **1** | ✅ |
| `LivreRepository.countByActifTrue()` | **1** | ✅ |
| `Page<X> findAll(Pageable)` (graph to-one) | **≤ 2** (page + count, count court-circuité si page non pleine) | ✅ |

SQL observé pour la pagination avec graphe (`Page<Emprunt>` → `PageRequest.of(0,2)`) :

```sql
-- requête de contenu : pagination RÉELLEMENT en SQL
select e1_0.id, ..., u1_0.statut
from emprunt e1_0
  join exemplaire e2_0 on e2_0.id = e1_0.exemplaire_id
  left join livre l1_0 on l1_0.id = e2_0.livre_id
  join utilisateur u1_0 on u1_0.id = e1_0.utilisateur_id
offset ? rows fetch first ? rows only

-- requête de count : AUCUN join, AUCUN graphe → count léger
select count(e1_0.id) from emprunt e1_0
```

→ La pagination P2.3 est donc **sûre** avec les graphes actuels.

---

## 4. Correctifs apportés par mes soins (intégrés au commit `02c373a`)

### 4.1 🐞 Bug bloquant — filtre par type sur champ `enum` (2 repositories)

`HistoriqueRepository.findByTypeOrderByDateMouvementDesc(String)` et `NotificationRepository.findByType(String)`
passaient une `String` à une requête dérivée portant sur un champ `@Enumerated(EnumType.STRING)`.
Hibernate refuse le binding **au runtime** :

```
org.hibernate.query.QueryArgumentException: Argument [EMPRUNT] of type [java.lang.String]
did not match parameter type [com.bibliotheque.bibesta.model.Historique$Type]
```

⇒ `GET /historique/type/{type}` renvoyait une **500**. Correctif : paramètre typé `Historique.Type` / `Notification.Type`,
et conversion explicite dans `HistoriqueService.findByType(String)` avec `BusinessException` si la valeur est inconnue
(la signature HTTP du contrôleur ne change pas).

### 4.2 🐞 Bug bloquant — `@EntityGraph` incomplet sur `Historique`

Graphe = `{utilisateur, emprunt, emprunt.exemplaire, emprunt.exemplaire.livre, livre, reservation}`.
Il manquait `emprunt.utilisateur`, `reservation.utilisateur`, `reservation.livre` → sérialisation de `GET /historique`
en échec hors transaction :

```
LazyInitializationException: could not initialize proxy [Livre#2] - no Session
  through reference chain: ... Historique["reservation"]->Reservation["livre"]->Livre$HibernateProxy["titre"]
```

Correctif : graphe complété sur **les 7 méthodes** de `HistoriqueRepository`.

> **Suite (§6.1)** : ce graphe de 9 chemins était un correctif d'urgence correct **à l'époque** (le contrôleur
> sérialisait encore l'entité). Après le passage à `HistoriqueResponse` (DTO plat), il est devenu
> **sur-dimensionné** : il a depuis été réduit à `{"utilisateur", "livre"}` — **−7 jointures / −60 colonnes**
> par ligne, prouvé par capture du SQL. Voir §6.1.

### 4.3 ⚡ `StatistiqueService` : `COUNT` au lieu du chargement de toute la table

`livreRepository.findByActifTrue().size()` matérialisait **N entités** pour un simple comptage →
remplacé par `livreRepository.countByActifTrue()` (1 `SELECT COUNT(*)`).

### 4.4 ➕ Préparation P2.3 (pagination) — ajouts non intrusifs

Ajout de méthodes `Page<X> findAll(Pageable)` **`@Override` + `@EntityGraph`** (et de variantes paginées des filtres
les plus utilisés) dans : `Emprunt`, `Amende`, `Paiement`, `Reservation`, `Abonnement`, `Exemplaire`,
`Notification`, `Historique`.
➡️ La règle structurelle qui rend cela sûr : **tous les chemins de graphe sont `*ToOne`** (ManyToOne / OneToOne).
Une collection (`@OneToMany`) dans un graphe + `Pageable` casserait la pagination SQL (Hibernate paginerait en mémoire
ou lèverait `HHH90003004`) — garde-fou ajouté en test via
`hibernate.query.fail_on_pagination_over_collection_fetch=true`.

### 4.5 📊 Comptage groupé des exemplaires disponibles (anti-N+1 pour `LivreResponse`)

`Livre` n'a **volontairement pas** de `@OneToMany` vers `Exemplaire` (relation unidirectionnelle) : le brief proposait
`@EntityGraph(attributePaths = "exemplaires")`, **impossible en l'état** — et l'ajouter serait un piège (collections
imbriquées = duplication cartésienne + récursion JSON + pagination non SQL).
Solution retenue : une requête agrégée unique

```java
// ExemplaireRepository
@Query("SELECT x.livre.id, COUNT(x) FROM Exemplaire x "
     + "WHERE x.livre.id IN :livreIds AND x.statutDisponibilite = :statut "
     + "GROUP BY x.livre.id")
List<Object[]> countDisponiblesParLivreIds(Collection<Integer> livreIds, StatutDisponibilite statut);
```

consommée par `LivreService.compterExemplairesDisponiblesParLivre(...)` → **1 requête pour N livres** (branchée sur
`/livres`, `/livres/{id}`, `/livres/search`, `/livres/page`).

### 4.6 ✅ Garde-fous de non-régression (tests)

- 31 tests `FetchPlanIntegrityTest` (N+1, OSIV=false, enum, pagination SQL, `getId()` sur proxy, forme du SQL émis).
- 14 tests `ApiDtoContractTest` (HTTP 200 + contrat JSON Angular).

---

## 5. Validation des `@EntityGraph` — DTO ↔ chemins réellement accédés

| Entité | Chemins accédés par le Mapper | Graphe présent | Verdict |
|---|---|---|:--:|
| `Utilisateur` | aucun (pas de relation) | — | ✅ |
| `Livre` | aucun (pas de relation mappée) | — | ✅ |
| `Exemplaire` | `livre` (id/titre/auteur) | `livre` | ✅ |
| `Emprunt` | `utilisateur`, `exemplaire`, `exemplaire.livre` | idem (toutes les méthodes) | ✅ |
| `Reservation` | `utilisateur`, `livre` | idem | ✅ |
| `Amende` | `emprunt`, `emprunt.utilisateur`, `emprunt.exemplaire`, `emprunt.exemplaire.livre` | idem | ✅ |
| `Paiement` | `abonnement.utilisateur`, `amende.emprunt.utilisateur` | idem sur `findAll`/`findById`/`findByStatut`/`findAllByUtilisateurId` | ✅ |
| `Abonnement` | `utilisateur` | idem | ✅ |
| `Notification` | `utilisateur` (id/nom/prenom) | idem | ✅ |
| `Historique` | `utilisateur` + `livre.titre` + ids de `emprunt`/`reservation` | `{"utilisateur","livre"}` | ✅ (§6.1, corrigé) |

Fait notable validé par test : `getXxx().getId()` sur un **proxy non initialisé** ne déclenche **aucun SELECT**
(c'est ce qui permet au `HistoriqueResponse` plat d'exposer `empruntId`/`reservationId`), tandis que tout autre getter
— et le fait de *traverser* le proxy (`emprunt.getExemplaire().getLivre()`) — force l'initialisation et échoue hors
session. C'est la justification technique des chemins **imbriqués** dans les graphes.

---

## 6. Risques résiduels / dette identifiée (par priorité)

### 6.1 ✅ CORRIGÉ — `HistoriqueRepository` : graphe sur-dimensionné après le passage au DTO plat
`HistoriqueResponse` n'a plus besoin de `emprunt.exemplaire.livre` ni de `reservation.*`. Le graphe chargeait encore
9 chemins → colonnes et jointures inutiles sur un endpoint volumineux.

**Correctif appliqué** : graphe réduit à `attributePaths = {"utilisateur", "livre"}` sur **les 8 méthodes** du
repository. Justification : le `Mapper` ne lit un **champ** que sur `utilisateur` (nom/prénom) et `livre` (titre) ;
`emprunt` et `reservation` ne sont lus que via `getId()`, et sur un proxy non initialisé `getId()` restitue
l'identifiant déjà connu **sans SELECT**
(prouvé par `FetchPlanIntegrityTest#getId_sur_proxy_ne_declenche_pas_de_requete`).

**Preuve avant / après** (`GET /historique/utilisateur/{id}`, SQL réellement émis, H2) :

| | Jointures | Colonnes `SELECT` | Requêtes |
|---|---|---|---|
| Avant (9 chemins) | **9** (`emprunt`, `exemplaire`, `livre`×3, `utilisateur`×3, `reservation`) | **89** | 1 |
| Après (2 chemins) | **2** (`livre` LEFT JOIN, `utilisateur` JOIN) | **29** | 1 |

```
-- APRÈS
select h1_0.id,...,h1_0.emprunt_id,l1_0.id,...,l1_0.titre,h1_0.reservation_id,h1_0.type,
       h1_0.utilisateur_id,u2_0.id,...,u2_0.statut
from historique h1_0
left join livre l1_0 on l1_0.id=h1_0.livre_id
     join utilisateur u2_0 on u2_0.id=h1_0.utilisateur_id
where h1_0.utilisateur_id=? order by h1_0.date_mouvement desc
```
→ **−60 colonnes** et **−7 jointures** par ligne, à nombre de requêtes constant.

**Double garde-fou ajouté** (le test échoue si le graphe regonfle) :
- `historique_dto_serialisable_hors_transaction` : chargement + mapping DTO + sérialisation Jackson **hors
  transaction** → toute LIE est détectée immédiatement (remplace l'ancien test qui sérialisait l'entité, chemin qui
  n'existe plus en production) ;
- `historique_graphe_minimal_sans_jointure_superflue` : assertion sur le **SQL réellement émis** via un
  `StatementInspector` de test (`SqlCapture`), car les compteurs de requêtes ne suffisent pas à détecter une
  sur-jointure. Vérifié en réinjectant l'ancien graphe : **le test passe au rouge** (attendu).

**🔎 Observation induite (nouvelle, à traiter en P2.8/P2.3)** : la jointure `utilisateur` charge **toutes** les
colonnes de l'entité, `mot_de_passe` (hash BCrypt) inclus — `u2_0.mot_de_passe` apparaît dans le `SELECT`.
Le DTO ne l'expose pas (le garde-fou d'`ApiDtoContractTest` vérifie l'absence du mot de passe dans le JSON), mais la
couche données lit tout de même un secret hors besoin. Piste : projection DTO/`interface projection` sur
`(id, nom, prenom)` ou `@Basic(fetch = LAZY)` sur le champ — **même remarque pour `UtilisateurRepository.findAll()`**.

### 6.2 🟠 `ExemplaireRepository.findByIdVerrouille(...)` : pas de graphe, sécurité implicite
`EmpruntService.creerEmprunt` charge l'exemplaire avec verrou pessimiste **sans** graphe ; le `livre` n'est initialisé
que plus loin **dans** la transaction (appel `exemplaire.getLivre().getTitre()` pour la notification). Le mapper
`toEmpruntResponse` appelé **après** la transaction dépend donc d'un effet de bord.
**Décision (arbitrée) : NE PAS TOUCHER.** Le verrou pessimiste (`FOR UPDATE`) est la protection TOCTOU de l'emprunt ;
un `@EntityGraph` y ajouterait un `LEFT JOIN` et verrouillerait la ligne `livre` sans que l'acceptation de
`SELECT ... LEFT JOIN ... FOR UPDATE` par MySQL 8.4 ait été vérifiée dans cette phase. Toute modification exige un
test de concurrence à deux threads sur la même ligne avant merge.
**Reco transmise au lead (backlog P2.x)** : déplacer la conversion `toEmpruntResponse` **dans** la méthode
`@Transactional` de `creerEmprunt` — supprime la dépendance à l'effet de bord **sans** changer le SQL du verrou.

### 6.3 🟡 Graphes partiels sur `PaiementRepository.findByAbonnementId` / `findByAmendeId`
Ces deux méthodes ne chargent qu'une branche (`abonnement.utilisateur` resp. `amende.emprunt.utilisateur`).
Aujourd'hui elles ne servent qu'en interne à `PaiementService.annuler` (qui ne lit que `id`/`statut`), mais si un
contrôleur renvoyait un jour leur résultat via `toPaiementResponse`, la branche manquante provoquerait une LIE.
**Reco** : soit aligner les graphes sur `findAll`, soit commenter explicitement « usage interne uniquement ».

### 6.4 🟡 Typo de clé JSON : `LivreResponse.exemplairesDiponibles`
Le champ (et le paramètre du Mapper) est orthographié `exemplairesDiponibles` → **clé JSON exposée fautive**, alors que
`StatistiqueResponse` utilise bien `exemplairesDisponibles`. Le frontend actuel ne la consomme pas encore
(`core/models/entities.model.ts` ne déclare pas ce champ) : **à renommer maintenant** (`exemplairesDisponibles`),
sinon le renommage deviendra un breaking change dès qu'un écran l'utilisera.
**Hors de mon périmètre** : la tâche existe déjà au plan consolidé sous **P2.10** (`Mapper.java`, `LivreResponse.java`,
agent `backend-developer`). Je n'y touche pas pour éviter un conflit d'écriture.
⚠️ **À faire dans le même commit que P2.10** : `ApiDtoContractTest.java` ligne 320 asserte la clé fautive
`$[0].exemplairesDiponibles` → à renommer en même temps, sinon le test passe au rouge.

### 6.5 🟡 `POST/PUT /livres` renvoient `exemplairesDisponibles = 0`
`mapper.toLivreResponse(saved, 0L)` : correct à la création, **faux après un `PUT`** (un livre existant avec 5
exemplaires disponibles est annoncé à 0). Utiliser la même requête groupée que `updateLivre`/`getLivreById`.

### 6.6 🔵 `EmpruntRepository.findTopByOrderByDateDebutDesc(Pageable)` : nom trompeur
Le nom suggère un `Top 1` alors que la méthode retourne une `List` bornée par `Pageable` (utilisée par
`GET /emprunts/recent?size=N`). Aucun impact SQL (1 requête, `JOIN FETCH` correct) — renommage cosmétique suggéré.

### 6.7 🔵 `PageImpl` sérialisé tel quel (confirmé par log)
```
WARN ration$PageModule$WarningLoggingModifier : Serializing PageImpl instances as-is is not supported,
meaning that there is no guarantee about the stability of the resulting JSON structure!
```
Concerne `/livres/page`, `/livres/search/page`, `/utilisateurs/page` → traité en P2.3 (§7).

---

## 7. Recommandations pour P2.3 (pagination)

1. **Contrat de page stable** : remplacer `Page<XxxResponse>` par un DTO maison
   `PageResponse<T>` (`content`, `page`, `size`, `totalElements`, `totalPages`, `first`, `last`) ou
   `PagedModel<T>` de Spring HATEOAS. Raison : le warning `PageImpl` ci-dessus = JSON non garanti entre versions.
2. **Règle d'or à ne jamais casser** : `@EntityGraph` sur une méthode paginée ⇒ **uniquement des `*ToOne`**.
   Garde-fou déjà en place dans `FetchPlanIntegrityTest` (`fail_on_pagination_over_collection_fetch=true`).
   Corollaire : **ne pas** ajouter `Livre.exemplaires` (collection) pour satisfaire `GET /livres` ; garder le comptage
   groupé (§4.5).
3. **Count optimisé** : Spring Data saute déjà la requête `COUNT` quand la page n'est pas pleine
   (`PageableExecutionUtils`) — ne pas « forcer » un count manuel. Le count actuel n'embarque pas le graphe (vérifié).
4. **Tri paramétrable sécurisé** : n'accepter que des colonnes en *allow-list*
   (`titre`, `auteur`, `dateDebut`, `date`, `montant`, `dateMouvement`…) pour éviter un `ORDER BY` sur colonne non
   indexée (tri fichier temporaire = `Using filesort`).
5. **Éviter l'`OFFSET` profond** sur `historique` / `emprunts` (grosses tables) : au-delà de ~10 000 lignes,
   prévoir un *keyset pagination* (`WHERE id < :curseur ORDER BY id DESC LIMIT :n`) sur les écrans « tout l'historique ».
6. **Colonnes de tri/`ORDER BY` cohérentes avec les index** (§8).
7. Étendre les variantes paginées aux écrans restants au fur et à mesure (le repository est déjà prêt pour
   emprunts/amendes/paiements/réservations/abonnements/notifications/exemplaires/historique).
8. **Vérifier la *forme* du SQL, pas seulement son nombre** : le `StatementInspector` de test `SqlCapture`
   (`FetchPlanIntegrityTest`) est réutilisable pour asserter que la requête `COUNT` de Spring Data n'embarque aucune
   jointure de graphe, et qu'aucune page ne réintroduit de jointure superflue (`historique`, `emprunts` = tables
   volumineuses).

---

## 8. Contribution DBA — index recommandés (migration future)

Contexte : aucun script DDL n'est versionné (`Backend/src/main/resources/db/` est vide ; le schéma est créé par
`ddl-auto` / bootstrap Docker). En MySQL, **chaque FK crée déjà un index monocollone** (exigence InnoDB) : les
jointures de graphe sont donc couvertes. Les index **composites** ci-dessous ciblent les requêtes réellement émises par
les services (filtres + tri) :

```sql
-- Historique : filtre utilisateur + ORDER BY dateMouvement DESC (endpoint le plus volumineux)
CREATE INDEX idx_historique_user_date    ON historique (utilisateur_id, date_mouvement DESC);
CREATE INDEX idx_historique_type_date    ON historique (type, date_mouvement DESC);
CREATE INDEX idx_historique_livre_date   ON historique (livre_id, date_mouvement DESC);

-- Emprunts : liste « en retard » (statut + dateRetourPrevue) et écrans par utilisateur
CREATE INDEX idx_emprunt_statut_retour   ON emprunt (statut, date_retour_prevue);
CREATE INDEX idx_emprunt_user_statut     ON emprunt (utilisateur_id, statut);
-- (exemplaire_id deja indexe par la FK, utilise par existsByExemplaireIdAndStatut)

-- Exemplaires : comptage groupe des disponibles par livre (1 requete pour N livres)
CREATE INDEX idx_exemplaire_livre_statut ON exemplaire (livre_id, statut_disponibilite);

-- Notifications : badge + liste « non lues »
CREATE INDEX idx_notification_user_statut ON notification (utilisateur_id, statut);

-- Amendes / paiements
CREATE INDEX idx_amende_statut            ON amende (statut);           -- somme par statut
CREATE INDEX idx_paiement_statut          ON paiement (statut);         -- findByStatut
-- abonnement_id / amende_id / emprunt_id : deja indexes (FK)

-- Abonnements : abonnement actif + expiration planifiee
CREATE INDEX idx_abonnement_user_statut_fin ON abonnement (utilisateur_id, statut_paiement, date_fin);

-- Utilisateurs : listes par role/statut (tableau de bord)
CREATE INDEX idx_utilisateur_role_statut  ON utilisateur (role, statut);

-- Reservations : file FIFO par livre
CREATE INDEX idx_reservation_livre_statut ON reservation (livre_id, statut, date_reservation);
```

Notes DBA :
- Vérifier chaque index avec `EXPLAIN ANALYZE` sur des volumes réalistes avant de les figer (le sur-indexage coûte en
  écriture : `emprunt`, `notification` et `historique` sont les tables les plus écrites).
- Ces index devront être livrés dans une **migration versionnée** (Flyway/Liquibase) — aujourd'hui le schéma est
  implicite (`ddl-auto=validate` en prod), ce qui est un risque à traiter en P2.3+.
- `COUNT(*)` groupé (§4.5) + `idx_exemplaire_livre_statut` = parcours d'index seul, sans lecture de table.

---

## 9. Reproduction (commandes exactes)

```bash
cd Backend
./mvnw clean compile -q                 # compilation OK
./mvnw test                             # 76 tests, 0 échec
./mvnw test -Dtest=FetchPlanIntegrityTest   # garde-fou N+1 / OSIV=false / pagination / forme du SQL (31 tests)
./mvnw test -Dtest=ApiDtoContractTest       # garde-fou contrat API (25 endpoints HTTP, 14 tests)
grep -n "open-in-view" src/main/resources/application.properties   # → false
```

Contrôle de la forme du SQL (preuve §6.1) :

```bash
cd Backend
./mvnw test -Dtest='FetchPlanIntegrityTest#historique_graphe_minimal_sans_jointure_superflue' \
            -Dspring.jpa.show-sql=true
# → 1 seule requête, 2 jointures (livre, utilisateur), aucune jointure emprunt/réservation/exemplaire
```

---

## 10. Coordination avec le lead (`backend-developer`)

- **Je n'ai rien committé.** Mes modifications restantes (non commitées à l'heure de ce rapport) :
  - `M  Backend/src/main/java/com/bibliotheque/bibesta/repository/HistoriqueRepository.java`
    (correctif §6.1 : graphe réduit à `{"utilisateur", "livre"}` sur les 8 méthodes + commentaires) ;
  - `M  Backend/src/test/java/com/bibliotheque/bibesta/repository/FetchPlanIntegrityTest.java`
    (test `getId()` sur proxy, `SqlCapture`, test de non-régression du graphe minimal → 31 tests) ;
  - `?? Backend/src/test/java/com/bibliotheque/bibesta/controller/ApiDtoContractTest.java`
    (nouveau garde-fou contrat API, 14 tests) ;
  - `?? RAPPORT_P22_DATABASE_JPA.md` (ce rapport).
  → À committer par le lead **avant** le passage au `code-reviewer` (gate P2.2).
- Mes correctifs repository/service de la §4 ont déjà été embarqués dans `02c373a`.
- **Arbitrages clos** : §6.1 → corrigé (voir preuves) ; §6.2 → ne pas toucher, reco transmise.
- **Points encore ouverts (pour le lead)** :
  - §6.4 (typo `exemplairesDisponibles`) → **déjà planifié en P2.10** ; ne pas oublier l'assertion de test couplée ;
  - §6.5 (compteur à `0L` après `PUT /livres`) → correctif fonctionnel, non traité dans ce lot ;
  - §6.3 (graphes partiels `PaiementRepository`) → commentaire « usage interne » ou alignement ;
  - §6.1-observation (`mot_de_passe` lu dans le `SELECT` de la jointure `utilisateur`) → à rattacher à P2.8.
