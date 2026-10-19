# 📄 RAPPORT — P2.3 · Pagination : audit JPA / index / COUNT
**Agent :** `database-developer` (support de `backend-developer`)
**Branche :** `dev` · **Commit de référence :** `1d5b6da` (P2.2) — **aucun commit effectué par cet agent** (le lead P2.3 est `backend-developer`)
**Fichiers produits :**
- `Backend/src/main/java/com/bibliotheque/bibesta/model/*.java` — index `@Table(indexes = @Index…)` (7 entités)
- `Backend/src/main/java/com/bibliotheque/bibesta/repository/*.java` — méthodes paginées + **correctif COUNT**
- `Backend/src/test/java/.../repository/PaginationIntegrityTest.java` — **11 tests** de pagination (nouveau)
- `Backend/db/migrations/V1__p2_3_indexes_pagination.sql` — script DBA idempotent (nouveau)

**Sauvegarde de sécurité :** `/tmp/opencode/p23-db-backup/` (patch complet + test + script).

---

## 0. Résultat des tests

```
./mvnw -o clean test
Tests run: 94, Failures: 0, Errors: 0, Skipped: 0   → BUILD SUCCESS
```
dont `PaginationIntegrityTest` : **11 / 11** et `FetchPlanIntegrityTest` (garde-fou P2.2) : **35 / 35**.

---

## 1. Repositories audités

Tous héritent de `JpaRepository` (donc de `PagingAndSortingRepository`) : `findAll(Pageable)` et le
`COUNT` dérivé sont disponibles partout. Aucun repository ne déclarait de `Page<T> findAll(Pageable)`
avant P2.3 pour les 6 listes métier — elles ont toutes été ajoutées.

| Repository | `findAll(Pageable)` | Filtres paginés | Statut |
|---|---|---|---|
| `EmpruntRepository` | ✅ | `findByUtilisateurId`, `findByUtilisateurIdAndStatut`, `findByStatut`, `findByStatutAndDateRetourPrevueBefore` (écran retards) | ✅ |
| `ReservationRepository` | ✅ | `findByUtilisateurId`, `findByStatut`, `findByLivreId`, `findByLivreIdAndStatut`, `findByUtilisateurIdAndStatut`, `findByLivreIdAndStatutOrderByDateReservationAsc` (file FIFO) | ✅ |
| `AmendeRepository` | ✅ | `findByEmpruntUtilisateurId`, `findByEmpruntUtilisateurIdAndStatut`, `findByStatut` | ✅ |
| `PaiementRepository` | ✅ | `findByStatut`, `findAllByUtilisateurId` (2 branches abonnement **ou** amende) | ✅ **+ correctif COUNT** |
| `AbonnementRepository` | ✅ | `findByUtilisateurId`, `findByStatutPaiement`, `findByUtilisateurIdAndStatutPaiement`, `findByDateFinBefore` | ✅ |
| `NotificationRepository` | ✅ | `findByUtilisateurId`, `findByUtilisateurIdAndStatut` (filtre « non lues »), `findByStatut` | ✅ |
| `HistoriqueRepository` | ✅ | `findByUtilisateurId…`, `findByLivreId…`, `findByType…` | ✅ |

**Règles appliquées sur chaque méthode paginée**
1. `@EntityGraph` **uniquement sur des associations `*ToOne`** (jamais de collection) →
   `LIMIT/OFFSET` reste appliqué côté SQL. Vérifié par
   `hibernate.query.fail_on_pagination_over_collection_fetch=true` dans les tests : une pagination
   en mémoire ferait **échouer** la suite.
2. Le `COUNT` dérivé par Spring Data **n'embarque pas le `@EntityGraph`** → 1 `SELECT COUNT` léger.
   Assertion dédiée : le SQL de comptage ne contient **aucune jointure**.
3. Les surcharges `List<X> findBy…(…)` et `Page<X> findBy…(…, Pageable)` cohabitent (signatures
   différentes) pour ne pas casser les services non encore migrés.

---

## 2. 🔴 Correctif majeur : le `countQuery` des paiements sous-comptait

### Symptôme (reproduit par test avant correction)
`GET /paiements/utilisateur/{id}` d'un utilisateur ayant 2 paiements d'abonnement **+** 2 paiements
d'amende renvoyait `totalElements = 3` (au lieu de 4) → compteur de pagination et `totalPages` faux
côté Angular.

