# BIBESTA — Documentation API REST

> Documentation complète des endpoints REST du backend BIBESTA (Spring Boot 3.3.5 / Java 17).
> Source de vérité : les contrôleurs (`Backend/src/main/java/com/bibliotheque/bibesta/controller/`).
> Dernière mise à jour : 20/10/2026 (Phase 5 — P5.5).

---

## Table des matières

1. [Conventions générales](#1-conventions-générales)
2. [Authentification](#2-authentification)
3. [Format de réponse standard](#3-format-de-réponse-standard)
4. [Réponses paginées](#4-réponses-paginées)
5. [Livres](#5-livres)
6. [Exemplaires](#6-exemplaires)
7. [Utilisateurs](#7-utilisateurs)
8. [Emprunts](#8-emprunts)
9. [Réservations](#9-réservations)
10. [Amendes](#10-amendes)
11. [Paiements](#11-paiements)
12. [Abonnements](#12-abonnements)
13. [Notifications](#13-notifications)
14. [Historique](#14-historique)
15. [Statistiques](#15-statistiques)
16. [Codes HTTP](#16-codes-http)
17. [Énumérations](#17-énumérations)
18. [Ordre de création des données de test](#18-ordre-de-création-des-données-de-test-postman--curl)

---

## 1. Conventions générales

- **Base URL** : `http://localhost:8080/api` (le backend définit `server.servlet.context-path=/api`)
  - Exemple réel : `POST http://localhost:8080/api/auth/login`
  - Les routes sont **en français** : `/livres`, `/emprunts`, `/reservations`…
- **Format** : JSON uniquement. Les requêtes avec corps doivent envoyer `Content-Type: application/json`.
- **Dates** : format ISO 8601 — `LocalDate` → `2026-10-20`, `LocalDateTime` → `2026-10-20T14:30:00`.
- **IDs** : entiers (`Integer`).
- **Message d'erreur standard** : toutes les erreurs gérées renvoient un objet `ApiError` :

```json
{
  "status": 404,
  "message": "Ressource non trouvée",
  "timestamp": "2026-10-20T14:30:00"
}
```

- En-têtes de sécurité : toute route non listée comme **Public** exige le header `Authorization: Bearer <token>` (cf. [section 2](#2-authentification)).

### Niveaux d'accès (rôles)

Le backend définit 4 rôles (enum `Utilisateur.Role`) :

| Rôle | Description |
|---|---|
| `BIBLIOTHECAIRE` | Personnel de la bibliothèque : accès total à la gestion |
| `ETUDIANT` | Lecteur inscrit (quota d'emprunts : 5 simultanés) |
| `ENSEIGNANT` | Lecteur inscrit (quota d'emprunts : 10 simultanés) |
| `PUBLIC` | Lecteur inscrit (quota d'emprunts : 3 simultanés) |

Quatre niveaux d'accès utilisés dans cette doc :

| Niveau | Signification |
|---|---|
| **Public** | Aucun token requis (login, catalogue de livres) |
| **Authentifié** | N'importe quel utilisateur connecté |
| **Propriétaire ou Bibliothécaire** | L'utilisateur concerné lui-même, ou tout `BIBLIOTHECAIRE` |
| **Bibliothécaire** | Rôle `BIBLIOTHECAIRE` exclusivement |

> ⚠️ La vérification « propriétaire ou bibliothécaire » est faite dans le code via `SecurityUtils.verifierAccesPropriete()`. En cas d'échec, la réponse est **400** avec message *« Accès refusé : vous ne pouvez consulter que vos propres données »* (et non 403, qui serait réservé à la violation d'un rôle).

---

## 2. Authentification

### Principe

1. Le client envoie son identifiant et son mot de passe à `POST /api/auth/login`.
2. Le serveur répond avec un **token JWT**. Durée de vie configurable via `JWT_EXPIRATION`
   (défaut applicatif : **30 minutes** ; `.env.example` livré : **24 heures**).
3. Le client inclut le token dans chaque requête suivante :

```
Authorization: Bearer eyJhbGciOiJIUzI1NiJ9...
```

4. Après expiration (token invalide/hors délai), toute requête protégée renvoie **401**. Il faut se reconnecter.

### `POST /api/auth/login`

Connexion — retourne un token JWT.

| | |
|---|---|
| **Accès** | Public |
| **Anti-brute-force** | Par IP **et** par identifiant. Trop de tentatives → `429` avec header `Retry-After: <secondes>`. |
| **Sécurité** | Échecs uniformes : identifiant inconnu, mot de passe faux et compte inactif renvoient **le même 401 avec le même message**, pour empêcher l'énumération des comptes. |

Corps de requête (`LoginRequest`) :

```json
{
  "identifiant": "admin",
  "motDePasse": "motDePasseClair"
}
```

| Champ | Type | Requis | Notes |
|---|---|:---:|---|
| `identifiant` | string | ✅ | Identifiant de connexion (distinct de l'email) |
| `motDePasse` | string | ✅ | En clair, haché/verifié côté serveur (BCrypt) |

Réponse **200** (`LoginResponse`) :

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "role": "BIBLIOTHECAIRE",
  "nom": "Admin",
  "prenom": "Bibliotheque",
  "identifiant": "admin",
  "id": 1
}
```

Codes HTTP :

| Code | Cas |
|---|---|
| 200 | Connexion réussie |
| 400 | Corps JSON illisible ou types invalides |
| 401 | Identifiant inconnu, mot de passe incorrect **ou** compte inactif (même réponse pour les 3 cas) |
| 429 | Trop de tentatives de connexion depuis cette IP / ce compte (header `Retry-After`) |

> Le mot de passe n'est jamais stocké ni retourné en clair (BCrypt + `@JsonIgnore`).

---

## 3. Format de réponse standard

- Les listes simples (sans pagination) renvoient un tableau JSON : `[{...}, {...}]`.
- Les listes volumineuses renvoient une **Page** Spring (cf. section 4).
- Les DTO de réponse n'exposent jamais l'entité JPA : jamais de mot de passe, jamais de relations complètes — uniquement les champs utiles (ex. `utilisateurNom`, `livreTitre`, sous-fiches imbriquées `utilisateur`/`livre` dans les réservations).
- Les écritures qui touchent plusieurs tables sont transactionnelles et historisées automatiquement.

---

## 4. Réponses paginées

La plupart des endpoints « listes » renvoient une `Page<E>` Spring, standardisée :

```json
{
  "content": [ { ... }, { ... } ],
  "totalElements": 48,
  "totalPages": 3,
  "size": 20,
  "number": 0,
  "first": true,
  "last": false
}
```

Paramètres de pagination (identiques partout) :

| Paramètre | Défaut | Rôle |
|---|---|---|
| `?page=` | `0` | Numéro de page (base 0) |
| `?size=` | `20` (défaut `PageableDefault`) ou `10` selon l'endpoint | Nombre d'éléments par page |
| `?sort=` | défini par endpoint (ex. `titre`, `id,desc`) | Tri ; répétable : `?sort=nom,asc&sort=id,desc` |

---

## 5. Livres

Entité : `Livre` — id, titre, auteur, edition, isbn, categorie, genre, langue, anneePublication, nombrePages, actif.
Catalogue public : seuls les livres **actifs** (`actif=true`) sont retournés.

### `GET /api/livres`

Liste tous les livres actifs (réponse complète, sans pagination). **Public.**

**Réponse 200** — tableau `LivreResponse` :

```json
{
  "id": 1,
  "titre": "Java pour les nuls",
  "auteur": "Barry Burd",
  "edition": "First Interactive",
  "isbn": "9782754065490",
  "categorie": "Informatique",
  "genre": "Technique",
  "langue": "Français",
  "anneePublication": 2021,
  "nombrePages": 456,
  "exemplairesDisponibles": 2
}
```

> `exemplairesDisponibles` est **calculé dynamiquement** (comptage groupé dans le service, pas de N+1).

Codes : `200`, `400`.

### `GET /api/livres/{id}`

Détail d'un livre par identifiant, avec son nombre d'exemplaires disponibles. **Public.**

| Param | Type | Position |
|---|---|---|
| `id` | Integer | chemin |

**Réponse 200** : `LivreResponse` (cf. ci-dessus).

Codes : `200`, `404`.

### `GET /api/livres/search`

Recherche multicritère (tous les critères sont optionnels, combinables). **Public.**

| Param | Type |
|---|---|
| `?titre=` | string |
| `?auteur=` | string |
| `?isbn=` | string |
| `?genre=` | string |
| `?langue=` | string |
| `?categorie=` | string |

**Réponse 200** : tableau `LivreResponse`.

Codes : `200`, `400`.

### `GET /api/livres/page`

Liste paginée. **Public.**

| Param | Défaut |
|---|---|
| `?page` | `0` |
| `?size` | `10` |
| `?sort` | `titre` (ascendant) |

**Réponse 200** : `Page<LivreResponse>`.

Codes : `200`, `400` (page/size invalides).

### `GET /api/livres/search/page`

Recherche paginée dans **titre, auteur et catégorie**. **Public.**

| Param | Défaut |
|---|---|
| `?query` | — (si absent, retourne la liste paginée) |
| `?page` | `0` |
| `?size` | `10` |

**Réponse 200** : `Page<LivreResponse>` (trié par `titre` ascendant).

Codes : `200`, `400`.

### `POST /api/livres`

Créer un livre. L'`actif` est forcément `true` à la création (le DTO ne l'expose pas). **Bibliothécaire.**

Corps (`LivreRequest`) :

```json
{
  "titre": "Clean Code",
  "auteur": "Robert C. Martin",
  "edition": "Pearson",
  "isbn": "9780132350884",
  "categorie": "Informatique",
  "genre": "Technique",
  "langue": "Français",
  "anneePublication": 2008,
  "nombrePages": 464
}
```

| Champ | Type | Requis | Notes |
|---|---|:---:|---|
| `titre` | string | ✅ | |
| `auteur` | string | ✅ | |
| `edition` | string | | |
| `isbn` | string | | Format validé : 10 ou 13 chiffres |
| `categorie` | string | | |
| `genre` | string | | |
| `langue` | string | | |
| `anneePublication` | Integer | | |
| `nombrePages` | Integer | | |

**Réponse 201** : `LivreResponse` (avec `exemplairesDisponibles = 0`).

Codes : `201`, `400` (validation, ISBN invalide), `401`, `403` (rôle insuffisant), `409` (conflit, ex. ISBN dupliqué en base).

### `PUT /api/livres/{id}`

Modifier un livre existant (mêmes champs que la création). **Bibliothécaire.**

**Réponse 200** : `LivreResponse` mis à jour (avec le comptage à jour).

Codes : `200`, `400`, `401`, `403`, `404` (id inexistant), `409`.

### `DELETE /api/livres/{id}`

**Désactivation logique** du livre (`actif = false`, aucune suppression physique — RG13). **Bibliothécaire.**

> RG14 : un livre avec au moins un emprunt en cours ne peut pas être désactivé (réponse **400**).

**Réponse 204** : sans corps.

Codes : `204`, `400` (emprunt en cours), `401`, `403`, `404`.

---

## 6. Exemplaires

Entité : `Exemplaire` — id, numExemplaire, etatPhysique, statutDisponibilite, livre (deux enums séparées, cf. [Énumérations](#17-énumérations)).
Réponse **aplatie** (`ExemplaireResponse`) :

```json
{
  "id": 10,
  "numExemplaire": "L1-E1",
  "etatPhysique": "BON_ETAT",
  "statutDisponibilite": "DISPONIBLE",
  "livreId": 1,
  "livreTitre": "Clean Code",
  "livreAuteur": "Robert C. Martin"
}
```

### `GET /api/exemplaires`

Liste paginée de tous les exemplaires. **Authentifié.**

**Réponse 200** : `Page<ExemplaireResponse>` (défaut : `size=20`, tri `id` descendant).

Codes : `200`, `400`, `401`.

### `GET /api/exemplaires/{id}`

Détail d'un exemplaire. **Authentifié.**

**Réponse 200** : `ExemplaireResponse`.

Codes : `200`, `401`, `404`.

### `GET /api/exemplaires/livre/{livreId}`

Exemplaires (paginés) d'un livre. **Authentifié.**

**Réponse 200** : `Page<ExemplaireResponse>` (défaut : `size=20`, tri `id` descendant).

Codes : `200`, `400`, `401`.

### `GET /api/exemplaires/livre/{livreId}/disponibles`

Exemplaires disponibles (`DISPONIBLE`) d'un livre — sert à choisir un exemplaire pour un emprunt. **Authentifié.**

**Réponse 200** : tableau `ExemplaireResponse`.

Codes : `200`, `400`, `401`.

### `POST /api/exemplaires/livre/{livreId}`

Créer un exemplaire rattaché à un livre. **Bibliothécaire.**

Corps (`ExemplaireRequest`) :

```json
{
  "numExemplaire": "L1-E3",
  "etatPhysique": "BON_ETAT",
  "statutDisponibilite": "DISPONIBLE"
}
```

| Champ | Type | Valeurs |
|---|---|---|
| `numExemplaire` | string | identifiant physique (cote) |
| `etatPhysique` | enum | `BON_ETAT` \| `USAGE` \| `ENDOMMAGE` \| `PERDU` |
| `statutDisponibilite` | enum | `DISPONIBLE` \| `EMPRUNTE` \| `RESERVE` \| `EN_REPARATION` |

**Réponse 201** : `ExemplaireResponse`.

Codes : `201`, `400` (validation / enum inconnue / livre inexistant), `404`, `401`, `403`.

### `PATCH /api/exemplaires/{id}/etat`

Changer le statut de disponibilité d'un exemplaire (modification partielle). **Bibliothécaire.**

| Param | Type | Position | Valeurs |
|---|---|---|---|
| `id` | Integer | chemin | |
| `nouvelEtat` | enum | query string | `DISPONIBLE` \| `EMPRUNTE` \| `RESERVE` \| `EN_REPARATION` |

Exemple : `PATCH /api/exemplaires/10/etat?nouvelEtat=EN_REPARATION`

**Réponse 200** : `ExemplaireResponse` mis à jour.

Codes : `200`, `400` (enum invalide, état de transition interdit), `401`, `403`, `404`.

### `DELETE /api/exemplaires/{id}`

Supprimer physiquement un exemplaire. **Bibliothécaire.**

> RG15 : un exemplaire actuellement emprunté ne peut pas être supprimé (réponse **400**).

**Réponse 204** : sans corps.

Codes : `204`, `400` (emprunt en cours), `401`, `403`, `404`.

---

## 7. Utilisateurs

Entité : `Utilisateur` — id, nom, prenom, dateNaissance, sexe, email, identifiant, contact, motDePasse (haché, jamais renvoyé), role, statut (ACTIF / SUSPENDU / DESACTIVE).
Suppression = **désactivation logique** uniquement (RG13).

Tous les endpoints de cette section sont **Bibliothécaire**.

### `GET /api/utilisateurs`

Liste simple de tous les utilisateurs.

**Réponse 200** : tableau `UtilisateurResponse`.

Codes : `200`, `401`, `403`.

### `GET /api/utilisateurs/page`

Liste paginée.

| Param | Défaut |
|---|---|
| `?page` | `0` |
| `?size` | `10` |

**Réponse 200** : `Page<UtilisateurResponse>`.

Codes : `200`, `400`, `401`, `403`.

### `GET /api/utilisateurs/{id}`

Détail d'un utilisateur (sans mot de passe).

**Réponse 200** : `UtilisateurResponse`.

Codes : `200`, `401`, `403`, `404`.

### `POST /api/utilisateurs`

Créer un utilisateur (lecteur ou bibliothécaire). **Bibliothécaire.**

> Le mot de passe est exigé à la création (une chaîne vide est refusée ; à l'édition en revanche, `motDePasse=''` signifie « ne pas changer le mot de passe »).

Corps (`UtilisateurRequest`) :

```json
{
  "nom": "Dupont",
  "prenom": "Marie",
  "email": "marie.dupont@exemple.bj",
  "identifiant": "mdupont",
  "motDePasse": "MotDePasseFort123",
  "contact": "+22901971234567",
  "dateNaissance": "2001-05-14",
  "sexe": "F",
  "role": "ETUDIANT"
}
```

| Champ | Type | Requis | Validation |
|---|---|:---:|---|
| `nom` | string | ✅ | `@NotBlank` |
| `prenom` | string | ✅ | `@NotBlank` |
| `email` | string | ✅ | `@Email` |
| `identifiant` | string | ✅ | 3 à 50 caractères |
| `motDePasse` | string | ✅ (création) | reçu en clair → haché BCrypt dans le service |
| `contact` | string | | |
| `dateNaissance` | `LocalDate` | | format `AAAA-MM-JJ` |
| `sexe` | string | | |
| `role` | enum | | `BIBLIOTHECAIRE` \| `ETUDIANT` \| `ENSEIGNANT` \| `PUBLIC` |

**Réponse 201** : `UtilisateurResponse` (sans mot de passe).

Codes : `201`, `400` (validation, identifiant/email déjà pris → champs uniques), `401`, `403`, `409` (doublon).

### `PUT /api/utilisateurs/{id}`

Modifier un utilisateur. **Bibliothécaire.**

Corps : `UtilisateurRequest` (mêmes champs qu'à la création). À l'édition, une chaîne vide dans `motDePasse` signifie « conserver le mot de passe actuel » ; toute autre valeur est re-hachée. Le `role` est modifiable.

**Réponse 200** : `UtilisateurResponse`.

Codes : `200`, `400`, `401`, `403`, `404`, `409`.

### `DELETE /api/utilisateurs/{id}`

**Désactivation logique** (`statut = DESACTIVE`, jamais de suppression physique — RG13). **Bibliothécaire.**

**Réponse 204** : sans corps.

Codes : `204`, `400`, `401`, `403`, `404`.

---

## 8. Emprunts

Entité : `Emprunt` — id, dateDebut, dateRetourPrevue, dateRetourReelle, statut (EN_COURS / RETOURNE / EN_RETARD), utilisateur, exemplaire.
Durée standard : **14 jours**. Retard → amende automatique de 100 FCFA/jour (RG7).

Réponse `EmpruntResponse` :

```json
{
  "id": 100,
  "dateDebut": "2026-10-01",
  "dateRetourPrevue": "2026-10-15",
  "dateRetourReelle": null,
  "statut": "EN_COURS",
  "utilisateurId": 5,
  "utilisateurNom": "Dupont",
  "utilisateurPrenom": "Marie",
  "livreId": 1,
  "livreTitre": "Clean Code",
  "livreAuteur": "Robert C. Martin",
  "exemplaireNumero": "L1-E1"
}
```

### Création d'un emprunt — règles automatiques (RG1 à RG7)

Le service vérifie **toutes** ces conditions à la création, et renvoie `400` avec un message métier si l'une échoue :

1. Exemplaire `DISPONIBLE` (RG1)
2. Utilisateur avec un **abonnement actif et payé** (RG2)
3. Aucune amende impayée (RG3)
4. Quota respecté selon le rôle : `PUBLIC=3`, `ETUDIANT=5`, `ENSEIGNANT=10`, `BIBLIOTHECAIRE=10` (RG4)
5. Compte utilisateur `ACTIF` (RG5)
6. `dateRetourPrevue = dateDebut + 14 jours` (RG6)

### `GET /api/emprunts`

Liste paginée de tous les emprunts. **Bibliothécaire.**

**Réponse 200** : `Page<EmpruntResponse>` (défaut : `size=20`, tri `id` descendant).

Codes : `200`, `401`, `403`.

### `GET /api/emprunts/{id}`

Détail d'un emprunt. **Bibliothécaire.**

**Réponse 200** : `EmpruntResponse`.

Codes : `200`, `401`, `403`, `404`.

### `GET /api/emprunts/utilisateur/{utilisateurId}`

Emprunts d'un utilisateur (paginés). **Propriétaire ou Bibliothécaire.**

**Réponse 200** : `Page<EmpruntResponse>`.

Codes : `200`, `400` (accès non-propriétaire), `401`, `404`.

### `GET /api/emprunts/utilisateur/{utilisateurId}/en-cours`

Emprunts `EN_COURS` d'un utilisateur (paginés). **Propriétaire ou Bibliothécaire.**

**Réponse 200** : `Page<EmpruntResponse>`.

Codes : `200`, `400`, `401`, `404`.

### `GET /api/emprunts/en-retard`

Emprunts `EN_RETARD` (paginés, du plus urgent au moins urgent). **Bibliothécaire.**

**Réponse 200** : `Page<EmpruntResponse>` (défaut : `size=20`, tri `dateRetourPrevue` ascendant).

Codes : `200`, `401`, `403`.

### `GET /api/emprunts/recent`

Les N emprunts les plus récents (pour le tableau de bord). **Bibliothécaire.**

| Param | Type | Défaut |
|---|---|---|
| `?size` | Integer | `5` |

**Réponse 200** : tableau `EmpruntResponse`.

Codes : `200`, `400`, `401`, `403`.

### `POST /api/emprunts`

Créer un emprunt (applique RG1→RG7 ci-dessus). **Bibliothécaire.**

Corps (`EmpruntRequest`) :

```json
{
  "utilisateurId": 5,
  "exemplaireId": 10
}
```

| Champ | Type | Requis |
|---|---|:---:|
| `utilisateurId` | Integer | ✅ |
| `exemplaireId` | Integer | ✅ |

Effets automatiques :

- Exemplaire passe à `EMPRUNTE`.
- Notification `EMPRUNT` envoyée à l'utilisateur.
- Ligne `Historique` type `EMPRUNT` créée.

**Réponse 201** : `EmpruntResponse` créé.

Codes : `201`, `400` **si** une des règles RG1→RG7 est violée (quota épuisé, abonnement non payé, amende impayée, exemplaire indisponible, compte suspendu…), `401`, `403`, `404`.

### `PUT /api/emprunts/{id}/retour`

Enregistrer le retour d'un emprunt. **Bibliothécaire.**

Effets automatiques :

- `dateRetourReelle` remplie, statut → `RETOURNE`.
- Exemplaire repasse à `DISPONIBLE`.
- **Retard** : amende créée automatiquement (100 FCFA/jour, RG7) + notification `AMENDE`.
- Exemplaire redevenu disponible : **première réservation en attente du livre** passée à `CONFIRMEE` (file FIFO, RG8/RG9) et exemplaire verrouillé à `RESERVE` 48h.
- Notifications `RETOUR` (sans retard) + ligne `Historique` `RETOUR`.

**Réponse 200** : `EmpruntResponse` mis à jour.

Codes : `200`, `400` (déjà retourné), `401`, `403`, `404`.

### `PUT /api/emprunts/retards/update`

Déclenche manuellement la tâche planifiée de mise à jour des retards (les emprunts dont `dateRetourPrevue < aujourd'hui` passent à `EN_RETARD` + notification). **Bibliothécaire.**

**Réponse 200** : corps texte (compteur d'emprunts mis à jour).

Codes : `200`, `401`, `403`.

---

## 9. Réservations

Entité : `Reservation` — id, dateReservation, dateConfirmation, statut (EN_ATTENTE / CONFIRMEE / ANNULEE), utilisateur, livre (on réserve un **livre**, pas un exemplaire — RG11 : un même utilisateur ne peut réserver deux fois le même livre).

Réponse `ReservationResponse` — structure **imbriquée** (attendue par le frontend Angular) :

```json
{
  "id": 30,
  "dateReservation": "2026-10-15",
  "dateConfirmation": null,
  "statut": "EN_ATTENTE",
  "utilisateur": { "id": 5, "nom": "Dupont", "prenom": "Marie", "identifiant": "mdupont" },
  "livre": { "id": 1, "titre": "Clean Code", "auteur": "Robert C. Martin" }
}
```

> `dateConfirmation` est `null` tant que la réservation est `EN_ATTENTE` ; renseignée à la `CONFIRMEE` (déclenche l'expiration des 48h).

### `GET /api/reservations`

Toutes les réservations (paginées). **Bibliothécaire.**

**Réponse 200** : `Page<ReservationResponse>` (défaut : `size=20`, tri `id` descendant).

Codes : `200`, `401`, `403`.

### `GET /api/reservations/{id}`

Détail d'une réservation. **Bibliothécaire.**

**Réponse 200** : `ReservationResponse`.

Codes : `200`, `401`, `403`, `404`.

### `GET /api/reservations/utilisateur/{utilisateurId}`

Réservations d'un utilisateur (paginées). **Propriétaire ou Bibliothécaire.**

**Réponse 200** : `Page<ReservationResponse>`.

Codes : `200`, `400` (non-propriétaire), `401`, `404`.

### `GET /api/reservations/utilisateur/{utilisateurId}/en-attente`

Réservations `EN_ATTENTE` d'un utilisateur (paginées, ordre FIFO sur `dateReservation`). **Propriétaire ou Bibliothécaire.**

**Réponse 200** : `Page<ReservationResponse>`.

Codes : `200`, `400`, `401`, `404`.

### `POST /api/reservations`

Créer une réservation (params dans la query string, pas de corps JSON). **Propriétaire ou Bibliothécaire** — un lecteur ne peut réserver que pour lui-même.

Exemple : `POST /api/reservations?utilisateurId=5&livreId=1`

| Param | Type | Position | Requis |
|---|---|---|:---:|
| `utilisateurId` | Integer | query | ✅ |
| `livreId` | Integer | query | ✅ |

Effets automatiques :

- Statut initial : `EN_ATTENTE` (toujours — la confirmation vers `CONFIRMEE` survient séparément, via le retour d'un exemplaire, la confirmation manuelle ou la tâche planifiée).
- Notification `RESERVATION` envoyée.
- Ligne `Historique` type `RESERVATION` créée.

**Réponse 201** : `ReservationResponse` créée.

Codes :
| Code | Cas |
|---|---|
| 201 | Création réussie |
| 400 | Utilisateur non `ACTIF` (RG5, ex. compte suspendu), réservation `EN_ATTENTE` déjà existante pour ce même livre (RG11), accès non-propriétaire |
| 401 | Token manquant/expiré |
| 404 | Utilisateur ou livre introuvable |

### `PUT /api/reservations/{id}/annuler`

Annuler une réservation. **Propriétaire ou Bibliothécaire** (vérification sur le propriétaire de la réservation). La prochaine réservation de la file peut alors être confirmée.

**Réponse 200** : `ReservationResponse` avec `statut = ANNULEE`.

Codes : `200`, `400` (déjà annulée, ou non-propriétaire), `401`, `404`.

### `PUT /api/reservations/confirmer/{livreId}`

Déclenche manuellement la confirmation FIFO pour un livre : si un exemplaire du livre est `DISPONIBLE`, la première réservation `EN_ATTENTE` (par date) passe à `CONFIRMEE` et l'exemplaire est verrouillé. **Bibliothécaire.**

**Réponse 200** : corps texte — `'Réservations vérifiées et confirmées'`.

> Comportement silencieux : le service ne renvoie pas d'erreur si aucun exemplaire n'est `DISPONIBLE`, ou si aucune réservation n'est `EN_ATTENTE` pour ce livre (simplement « rien à confirmer »).

Codes : `200`, `401`, `403`.

> Automatisme nocturne : toute réservation `CONFIRMEE` non retirée dans les 48h passe à `ANNULEE`, l'exemplaire est libéré et la réservation suivante confirmée (RG10).

---

## 10. Amendes

Entité : `Amende` — id, montant, raison, date, statut (EN_ATTENTE / PAYEE / ANNULEE), emprunt. Tarif standard : **100 FCFA/jour de retard** (RG7).

Réponse `AmendeResponse` — imbriquée (attendue par le frontend) :

```json
{
  "id": 60,
  "montant": 300.00,
  "raison": "Retard de 3 jours",
  "date": "2026-10-18",
  "statut": "EN_ATTENTE",
  "emprunt": {
    "id": 100,
    "utilisateur": { "id": 5, "nom": "Dupont", "prenom": "Marie" },
    "exemplaire": { "numExemplaire": "L1-E1", "livre": { "titre": "Clean Code" } }
  }
}
```

### `GET /api/amendes`

Toutes les amendes (paginées). **Bibliothécaire.**

**Réponse 200** : `Page<AmendeResponse>` (défaut : `size=20`, tri `id` descendant).

Codes : `200`, `401`, `403`.

### `GET /api/amendes/{id}`

Détail d'une amende. **Bibliothécaire.**

**Réponse 200** : `AmendeResponse`.

Codes : `200`, `401`, `403`, `404`.

### `GET /api/amendes/utilisateur/{utilisateurId}`

Amendes d'un utilisateur (paginées). **Propriétaire ou Bibliothécaire.**

**Réponse 200** : `Page<AmendeResponse>`.

Codes : `200`, `400` (non-propriétaire), `401`, `404`.

### `GET /api/amendes/utilisateur/{utilisateurId}/en-attente`

Amendes `EN_ATTENTE` (impayées) d'un utilisateur (paginées). **Propriétaire ou Bibliothécaire.**

**Réponse 200** : `Page<AmendeResponse>`.

Codes : `200`, `400`, `401`, `404`.

### `POST /api/amendes/emprunt/{empruntId}`

Créer **manuellement** une amende (normalement automatique au retour en retard — RG7). **Bibliothécaire.**

| Param | Type | Position |
|---|---|---|
| `empruntId` | Integer | chemin |

Méthodes utiles de la création :

- Montant = `TARIF_PAR_JOUR` x nombre de jours de retard (100 FCFA/jour par défaut dans le service), exemple de raison : *"Retard de 3 jour(s). Tarif : 100 FCFA/jour."*.
- Notification `AMENDE` envoyée à l'utilisateur.
- Une seule amende par emprunt (contrôle en amont).

**Réponse 201** : `AmendeResponse` créée.

Codes : `201`, `400` (emprunt inexistant), **`409`** (une amende existe déjà pour cet emprunt, ou aucun retard détecté sur l'emprunt), `401`, `403`.

### `PATCH /api/amendes/{id}/payee`

Marquer une amende comme `PAYEE`. Pour un paiement tracé avec méthode d'encaissement, utiliser plutôt [`POST /api/paiements/amende/{amendeId}`](#post-apipaiementsamendeamendeid). Transactionnel (amende + historique). **Bibliothécaire.**

**Réponse 200** : `AmendeResponse` avec `statut = PAYEE`.

Codes : `200`, `400` (déjà payée/annulée), `401`, `403`, `404`.

### `PATCH /api/amendes/{id}/annuler`

Annuler une amende (`statut = ANNULEE`). **Bibliothécaire.**

**Réponse 200** : `AmendeResponse` avec `statut = ANNULEE`.

Codes : `200`, `400` (déjà payée — une amende payée n'est plus annulable), `401`, `403`, `404`.

---

## 11. Paiements

Entité : `Paiement` — id, montant, datePaiement, methodePaiement (ESPECES / MOBILE_MONEY / CARTE_BANCAIRE), statut (EFFECTUE / ANNULE / EN_ATTENTE), abonnement ou amende lié (toujours l'un des deux — RG12).
**RG12 : un paiement règle soit un abonnement, soit une amende — jamais les deux.** Le DTO expose donc `abonnementId` ou `amendeId` (l'un des deux est `null`).

Réponse `PaiementResponse` :

```json
{
  "id": 80,
  "montant": 5000.00,
  "datePaiement": "2026-10-18",
  "methodePaiement": "ESPECES",
  "statut": "EFFECTUE",
  "abonnementId": 12,
  "amendeId": null,
  "utilisateurId": 5
}
```

### `GET /api/paiements`

Tous les paiements (paginés). **Bibliothécaire.**

**Réponse 200** : `Page<PaiementResponse>` (défaut : `size=20`, tri `id` descendant).

Codes : `200`, `401`, `403`.

### `GET /api/paiements/{id}`

Détail d'un paiement. **Bibliothécaire.**

**Réponse 200** : `PaiementResponse`.

Codes : `200`, `401`, `403`, `404`.

### `GET /api/paiements/utilisateur/{utilisateurId}`

Tous les paiements d'un utilisateur (abonnements **et** amendes — requête combinée). **Propriétaire ou Bibliothécaire.**

**Réponse 200** : `Page<PaiementResponse>`.

Codes : `200`, `400` (non-propriétaire), `401`, `404`.

### `POST /api/paiements/abonnement/{abonnementId}`

Payer un abonnement. **Bibliothécaire.**

Exemple : `POST /api/paiements/abonnement/12?methodePaiement=ESPECES`

| Param | Type | Position | Valeurs |
|---|---|---|---|
| `abonnementId` | Integer | chemin | |
| `methodePaiement` | enum | query | `ESPECES` \| `MOBILE_MONEY` \| `CARTE_BANCAIRE` |

Effets automatiques :

- `statutPaiement` de l'abonnement → `PAYE` (l'utilisateur devient solvable et peut emprunter — RG2).
- Notification `PAIEMENT` envoyée.
- Ligne `Historique` type `PAIEMENT` créée.

**Réponse 201** : `PaiementResponse` (`abonnementId` renseigné, `amendeId = null`).

Codes : `201`, `400` (abonnement déjà `PAYE`, méthode inconnue), `401`, `403`, `404` (abonnement introuvable).

### `POST /api/paiements/amende/{amendeId}`

Payer une amende. **Bibliothécaire.**

Exemple : `POST /api/paiements/amende/60?methodePaiement=MOBILE_MONEY`

| Param | Type | Position | Valeurs |
|---|---|---|---|
| `amendeId` | Integer | chemin | |
| `methodePaiement` | enum | query | `ESPECES` \| `MOBILE_MONEY` \| `CARTE_BANCAIRE` |

Effets automatiques :

- Statut de l'amende → `PAYEE` (l'utilisateur est à nouveau éligible à l'emprunt — RG3).
- Notification `PAIEMENT` + Historique `PAIEMENT`.

**Réponse 201** : `PaiementResponse` (`amendeId` renseigné, `abonnementId = null`).

Codes : `201`, `400` (amende déjà payée/annulée, méthode inconnue), `401`, `403`, `404` (amende introuvable).

### `PATCH /api/paiements/{id}/annuler`

Annuler un paiement (`statut = ANNULE`). **Bibliothécaire.**

Effets automatiques :

- Si le paiement concernait un **abonnement** et qu'il n'existe aucun autre paiement `EFFECTUE` pour cet abonnement : le `statutPaiement` de l'abonnement repasse à `EN_ATTENTE`.
- Si le paiement concernait une **amende** : le statut de l'amende repasse à `EN_ATTENTE` (elle redevient « impayée »).

> Dans les deux cas, ce « rollback » n'a lieu que si aucun **autre paiement `EFFECTUE`** ne couvre déjà la ressource.

**Réponse 200** : `PaiementResponse` avec `statut = ANNULE`.

Codes : `200`, `400` (paiement déjà annulé ou jamais effectué — *seul un paiement `EFFECTUE` peut être annulé*), `401`, `403`, `404` (paiement introuvable).

---

## 12. Abonnements

Entité : `Abonnement` — id, type, dateDebut, dateFin, montant, statutPaiement (EN_ATTENTE / PAYE / EXPIRE), utilisateur.

Réponse `AbonnementResponse` (sous-fiche utilisateur aplatie, sans données sensibles) :

```json
{
  "id": 12,
  "type": "ANNUEL",
  "dateDebut": "2026-09-01",
  "dateFin": "2027-08-31",
  "statutPaiement": "PAYE",
  "montant": 5000.00,
  "utilisateur": { "id": 5, "nom": "Dupont", "prenom": "Marie", "identifiant": "mdupont" }
}
```

### `GET /api/abonnements`

Tous les abonnements (paginés). **Bibliothécaire.**

**Réponse 200** : `Page<AbonnementResponse>` (défaut : `size=20`, tri `id` descendant).

Codes : `200`, `401`, `403`.

### `GET /api/abonnements/{id}`

Détail d'un abonnement. **Bibliothécaire.**

**Réponse 200** : `AbonnementResponse`.

Codes : `200`, `401`, `403`, `404`.

### `GET /api/abonnements/utilisateur/{utilisateurId}`

Abonnements d'un utilisateur (paginés, renouvellements inclus). **Propriétaire ou Bibliothécaire.**

**Réponse 200** : `Page<AbonnementResponse>`.

Codes : `200`, `400` (non-propriétaire), `401`, `404`.

### `GET /api/abonnements/utilisateur/{utilisateurId}/actif`

Vérifie si l'utilisateur a **un abonnement actif et payé** (RG2). **Propriétaire ou Bibliothécaire.** Sert aussi en interne avant autoriser un emprunt.

**Réponse 200** : booléen brut — `true` ou `false`.

Codes : `200`, `401`, `400` (non-propriétaire).

### `POST /api/abonnements/utilisateur/{utilisateurId}`

Créer un abonnement pour un utilisateur. Le client **ne définit pas** lui-même l'id ni l'utilisateur (défini par le chemin). **Bibliothécaire.**

Corps (`AbonnementRequest`) :

```json
{
  "type": "ANNUEL",
  "dateDebut": "2026-09-01",
  "dateFin": "2027-08-31",
  "statutPaiement": "EN_ATTENTE",
  "montant": 5000.00
}
```

| Champ | Type | Requis | Notes |
|---|---|:---:|---|
| `type` | string | ✅ | identifiant libre du type d'abonnement |
| `dateDebut` | `LocalDate` | ✅ | |
| `dateFin` | `LocalDate` | ✅ | si `> dateDebut` recommandé ; sinon notification d'erreur métier |
| `statutPaiement` | enum | — | `EN_ATTENTE` \| `PAYE` \| `EXPIRE` (défaut : `EN_ATTENTE`) |
| `montant` | `BigDecimal` | ✅ | `> 0` |

**Réponse 201** : `AbonnementResponse`.

Codes : `201`, `400` (validation, utilisateur inexistant), `401`, `403`, `404`.

### `PATCH /api/abonnements/{id}/statut`

Changer le statut de paiement. **Bibliothécaire.** Exemple : `PATCH /api/abonnements/12/statut?nouveauStatut=PAYE`

| Param | Type | Position | Valeurs |
|---|---|---|---|
| `id` | Integer | chemin | |
| `nouveauStatut` | enum | query | `EN_ATTENTE` \| `PAYE` \| `EXPIRE` |

**Réponse 200** : `AbonnementResponse` mise à jour.

Codes : `200`, `401`, `403`, `404`.

### `DELETE /api/abonnements/{id}`

Supprimer physiquement un abonnement. **Bibliothécaire.**

**Réponse 204** : sans corps.

Codes : `204`, `401`, `403`, `404`.

> Tâche nocturne : les abonnements `PAYE` dont `dateFin` est dépassée passent automatiquement à `EXPIRE`, + notification `ABONNEMENT_EXPIRE` et rappel `RAPPEL_ABONNEMENT` à J-7.

---

## 13. Notifications

Entité : `Notification` — id, type, contenu, date, statut (LU / NON_LU), utilisateur.

Les 12 types de notification (enum `Notification.Type`) : `EMPRUNT`, `RETOUR`, `RETARD`, `RESERVATION`, `RESERVATION_DISPONIBLE`, `RESERVATION_EXPIREE`, `AMENDE`, `PAIEMENT`, `ANNULATION`, `RAPPEL_RETOUR`, `ABONNEMENT_EXPIRE`, `RAPPEL_ABONNEMENT`.

Réponse `NotificationResponse` :

```json
{
  "id": 700,
  "type": "EMPRUNT",
  "contenu": "Emprunt de \"Clean Code\" enregistré (retour prévu le 2026-10-15).",
  "date": "2026-10-01",
  "statut": "NON_LU",
  "utilisateurId": 5,
  "utilisateurNom": "Dupont",
  "utilisateurPrenom": "Marie"
}
```

### `GET /api/notifications/utilisateur/{utilisateurId}`

Notifications d'un utilisateur (paginées, tri `id` descendant). **Propriétaire ou Bibliothécaire.**

**Réponse 200** : `Page<NotificationResponse>`.

Codes : `200`, `400` (non-propriétaire), `401`.

### `GET /api/notifications/utilisateur/{utilisateurId}/non-lues`

Notifications `NON_LU` (paginées). **Propriétaire ou Bibliothécaire.**

**Réponse 200** : `Page<NotificationResponse>`.

Codes : `200`, `400`, `401`.

### `GET /api/notifications/utilisateur/{utilisateurId}/count`

Nombre de notifications `NON_LU` (pour le badge du frontend). **Propriétaire ou Bibliothécaire.**

**Réponse 200** : nombre brut — `7`

Codes : `200`, `401`, `400` (non-propriétaire).

### `POST /api/notifications/utilisateur/{utilisateurId}`

Créer manuellement une notification (params en query string). **Bibliothécaire.**

Exemple : `POST /api/notifications/utilisateur/5?type=EMPRUNT&contenu=Bonjour`

| Param | Type | Position | Valeurs |
|---|---|---|---|
| `utilisateurId` | Integer | chemin | |
| `type` | enum-string | query | une valeur de l'enum `Type` ci-dessus |
| `contenu` | string | query | texte libre |

**Réponse 201** : `NotificationResponse`.

Codes : `201`, `400` (type inconnu, utilisateur inexistant), `401`, `403`, `404`.

### `PATCH /api/notifications/{id}/lue`

Marquer une notification comme `LU`. **Authentifié** — avec vérification de propriété (la notification doit appartenir à l'utilisateur connecté, sinon `400`).

**Réponse 200** : `NotificationResponse` avec `statut = LU`.

Codes : `200`, `400` (non-propriétaire), `401`, `404`.

### `PATCH /api/notifications/utilisateur/{utilisateurId}/toutes-lues`

Marquer toutes les notifications d'un utilisateur comme lues. **Propriétaire ou Bibliothécaire.**

**Réponse 200** : corps texte — `'Toutes les notifications marquées comme lues'`.

Codes : `200`, `400` (non-propriétaire), `401`.

### `DELETE /api/notifications/{id}`

Supprimer une notification. **Bibliothécaire.**

**Réponse 204** : sans corps.

Codes : `204`, `401`, `403`, `404`.

---

## 14. Historique

Entité : `Historique` — id, dateMouvement, type, description, utilisateur, emprunt, livre, reservation.
Trace **automatique** de toutes les actions. Les relations sont aplatis en identifiants + noms.

Réponse `HistoriqueResponse` :

```json
{
  "id": 900,
  "dateMouvement": "2026-10-01T14:32:11",
  "type": "EMPRUNT",
  "description": "Marie Dupont a emprunté \"Clean Code\" (exemplaire L1-E1).",
  "utilisateurId": 5,
  "utilisateurNom": "Dupont",
  "utilisateurPrenom": "Marie",
  "empruntId": 100,
  "livreId": 1,
  "livreTitre": "Clean Code",
  "reservationId": null
}
```

Types possibles : `EMPRUNT`, `RETOUR`, `RESERVATION`, `ANNULATION`, `PAIEMENT`, `CONNEXION`.

Tous les endpoints de cette section sont **Bibliothécaire**.

### `GET /api/historique`

Tout l'historique, paginé (tri `dateMouvement` descendant — les plus récents d'abord).

**Réponse 200** : `Page<HistoriqueResponse>`.

Codes : `200`, `401`, `403`.

### `GET /api/historique/{id}`

Détail d'une entrée.

**Réponse 200** : `HistoriqueResponse`.

Codes : `200`, `401`, `403`, `404`.

### `GET /api/historique/utilisateur/{utilisateurId}`

Historique d'un utilisateur (paginé).

**Réponse 200** : `Page<HistoriqueResponse>`.

Codes : `200`, `401`, `403`, `404`.

### `GET /api/historique/livre/{livreId}`

Historique d'un livre (paginé).

**Réponse 200** : `Page<HistoriqueResponse>`.

Codes : `200`, `401`, `403`, `404`.

### `GET /api/historique/type/{type}`

Historique filtré par type (paginé, tri `dateMouvement` descendant). `type` est insensible à la casse dans la requête de service (valeur de l'enum ci-dessus dans l'URL).

Exemple : `GET /api/historique/type/EMPRUNT`

**Réponse 200** : `Page<HistoriqueResponse>`.

Codes : `200`, `400` (type inconnu), `401`, `403`.

---

## 15. Statistiques

### `GET /api/statistiques/dashboard`

Tableau de bord complet du bibliothécaire : compteurs de livres/exemplaires/emprunts/réservations, montant des amendes, utilisateurs par rôle, évolution des emprunts sur 6 mois et top 5 des livres les plus empruntés. **Bibliothécaire.**

**Réponse 200** — `StatistiqueResponse` :

```json
{
  "totalLivres": 48,
  "totalExemplaires": 120,
  "exemplairesDisponibles": 64,
  "exemplairesEmpruntes": 38,
  "exemplairesReserves": 10,
  "exemplairesEnReparation": 8,
  "empruntsEnCours": 38,
  "empruntsEnRetard": 5,
  "empruntsRetournes": 420,
  "reservationsEnAttente": 9,
  "montantAmendesEnAttente": 3400.00,
  "montantAmendesPayees": 18500.00,
  "utilisateursEtudiants": 320,
  "utilisateursEnseignants": 45,
  "utilisateursPublic": 180,
  "utilisateursBibliothecaires": 3,
  "empruntsParMois": [
    { "mois": "2026-05", "total": 61 },
    { "mois": "2026-10", "total": 74 }
  ],
  "topLivres": [
    { "titre": "Clean Code", "nombreEmprunts": 23 }
  ]
}
```

Codes : `200`, `401`, `403`.

---

## 16. Codes HTTP

Codes produits par l'API (gérés par `GlobalExceptionHandler` + Spring Security).

Succès :

| Code | Nom | Quand |
|---|---|---|
| **200** | OK | Lecture réussie, modification réussie, action (annulation, retour, confirmation) réussie |
| **201** | Created | Création de ressource réussie (livre, utilisateur, emprunt, réservation, amende, paiement, abonnement, notification) |
| **204** | No Content | Suppression / désactivation réussie — réponse sans corps |

Erreurs :

| Code | Nom | Quand (BIBESTA) |
|---|---|---|
| **400** | Bad Request | Validation bean (`@NotBlank`, ISBN invalide, format de date, enum inconnue), corps JSON illisible ou type de paramètre erroné, violation de règle métier (RG1→RG15 : quota, abonnement, amendes, exemplaire indisponible), accès non-propriétaire |
| **401** | Unauthorized | Token manquant, expiré ou invalide ; identifiants de connexion incorrects (réponse à message uniforme pour ne pas exposer l'existence du compte) |
| **403** | Forbidden | Rôle insuffisant (route réservée à `BIBLIOTHECAIRE`) : renvoyé quand `@PreAuthorize` échoue ou via `AccessDeniedException` |
| **404** | Not Found | Ressource introuvable (`ResourceNotFoundException`), service optionnel non trouvé |
| **409** | Conflict | Conflits d'état : doublons (identifiant, email, ISBN déjà en base), violation d'intégrité, logique déjà dans son état cible |
| **429** | Too Many Requests | Trop de tentatives de connexion (anti-brute-force, par IP ou par compte) — renvoyé par `POST /api/auth/login` avec header `Retry-After: <secondes>` |

Codes **non** documentés mais possibles : `500` (Internal Server Error, généré par l'exception générique) et `406/415` (négociation/contenu non supporté, gérés par Spring par défaut).

Exemple d'erreur standard :

```
HTTP/1.1 404 Not Found
Content-Type: application/json

{
  "status": 404,
  "message": "Livre non trouvé avec id 999",
  "timestamp": "2026-10-20T14:45:00"
}
```

---

## 17. Énumérations

Valeurs exactes acceptées / renvoyées par l'API (enum Java, comparaison insensible à la casse côté client — mais **renvoyées en MAJUSCULES** dans le JSON) :

### `Utilisateur.Role`

`BIBLIOTHECAIRE` · `ETUDIANT` · `ENSEIGNANT` · `PUBLIC`

### `Utilisateur.Statut`

`ACTIF` · `SUSPENDU` · `DESACTIVE`

### `Exemplaire.EtatPhysique`

`BON_ETAT` · `USAGE` · `ENDOMMAGE` · `PERDU`

### `Exemplaire.StatutDisponibilite`

`DISPONIBLE` · `EMPRUNTE` · `RESERVE` · `EN_REPARATION`

### `Emprunt.Statut`

`EN_COURS` · `RETOURNE` · `EN_RETARD`

### `Reservation.Statut`

`EN_ATTENTE` · `CONFIRMEE` · `ANNULEE`

### `Amende.Statut`

`EN_ATTENTE` · `PAYEE` · `ANNULEE`

### `Abonnement.StatutPaiement`

`EN_ATTENTE` · `PAYE` · `EXPIRE`

### `Paiement.MethodePaiement`

`ESPECES` · `MOBILE_MONEY` · `CARTE_BANCAIRE`

### `Paiement.Statut`

`EFFECTUE` · `ANNULE` · `EN_ATTENTE`

### `Notification.Type` (12 types)

`EMPRUNT` · `RETOUR` · `RETARD` · `RESERVATION` · `RESERVATION_DISPONIBLE` · `RESERVATION_EXPIREE` · `AMENDE` · `PAIEMENT` · `ANNULATION` · `RAPPEL_RETOUR` · `ABONNEMENT_EXPIRE` · `RAPPEL_ABONNEMENT`

### `Notification.Statut`

`LU` · `NON_LU`

### `Historique.Type`

`EMPRUNT` · `RETOUR` · `RESERVATION` · `ANNULATION` · `PAIEMENT` · `CONNEXION`

---

## 18. Ordre de création des données de test (Postman / curl)

Les entités sont dépendantes entre elles. Créer dans cet ordre :

1. `POST /api/auth/login` → token (créer au préalable un bibliothécaire **directement en base**)
2. `POST /api/utilisateurs` → créer des lecteurs
3. `POST /api/livres` → créer des livres
4. `POST /api/exemplaires/livre/{livreId}` → créer des exemplaires
5. `POST /api/abonnements/utilisateur/{id}` → créer un abonnement
6. `POST /api/paiements/abonnement/{id}?methodePaiement=ESPECES` → payer l'abonnement (obligatoire pour permettre l'emprunt — RG2)
7. `POST /api/emprunts` → créer un emprunt
8. `POST /api/reservations?utilisateurId=&livreId=` → créer une réservation

Exemple complet en `curl` :

```bash
# 1. Connexion
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"identifiant":"admin","motDePasse":"admin123"}' | jq -r .token)

# 2. Appel protégé : liste paginée des livres
curl -s "http://localhost:8080/api/livres/page?page=0&size=5" \
  -H "Authorization: Bearer $TOKEN"

# 3. Créer un livre (BIBLIOTHECAIRE)
curl -s -X POST http://localhost:8080/api/livres \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"titre":"Clean Code","auteur":"Robert C. Martin","isbn":"9780132350884"}'
```

---

> Pour toute évolution de cette documentation (nouveaux endpoints, changements de DTO), vérifier les fichiers dans `Backend/src/main/java/com/bibliotheque/bibesta/controller/` et `dto/` — cette doc décrit l'état réel du code, pas une spécification d'intention.
