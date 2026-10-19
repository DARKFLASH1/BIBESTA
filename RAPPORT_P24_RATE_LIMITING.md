# RAPPORT — P2.4.1 : Rate limiting / anti-brute-force du login

**Projet :** BIBESTA — Phase 2 / Étape 4
**Agents :** `database-developer` (conception persistance) + `backend-developer` (intégration, tests)
**Endpoint protégé :** `POST /api/auth/login`

## 1. Objectif

Bloquer les attaques par force brute sans introduire de dépendance externe
(Redis, Bucket4j…) et sans dégrader l'expérience des utilisateurs légitimes.

## 2. Arbitrage : mémoire vs base de données

| Critère | `ConcurrentHashMap` (mémoire) | Table `tentative_connexion` (retenu) |
|---|---|---|
| Complexité | Très faible | Faible/moyenne (JPA + purge) |
| Survit à un redémarrage | ❌ (protection remise à zéro) | ✅ |
| Multi-instances | ❌ (compteurs divergents) | ✅ (état partagé) |
| Dépendance | Aucune | Aucune (MySQL déjà présent) |
| Tests | Facile | H2 `create-drop` |

**Décision : persistance en base.** Le brief autorisait le `ConcurrentHashMap`
pour un MVP, mais une table coûte peu et évite qu'un simple redéploiement
annule la protection. L'état reste cohérent si l'application est répliquée.

## 3. Modèle

Table `tentative_connexion` (entité `LoginAttempt`) :

| Colonne | Type | Rôle |
|---|---|---|
| `id` | INT PK AI | Identifiant technique |
| `portee` | VARCHAR(20) | `IP` ou `IDENTIFIANT` |
| `cle` | VARCHAR(255) | IP, ou identifiant normalisé en minuscules |
| `echecs` | INT | Échecs consécutifs depuis la dernière fenêtre/reset |
| `derniere_tentative` | DATETIME | Fenêtre glissante |
| `bloque_jusqua` | DATETIME NULL | Fin du blocage |
| `purge_apres` | DATETIME | Date de purge par le job quotidien |

Contraintes : `UNIQUE (portee, cle)` (course au premier échec couverte),
index `idx_tentative_connexion_purge (purge_apres)`.

## 4. Règles

- `app.rate-limit.max-attempts` (défaut **5**) échecs consécutifs ;
- fenêtre `app.rate-limit.window-ms` (défaut **15 min**) ;
- blocage `app.rate-limit.block-ms` (défaut **15 min**), réponse **429** +
  en-tête `Retry-After` ;
- comptage **par IP et par identifiant** (changer d'IP ne contourne pas un
  blocage ciblant l'identifiant) ;
- un login réussi **réinitialise** les deux compteurs ;
- réponse de login plancherisée à `app.auth.min-response-ms` (défaut **300 ms**)
  pour limiter le canal temporel, en plus du hash BCrypt factice.

## 5. Concurrence

`SELECT … FOR UPDATE` (`findPourMiseAJour`) dans une transaction
`REQUIRES_NEW` par clé. La contrainte `UNIQUE` absorbe la course du tout
premier échec : en cas de `DataIntegrityViolationException`, le service
retente l'incrément (la ligne existe désormais).

## 6. Purge

`ScheduledTasks.tachesQuotidiennes()` (1 h du matin) appelle
`LoginAttemptService.purgerExpirees()` : suppression des lignes dont
`purge_apres` est dépassé. Évite la croissance illimitée de la table.

## 7. Migration

`Backend/db/migrations/V2__p2_4_tentative_connexion.sql` — idempotent
(`CREATE TABLE IF NOT EXISTS`), à appliquer pour les bases en
`ddl-auto=validate`. En dev / Docker (`ddl-auto=update`) et en tests H2
(`create-drop`), Hibernate crée la table depuis l'entité.

## 8. Tests

- `LoginAttemptServiceTest` (5 tests) : seuil, reset sur succès, blocage par
  identifiant depuis une autre IP, purge, plancher de temps de réponse.
- `ClientIpResolverTest` (4 tests) : `X-Forwarded-For`, `X-Real-IP`,
  `remoteAddr`, valeurs `unknown`.

## 9. Limite connue / suite

`X-Forwarded-For` / `X-Real-IP` ne sont fiables que derrière un reverse-proxy
de confiance (nginx du déploiement) qui écrase ces en-têtes. En exposition
directe, un attaquant pourrait les falsifier pour contourner le compteur IP ;
le compteur par identifiant reste toutefois efficace. Une option
`app.rate-limit.trust-proxy` pourra être ajoutée si le déploiement évolue.