### Cause racine
Dans un `@Query` avec `JOIN FETCH`, Spring Data ne sait pas dériver la requête de comptage : le
`countQuery` était donc fourni, mais sous forme **abrégée** :

```sql
SELECT COUNT(p) FROM Paiement p
WHERE (p.abonnement IS NOT NULL AND p.abonnement.utilisateur.id = :id)
   OR (p.amende    IS NOT NULL AND p.amende.emprunt.utilisateur.id = :id)
```

Hibernate traduit ces **jointures implicites** en **INNER JOIN**. Or un paiement porte **soit**
`abonnement_id`, **soit** `amende_id` (l'autre FK est `NULL`) : les INNER JOIN éliminent
successivement les deux branches. SQL réellement observé (capture `StatementInspector`) :

```sql
select count(p1_0.id) from paiement p1_0
  join abonnement a1_0 on a1_0.id = p1_0.abonnement_id      -- INNER !
  join amende     a2_0 on a2_0.id = p1_0.amende_id          -- INNER !
  join emprunt    e1_0 on e1_0.id = a2_0.emprunt_id
where ...
```

### Correction (appliquée)
`countQuery` réécrit avec des **LEFT JOIN explicites** + garde `IS NOT NULL`, qui reproduit
exactement la sémantique du `OR` :

```sql
SELECT COUNT(p) FROM Paiement p
LEFT JOIN p.abonnement a  LEFT JOIN a.utilisateur au
LEFT JOIN p.amende     am LEFT JOIN am.emprunt e  LEFT JOIN e.utilisateur eu
WHERE (a IS NOT NULL AND au.id = :utilisateurId)
   OR (am IS NOT NULL AND eu.id = :utilisateurId)
```

- Le `COUNT` porte **5 jointures de prédicat** — ni `exemplaire`, ni `livre` (branches utiles à la
  seule sérialisation du DTO) : c'est l'optimisation demandée au brief (COUNT ≤ page).
- Test de non-régression : `paiement_count_query_trimmee` — **page 2** (offset > 0, donc `COUNT`
  toujours exécuté) → `totalElements = 4`, `totalPages = 2`, 2 requêtes SQL, `left join` présent,
  aucun `fetch`, ni `exemplaire` ni `livre` dans le COUNT.
- 👉 **À retenir** : ne jamais écrire `x.relation.sousRelation.id` dans un `countQuery` dès que la
  relation est nullable → toujours `LEFT JOIN` explicite.

---

## 3. Index de base de données (vérifiés / ajoutés)

Aucun index n'existait : les colonnes de filtre étaient scannées séquentiellement dès que les tables
dépassent quelques milliers de lignes (le COUNT devenait le vrai coût de la pagination).

**Aucune migration versionnée n'existe** (pas de Flyway/Liquibase ; `ddl-auto=update` en dev/Docker,
`create-drop` en test, `validate` en prod). La source de vérité DDL est donc **le modèle JPA** :
`@Table(name = "…", indexes = @Index(...))`, ce qui garantit que le schéma est identique en test,
en dev et en Docker **sans dépendre d'un script externe**.

| Table | Index créés | Colonnes | Requêtes servies |
|---|---|---|---|
| `emprunt` | `idx_emprunt_utilisateur_statut` | `utilisateur_id, statut` | liste « mes emprunts » + filtre statut (couvre aussi `utilisateur_id` seul : préfixe gauche) |
| | `idx_emprunt_statut` | `statut` | filtre global + COUNT dashboard |
| | `idx_emprunt_statut_retour_prevue` | `statut, dateRetourPrevue` | écran « retards » / job planifié |
| | `idx_emprunt_exemplaire_statut` | `exemplaire_id, statut` | `existsByExemplaireIdAndStatut` (à chaque emprunt) |
| | `idx_emprunt_date_debut` | `dateDebut` | tri par défaut de la liste |
| `reservation` | `idx_reservation_utilisateur_statut` | `utilisateur_id, statut` | liste « mes réservations » |
| | `idx_reservation_livre_statut_date` | `livre_id, statut, dateReservation` | file d'attente FIFO d'un livre |
| | `idx_reservation_statut` | `statut` | filtre global + COUNT |
| `amende` | `idx_amende_statut`, `idx_amende_date` | `statut` / `date` | filtres + tri chronologique |
| `paiement` | `idx_paiement_statut`, `idx_paiement_abonnement`, `idx_paiement_amende`, `idx_paiement_date` | `statut` / `abonnement_id` / `amende_id` / `datePaiement` | filtre statut, jointures des 2 branches, tri |
| `abonnement` | `idx_abonnement_utilisateur_statut`, `idx_abonnement_statut`, `idx_abonnement_date_fin` | `utilisateur_id, statutPaiement` / `statutPaiement` / `dateFin` | liste + filtre + job d'expiration |
| `notification` | `idx_notification_utilisateur_statut`, `idx_notification_utilisateur_date`, `idx_notification_statut` | `utilisateur_id, statut` / `utilisateur_id, date` / `statut` | liste, filtre « non lues » + badge COUNT, tri |
| `historique` | `idx_historique_utilisateur_date`, `idx_historique_type`, `idx_historique_livre_date` | `utilisateur_id, dateMouvement` / `type` / `livre_id, dateMouvement` | journal d'audit paginé (table à croissance non bornée) |

### Points de modélisation à connaître (2 colonnes du brief n'existent pas)
- **`amendes.utilisateur_id` n'existe pas** : l'utilisateur d'une amende passe par
  `amende → emprunt → utilisateur_id`. Le filtre est donc servi par `idx_emprunt_utilisateur_statut`
  (+ `emprunt_id` déjà indexé par la contrainte `UNIQUE`, 1 amende par emprunt).
- **`paiements.utilisateur_id` n'existe pas** : un paiement est rattaché à `abonnement_id` **ou**
  `amende_id`. Le filtre utilisateur est servi par `idx_paiement_abonnement` /
  `idx_paiement_amende` puis par les index des tables jointes.
- Un index unique par table est suffisant : les index composites **remplacent** les index simples sur
  la première colonne (préfixe gauche) — pas de redondance inutile.

### Artefact DBA
`Backend/db/migrations/V1__p2_3_indexes_pagination.sql` : même DDL, **idempotent** (procédure qui
teste `information_schema.statistics`), à appliquer quand la prod passera en `ddl-auto=validate`.
⚠️ **Il est volontairement hors de `src/main/resources/db/`** : ce dossier est monté dans MySQL sur
`/docker-entrypoint-initdb.d` et copié par `deploy-prod.yml` ; les scripts y sont exécutés **avant**
la création des tables par Hibernate → un `CREATE INDEX` y ferait échouer le conteneur MySQL.

### Vérification automatisée des index
`PaginationIntegrityTest#index_de_pagination_presents_en_base` interroge
`INFORMATION_SCHEMA.INDEXES` (H2) et exige les **23 index** : si quelqu'un retire une annotation
`@Index` ou change un `columnList`, la suite échoue.

---

## 4. Optimisation des COUNT — récapitulatif

| Requête | Avant | Après |
|---|---|---|
| `Page<Amende> findAll` / `findByEmpruntUtilisateurId` / `findByStatut` | COUNT dérivé ok | COUNT **sans aucune jointure** (assertion de test) |
| `Page<Paiement> findAllByUtilisateurId` | COUNT avec INNER JOIN implicites → **total faux** | `countQuery` explicite, 5 LEFT JOIN, sans `exemplaire`/`livre` |
| COUNT de badge notifications | `findByUtilisateurIdAndStatut(…).size()` (chargeait N entités) | `countByUtilisateurIdAndStatut` (déjà présent) — **1 requête**, asserté |
| COUNT livres actifs | `findByActifTrue().size()` | `countByActifTrue()` (P2.2) |
| Toute page pleine | — | `PageableExecutionUtils` court-circuite le COUNT quand la page n'est pas pleine (bonus, pas d'action) |

---

## 5. Tests de pagination ajoutés (`PaginationIntegrityTest`, 11 tests)

| Test | Ce qui est vérifié |
|---|---|
| `emprunts_page_size_total_tri` | `size=3`, `content.size=3`, `totalElements=7`, `totalPages=3`, `number`, `last`, tri décroissant effectif ; page partielle (7 = 3+3+1) ; page hors bornes (contenu vide, `totalElements` conservé) |
| `emprunts_tri_ascendant_et_par_id` | tri `Sort.by("dateDebut").ascending()` et `Sort.by("id").descending()` réellement appliqués |
| `emprunts_filtre_statut_pagine` | filtre `statut`, `utilisateur+statut`, `statut+dateRetourPrevueBefore` |
| `reservations_page_et_filtres` | filtre `livre`, file FIFO (`dateReservation ASC`) |
| `pages_metier_totalElements` | `totalElements`/`totalPages` exacts pour amende, paiement, abonnement, notification, historique |
| `amende_count_sans_graphe` | 2 requêtes (page + COUNT) et **COUNT sans aucun join** |
| `paiement_count_query_trimmee` | **non-régression du bug INNER JOIN** : page 2 → 4 éléments, COUNT en LEFT JOIN sans `exemplaire`/`livre` |
| `count_badge_notifications_une_requete` | COUNT de badge = 1 seule requête |
| `contenu_de_page_mappable_hors_transaction` | **aucune `LazyInitializationException`** avec `open-in-view=false` : DTO Emprunt/Réservation/Historique + sérialisation Jackson Amende/Paiement/Abonnement/Notification |
| `page_triee_sur_colonne_de_jointure_sans_lie` | une page avec `Sort` reste sérialisable hors transaction |
| `index_de_pagination_presents_en_base` | les 23 index existent bien dans le schéma généré |

Le contexte Spring est **volontairement partagé** avec `FetchPlanIntegrityTest` (mêmes clés de
propriétés) : une seule création de schéma, réutilisation du `StatementInspector` (SQL réellement
émis), et le seed est idempotent par clé naturelle (`identifiant` / `ISBN`) pour rester exécutable
seul.

---

## 6. ⚠️ Concurrence d'écriture sur les fichiers (à lire par le lead et le `code-reviewer`)

Trois agents ont écrit simultanément dans `repository/` (**backend-developer** et moi) et
`frontend/`. Effets observés pendant l'exécution de cette tâche :

1. **Doublons de méthodes** : `findByUtilisateurId(Integer, Pageable)`,
   `findByUtilisateurIdAndStatut(…)`, `findByStatutAndDateRetourPrevueBefore(…)` (Emprunt),
   `findByUtilisateurIdAndStatut(…)` (Notification, Réservation), `findByEmpruntUtilisateurIdAndStatut(…)`
   (Amende), `findByUtilisateurIdOrderByDateMouvementDesc(…)` (Historique) ont été ajoutés **deux fois**
   → `cannot find symbol` + `method is already defined` en cascade.
   **Résolution :** j'ai retiré **mes** occurrences dupliquées et conservé celles du lead ; seules
   mes méthodes *uniques* subsistent (`EmpruntRepository.findByStatut(Statut, Pageable)`,
   `ReservationRepository.findByLivreId/…OrderByDateReservationAsc`, `NotificationRepository.findByStatut`,
   `AbonnementRepository.findByStatutPaiement/findByUtilisateurIdAndStatutPaiement`,
   `PaiementRepository.findAllByUtilisateurId` + correctif `countQuery`).
2. **Un `git stash` a été créé puis restauré** (`stash@{0}: WIP on dev`) et un `git checkout` a, à un
   moment, remis les modèles et repositories à l'état `HEAD` (index P2.3 perdus puis réappliqués).
   `git status` doit être relu avant le commit final.
3. `FetchPlanIntegrityTest` (P2.2) ne compilait plus après la suppression de la liste non paginée
   `PaiementRepository.findAllByUtilisateurId(Integer)` : corrigé (assertion portée sur la variante
   `Page`, ≤ 2 requêtes).

**Actions demandées au lead avant commit :**
- `git stash list` → supprimer/`pop` le stash `WIP on dev` s'il est obsolète (ne pas committer un état mixte).
- `git diff --stat` + `git status` → vérifier qu'aucun fichier n'est resté dans un état intermédiaire.
- Relancer `./mvnw -o clean test` **après** le gel des écritures (dernier run : 94 tests OK).

---

## 7. Recommandations

### Frontend (Angular) — aligné sur `P2.3_CONTRAT_PAGINATION_API.md`
- `number` est **0-based** ; `size` par défaut 10 ; envoyer `page` / `size` / `sort` (`sort=dateDebut,desc`
  accepté par Spring Data, y compris sur colonne de jointure : `sort=utilisateur.nom`).
- **Ne jamais dériver `totalPages` du nombre d'éléments reçus** : utiliser `totalElements` / `totalPages`
  du serveur (c'est précisément ce que le bug de COUNT cassait).
- Les `*ToOne` du DTO sont pré-chargés par `@EntityGraph` : pas de second appel HTTP par ligne.
- Conserver `size` ≤ 50 : au-delà, le `LIMIT/OFFSET` (et non un keyset) rend les dernières pages coûteuses.

### Backend
- **Ne jamais ajouter de collection (`@OneToMany`) à un `@EntityGraph` d'une méthode paginée** : Hibernate
  basculerait en pagination mémoire (les tests `fail_on_pagination_over_collection_fetch=true` le
  détectent), et le COUNT deviendrait faux (`DISTINCT` nécessaire).
- Toute nouvelle méthode paginée avec `@Query` + `JOIN FETCH` **doit** fournir un `countQuery` explicite
  (jamais avec `fetch`, jamais avec des jointures implicites sur association nullable).
- Éviter de réintroduire des listes non bornées (`List<X> findBy…`) sur les endpoints exposés : garder
  `Page<X>` et réserver les `List<>` aux usages internes bornés (ex. `findByDateFinBefore` pour un job).

### Base de données / Ops
- Garder `ddl-auto=validate` en prod (déjà le défaut) ; appliquer
  `Backend/db/migrations/V1__p2_3_indexes_pagination.sql` lors du passage en `validate`, puis vérifier
  avec `SHOW INDEX FROM emprunt;` ou la requête de contrôle en fin de script.
- Les recherches `LIKE '%…%'` (catalogue `livre.titre`/`auteur`/`categorie`) **ne peuvent pas** utiliser
  un index B-tree : si le catalogue dépasse ~50 k lignes, prévoir un index **FULLTEXT** MySQL
  (`MATCH … AGAINST`) ou `pg_trgm` — hors périmètre P2.3, à planifier.
- Pour des volumes très importants, la pagination `OFFSET` reste linéaire : envisager un
  **keyset pagination** (`WHERE (dateDebut, id) < (:lastDate, :lastId)`) sur `emprunt`/`historique`
  (colonnes déjà indexées), sans changer le contrat JSON.

---

## 8. Fichiers touchés par cet agent

| Fichier | Nature |
|---|---|
| `Backend/src/main/java/…/model/{Emprunt,Reservation,Amende,Paiement,Abonnement,Notification,Historique}.java` | `@Table(indexes = …)` — 23 index |
| `Backend/src/main/java/…/repository/EmpruntRepository.java` | `findByStatut(Statut, Pageable)` (+ nettoyage doublon / import `Page` dupliqué) |
| `Backend/src/main/java/…/repository/ReservationRepository.java` | `findByLivreId(Pageable)`, `findByLivreIdAndStatut(Pageable)`, `findByLivreIdAndStatutOrderByDateReservationAsc(Pageable)` |
| `Backend/src/main/java/…/repository/AmendeRepository.java` | dédoublonnage |
| `Backend/src/main/java/…/repository/PaiementRepository.java` | **correctif `countQuery` LEFT JOIN** |
| `Backend/src/main/java/…/repository/AbonnementRepository.java` | `findByStatutPaiement(Pageable)`, `findByUtilisateurIdAndStatutPaiement(Pageable)` |
| `Backend/src/main/java/…/repository/NotificationRepository.java` | `findByStatut(Statut, Pageable)` |
| `Backend/src/main/java/…/repository/HistoriqueRepository.java` | dédoublonnage |
| `Backend/src/test/java/…/repository/PaginationIntegrityTest.java` | **nouveau — 11 tests** |
| `Backend/src/test/java/…/repository/FetchPlanIntegrityTest.java` | adaptation à `Page<Paiement>` (1 test) |
| `Backend/db/migrations/V1__p2_3_indexes_pagination.sql` | **nouveau — script DBA idempotent** |

**Aucun commit, aucun push** — l'ensemble est laissé en working tree pour le `backend-developer`.
