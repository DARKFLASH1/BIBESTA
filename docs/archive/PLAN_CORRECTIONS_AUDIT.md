# 📋 Plan de Corrections - Audit 2026

> Suite à l'analyse approfondie du code (backend + frontend) sur la branche `dev`.
> Priorités : **P0** = critique (build/sécurité/intégrité des données), **P1** = élevé, **P2** = moyen, **P3** = faible.

---

## ✅ ÉTAT ACTUEL CONFIRMÉ

| Élément | Résultat |
|---------|----------|
| Compilation backend (`mvn compile`) | ✅ OK |
| Tests backend (`mvn test`) | ✅ 31/31 OK (état après clôture P2 backend) |
| Frontend tests / lint | ❌ Aucun configuré |
| TypeScript strict | ❌ Non activé |

---

## 🔴 PHASE P0 - CRITIQUE (build, sécurité, intégrité des données)

### P0.1 - Corriger les 7 tests en échec
**Statut** : ✅ FAIT (commit `ad2f24f`)
**Cause** : `doNothing()` invoqué sur `notificationService.creer()` qui **retourne une valeur** (`-> when(mock.creer(...))`).
**Fichiers** :
- `Backend/src/test/java/com/example/BIBESTA/service/AmendeServiceTest.java:64,77`
- `Backend/src/test/java/com/example/BIBESTA/service/PaiementServiceTest.java:82,95`
- `Backend/src/test/java/com/example/BIBESTA/service/ReservationServiceTest.java:85,106,128`

**Action** : remplacer `doNothing()` par `when(notificationService.creer(any())).thenReturn(new Notification())` et vérifier `mvn test` ⬅️ **avant tout autre travail**.

### P0.2 - Supprimer les secrets commités
**Statut** : ✅ FAIT (commit `ad2f24f`)
**Fichier** : `Backend/src/main/resources/application.properties:14-15,62`
- Retirer les valeurs par défaut du password DB (`yellowflash`) et du JWT secret (`changez_moi_en_dev...`).
- Forcer l'échec au démarrage si `DB_PASSWORD` / `JWT_SECRET` absents (dev local via profil dédié).
- Prévoir un `application-dev.properties` avec des valeurs de dev explicites (H2 ou MySQL local).

**Action** :
- [ ] Créer `application-dev.properties` (H2 en mémoire ou MySQL local de dev).
- [ ] Rendre `spring.profiles.active=dev` par défaut localement.
- [ ] En prod : aucune valeur par défaut, startup fail si env manquant.

### P0.3 - Retour de livre impossible après amende pré-créée
**Statut** : ✅ FAIT (commit `ad2f24f`)
**Cause** : `EmpruntService.enregistrerRetour` (`EmpruntService.java:195-200`) attrape `BusinessException`, mais `AmendeService.creerAmende()` (`AmendeService.java:62-65`) lance `ResourceNotFoundException` sur doublon → non attrapé → rollback du retour (404, exemplaire reste `EMPRUNTE`). Trigger direct : `POST /amendes/emprunt/{id}`.

**Actions** :
- [ ] Créer explicitement `Amende existe déjà` → soit BusinessException capturée, soit ignorer l'appel de création d'amende si déjà présente (log + continue le retour).
- [ ] Vérifier avec un test dédié (emprunt → amende existante → retour OK).

### P0.4 - Annulation de paiement : état financier incohérent
**Statut** : ✅ FAIT (commit `ad2f24f`)
**Fichier** : `PaiementService.annuler()` (`Backend/.../service/PaiementService.java:130-145`)
- Un paiement `ANNULE` laisse `Abonnement.statutPaiement = PAYE` ou `Amende.statut = PAYEE`.

**Actions** :
- [ ] Ajouter `@Transactional` à `annuler()`.
- [ ] Revenir `statutPaiement` de l'abonnement / `statut` de l'amende à `EN_ATTENTE`/`IMPAYEE` lors de l'annulation.
- [ ] Tester le flux annulation (test unitaire + scénario réel).

---

## 🟠 PHASE P1 - ÉLEVÉ (fonctionnalités cassées, erreurs invisibles, fuites)

### P1.1 - Frontend : enum `methodePaiement` invalide
**Statut** : ✅ FAIT
**Cause** : `fines-list.page.html:176-195` propose `CARTE`, `MOBILE`, `VIREMENT` alors que le backend accepte `ESPECES`, `MOBILE_MONEY`, `CARTE_BANCAIRE` (`Paiement.java:40-42`).

**Actions** :
- [x] Aligner les valeurs du `<select>` sur le backend.
- [ ] Centraliser dans un modèle core (`fines.model.ts` ou models partagés) et typer le signal `methodePaiement` (`fines-list.page.ts:87`).

### P1.2 - Frontend : modèle Notification décalé
**Statut** : ✅ FAIT
**Fichier** : `notifications-list.page.ts:11-17`
- `contenue`/`dateEnvoi`/`NON_LUE` ≠ backend `contenu`/`date`/`NON_LU` (`Notification.java:43-63`). Icons `RAPPEL`/`DISPONIBLE` ≠ `RAPPEL_RETOUR`/`RESERVATION_DISPONIBLE`.

**Actions** :
- [x] Corriger l'interface + template (`notifications-list.page.html:69,86,91`).
- [ ] Utiliser les modèles core.

### P1.3 - Frontend : intercepteur d'erreur qui masque les messages backend
**Statut** : ✅ FAIT
**Fichier** : `error.interceptor.ts:39` — `throwError(() => new Error(...))` détruit le `HttpErrorResponse` ; 12 call sites lisent `err.error?.message` (`login.ts:44`, `books-list.ts:166,179`, `manage-loans.page.ts:154`, `reservations-list.page.ts:132,163`, `fines-list.page.ts:140,163`, `users-list.page.ts:160,173,191`, `subscriptions-list.page.ts:166,183,197`).

**Actions** :
- [x] Réémettre l'erreur **tel quel** (ou attacher un champ `message` standard au `HttpErrorResponse`).
- [x] Uniformiser la lecture côté pages (`err.error?.message`).

### P1.4 - Backend : GlobalExceptionHandler inadapté + controllers qui le court-circuitent
**Statut** : ✅ FAIT
- `GlobalExceptionHandler.java:36-45` : tout `RuntimeException` → 400 avec `ex.getMessage()` brut (fuite SQL/enums).
- ~10 controllers enveloppent les appels dans `try/catch` → `ResponseEntity<>(String)`, contournant le handler (erreurs 404 → 400, bodies hétérogènes).

**Actions** :
- [x] Ajouter handlers : `MethodArgumentNotValidException`, `HttpMessageNotReadableException`, `AccessDeniedException`, `MethodArgumentTypeMismatchException`, `DataIntegrityViolationException`.
- [x] Mapper `ResourceNotFoundException` → 404 et `BusinessException` → 409/400 selon sémantique.
- [x] Ajouter du logging dans le handler.
- [x] Retirer les `try/catch` redondants des controllers (laisser le handler global faire son travail).
  - `POST /livres` → 201, `DELETE` → 204 ; `ReservationController.annuler` lève `ResourceNotFoundException` (404).

### P1.5 - Backend : IDOR sur les notifications
**Statut** : ✅ FAIT
**Fichier** : `NotificationController.marquerCommeLue` (`NotificationController.java:64-71`) — aucun contrôle de propriété.

**Action** : [x] Appliquer `SecurityUtils.verifierAccesPropriete` (comme les endpoints voisins). Ajouté aussi sur `toutes-lues`.

### P1.6 - Backend : login → énumération de comptes + pas de protection brute-force
**Statut** : ✅ FAIT (partiel : rate-limit non implémenté, à suivre avec P2.7/JWT)
**Fichier** : `AuthController.java:39-97`
- Timing side-channel (user not found retourne tôt), 403 vs 401 (statut utilisateur = énumération), pas de rate limit, record `LoginRequest` dupliqué (`AuthController.java:34` vs `dto.auth.LoginRequest`).

**Actions** :
- [x] Message/timing uniforme (mot de passe haché factice comparé même si user absent).
- [x] Uniformiser les statuts (401 pour échec auth, 403 seulement pour compte ACTIF contrôlé APRÈS mot de passe valide).
- [x] Utiliser le `LoginRequest` DTO existant (`dto.auth.LoginRequest`) et supprimer le doublon.
- [x] Ajouter `spring-boot-starter-validation` + handler `MethodArgumentNotValidException` (+`ConstraintViolationException`).
- [ ] Rate-limit login (à ajouter, dépend de l'infra → P2.7).

### P1.7 - Backend : `open-in-view` + N+1 + requêtes non paginées
**Statut** : 🔶 PARTIEL
- `EmpruntController.findAll` (`EmpruntController.java:27-33`) et `ReservationController.java:28-34` : requête par ligne (`exemplaire.livre`).
- `StatistiqueService` charge tout en mémoire (`StatistiqueService.java:77-113`).
- `LivreService.isLivreEmprunte` : 1 requête par exemplaire (`LivreService.java:223-233`).

**Actions** :
- [x] `@EntityGraph`/`JOIN FETCH` sur TOUTES les listes sérialisées (emprunts, réservations, amendes, paiements, abonnements, notifications, historiques, exemplaires).
- [x] Remplacer l'agrégation en mémoire de `StatistiqueService` par des requêtes JPQL groupées (GROUP BY YEAR/MONTH + top 5 SQL).
- [x] `LivreService.isLivreEmprunte` → requête unique (`existsByLivreIdAndStatut`).
- [ ] **DIFFÉRÉ** : `spring.jpa.open-in-view=false` (nécessite la conversion complète entités → DTOs de tous les retours en lecture/écriture + test sur DB réelle).
- [ ] **DIFFÉRÉ** : pagination sur emprunts/réservations/amendes/paiements/abonnements/notifications (change le contrat JSON côté frontend → coordonner en P1.7d).

### P1.8 - Backend : `UtilisateurService.update` corrompt/ignore des données
**Statut** : ✅ FAIT
**Fichier** : `UtilisateurService.java:65-82`
- Pas de re-vérification unicité `email`/`identifiant` (violation → 400 brut), ignore `dateNaissance`/`sexe`, `identifiant` non-éditable silencieusement.

**Actions** :
- [x] Re-vérifier unicité `email` (en excluant l'utilisateur lui-même).
- [x] Gérer `dateNaissance`/`sexe`.
- [x] Décider explicitement : `identifiant` NON modifiable (levée `BusinessException` en cas de tentative), le reste modifiable. Documenté dans `update`.

### P1.9 - Frontend : code mort `bibliothecaire/dashboard`
**Statut** : ✅ FAIT
- Aucune route ne référençait `DashboardPage` ; 3× le même appel `/statistiques/dashboard` ; `s.retours` cassait la compilation.
- Ajout de la route `bibliothecaire/dashboard` (roleGuard `BIBLIOTHECAIRE`) dans `app.routes.ts` + entrée sidebar « Tableau de bord » (`main-layout.component.ts` + HTML) ; `dashboard.service.ts` réécrit (1 seul appel `getDashboard()` typé `StatistiqueResponse`) ; handlers d'erreur + signal `erreur` ; barres « Retours » fictives supprimées ; `s.retours` retiré.

### P1.10 - Frontend : sidebar mobile cassée (`isMobile` jamais à true)
**Statut** : ✅ FAIT
**Fichier** : `main-layout.component.ts` — `isMobile` alimenté par `window.matchMedia('(max-width: 768px)')` + listener `change` (via `afterNextRender`).

### P1.11 - Frontend : ~14 subscriptions sans gestion d'erreur
**Statut** : ✅ FAIT
`manage-loans.page.ts`, `reservations-list.page.ts`, `notifications-list.page.ts`, `books-list.ts` : handlers `error` ajoutés (message backend ou message générique dans le signal `erreur`/`erreurModal`).

### P1.12 - Frontend : 6 services core morts + `environment.prod.ts` sur localhost
**Statut** : ✅ FAIT
- Les 6 services core (`UtilisateurService`, `ExemplaireService`, `AbonnementService`, `PaiementService`, `AmendeService`, `NotificationService`) ont été supprimés (jamais importés ; pages en HttpClient brut) — seule `auth.service.ts` reste.
- `environment.prod.ts` → `apiUrl: '/api'` (relatif, même domaine en prod).

### P1.13 - Frontend : SSR/prerender + authGuard incompatibles
**Statut** : 🔶 PARTIEL
**Constat** : le build est en `outputMode: "static"` SANS cible SSR (`angular.json`) → aucun SSG n'a lieu en réalité.
**Actions** :
- [x] `app.routes.server.ts` corrigé : `/login` en `RenderMode.Prerender`, `**` en `RenderMode.Client` (sécurise le cas où le SSR serait activé plus tard).

### P1.14 - Frontend : zéro test, zéro lint, TS non strict
**Statut** : 🔶 PARTIEL
- [x] `tsconfig.json` : `strict: true` + `strictTemplates`, build dev ET prod OK (0 erreur, 0 warning ARM ; seul warning budget 514 kB > 500 kB préexistant non bloquant).
- [x] Imports lucide inutilisés retirés (0 warning Angular).
- [ ] Ajouter lint (ESLint via `@angular-eslint`) et le faire passer.
- [ ] Ajouter au moins des tests sur les services et la logique clé.

---

## 🟡 PHASE P2 - MOYEN

### Backend

- **P2.1 - Exceptions métier mal typées** : ✅ FAIT — `ConflictException` créée (409 via `GlobalExceptionHandler`), `AmendeService` lève 409 pour doublon / pas-de-retard.
- **P2.2 - Réservation : libération massive à l'expiration** : ✅ FAIT — `ReservationRepository.countByLivreIdAndStatut` + `expirerReservationsConfirmees` ne libère que `count(CONFIRMEE)` exemplaires (ajustement relance file).
- **P2.3 - Réservation `CONFIRMEE` annulable** : ✅ FAIT — `annuler()` accepte `CONFIRMEE`, libère 1 exemplaire (`RESERVE`→`DISPONIBLE`) et relance la file d'attente.
- **P2.4 - Double emprunt possible (TOCTOU)** : ✅ FAIT — `ExemplaireRepository.findByIdVerrouille` (`@Lock(PESSIMISTIC_WRITE)`) utilisé dans `creerEmprunt` ; `@OneToOne Amende→Emprunt` avec `unique = true`.
- **P2.5 - Aucune validation d'entrée** : ✅ FAIT — `@Valid` sur `EmpruntController`/`UtilisateurController` ; `@NotNull` sur `EmpruntRequest`/`ReservationRequest`, `@NotBlank`/`@Email`/`@Size` sur `UtilisateurRequest`. ⚠️ `motDePasse` reste SANS `@NotBlank` (le frontend envoie `''` en édition) mais obligatoire à la création via `UtilisateurService.save`.
- **P2.6 - Sémantique REST incohérente** : ✅ FAIT (audit) — tous les `POST` → 201, tous les `DELETE` → 204 (déjà corrigés en P1.4).
- **P2.7 - JWT** : ✅ FAIT — `JwtUtil.extraireClaims` = 1 seul parse (suppression `estValide`/`extraireIdentifiant`/`extraireRole`/`extraireId`) ; `JwtFilter` re-vérifie `Utilisateur.Statut.ACTIF` en base et utilise le rôle frais en base.
- **P2.8 - Énumérations silencieuses** : ✅ FAIT — `NotificationService.creer` et `HistoriqueService.enregistrer` lèvent `BusinessException` au lieu des fallbacks silencieux.
- **P2.9 - `System.out.println`** : ✅ FAIT — logger SLF4J dans `EmpruntService` ; `catch ConflictException` pour le double-amende dans `enregistrerRetour`.
- **P2.10 - `AbonnementService.save` sans validations** : ✅ FAIT — compte ACTIF, `montant > 0`, `dateFin >= dateDebut`, abonnement `PAYE` chevauchant interdit (`existsByUtilisateurIdAndStatutPaiementAndDateFinGreaterThanEqual`).
- **P2.11 - `searchLivres` monocritère** : ✅ FAIT — `LivreRepository.searchMulticriteres` (titre/auteur/isbn/genre/langue/catégorie combinés en AND, vides ignorés) + helper `normaliser` + fallback `getAllLivres()`.
- **P2.12 - Drift `schema.sql`/`data.sql` vs entités** : ✅ FAIT — scripts dormants supprimés (aucun `spring.sql.init` configuré).
- **P2.13 - Machine à états `Exemplaire`** : ✅ FAIT — enum `Etat` + shims `getEtat()`/`setEtat()` supprimés ; migration vers `StatutDisponibilite` (`ExemplaireService`, `ExemplaireController`, `EmpruntService`, tests).
- **P2.14 - Notifications non transactionnelles + job dupliqué** : ✅ FAIT — `@Transactional` sur `NotificationService.creer`/`marquerToutesCommeLues`/`deleteById` et `HistoriqueService.enregistrer` ; le trigger manuel `PUT /emprunts/retards/update` est CONSERVÉ et documenté (le frontend en dépend ; il partage `empruntService.mettreAJourRetards()` avec `ScheduledTasks` = une seule source de vérité).

### Frontend

- **P2.15 - Modèles dupliqués** : ✅ FAIT — `core/models/entities.model.ts` = source de vérité unique (enums `TypeNotification` 12 valeurs, `StatutEmprunt` + `A_RENDRE_BIENTOT` [valeur purement frontend, jamais émise par l'API], DTOs `EmpruntResponse`/`EmpruntRequest`/`ReservationResponse`, sous-types `UtilisateurInfo`/`LivreInfo`/`AmendeEmpruntInfo`) ; services `emprunt.service.ts`/`reservation.service.ts` (export `type Reservation = ReservationResponse`) et 8 pages mises à jour ; plus aucun type local dupliqué (seuls `UtilisateurForm`/`AbonnementForm`, formulaires, restent locaux).
- **P2.16 - Deux sources de vérité id/rôle** : ✅ FAIT — localStorage ne stocke QUE le token ; tout le reste (`id`, `role`, `nom`, `prenom`) est lu depuis les claims JWT via `AuthService.decodePayload()` ; `getRole()`/`getId()`/`isBibliothecaire()`/`getNomComplet()` harmonisés. Le JWT ne portait pas `nom`/`prenom` → claims ajoutés côté backend (`JwtUtil.genererToken` signature élargie, `AuthController` les fournit).
- **P2.17 - HTML imbriqué cassé** : ✅ FAIT — balisage du modal `books-list.html` réparé (doublons `.modal-body`/`.form-grid` supprimés, champs réimbriqués).
- **P2.18 - Échappements `\u00ab`/`\u00a0`** : ✅ FAIT — remplacés par les vrais caractères dans les 6 fichiers (`books-list.html:216`, `my-loans.page.html:131`, `manage-loans.page.html:258`, `reservations-list.page.html:201,211`, `users-list.page.html:264`, `subscriptions-list.page.html:267`).
- **P2.19 - `ManageLoansPage +null === 0`** : ✅ FAIT — `(ngModelChange)="onLivreChange($event)"` ; méthode TS gère `string | number | null` (`parseInt`, `Number.isFinite`, `id > 0 ? id : null`).
- **P2.20 - Layout : computed mensonger + redondances** : ✅ FAIT — `menuItemsVisibles` = filtre simple sur tableau (rôle figé par session, plus de `computed()` trompeur) ; `logout()` du composant ne navigue plus (c'est `AuthService.logout()` qui navigue — une seule navigation) ; `@media (prefers-reduced-motion)` local supprimé de `books-list.scss` (déjà global dans `styles.scss`) ; double redirect 401 déjà corrigé (`error.interceptor.ts` → unique `authService.logout()`).
- **P2.21 - Gating UI** : ✅ FAIT — le gating lit désormais le JWT (P2.16) et non plus localStorage. Le gating UI reste par nature client-side/falsifiable : c'est acceptable car le backend re-vérifie `ACTIF` + rôle frais en base à chaque requête (`JwtFilter`). Seule une suppression des entrées de menu est cosmétique ; `role.guard.ts` + contrôles côté serveur fournissent la vraie sécurité.

---

## 🟢 PHASE P3 - FAIBLE (qualité)

### Backend
- [ ] Typo `exemplairesDiponibles` → `exemplairesDisponibles` (`Mapper.java:69,81`, `LivreResponse.java:17`).
- [ ] DTOs morts : `LivreRequest`, `ReservationRequest`, `dto.auth.LoginRequest`, `Mapper.toLivreResponse`/`toUtilisateurResponse`.
- [ ] Imports dupliqués `Page`/`Pageable` (`UtilisateurService.java:13-16`).
- [ ] Coordinate Maven `com.bibliotheque:bibliotheque` ≠ package `com.example.BIBESTA` (`pom.xml:18-22`).
- [ ] `HashUtil` charset par défaut (`HashUtil.java:13`) → `StandardCharsets.UTF_8` explicite.
- [ ] `@Data` sur entités lazy → `toString/equals/hashCode` sur proxies.
- [ ] Noms de méthodes/colonne French/English mix (cosmétique).

### Frontend
- [ ] `provideToastr`/`provideAnimations` jamais utilisés (`app.config.ts`) + CSS ngx-toastr non importé.
- [ ] `<title>Frontend</title>` (`index.html:5`).
- [ ] Commentaires de debug : « ← nouvel import » (`app.routes.ts:4`), `role.guard.ts:19`, `books-list.ts:178`.
- [ ] `templateUrl: 'books-list.html'` sans `./` (`books-list.ts:32`), import chemin bizarre `'.././../../../../environments/environment'` (`reservation.service.ts:4`).
- [ ] CSS mort (`styles.scss:166-198,262-264`), `app.scss` vide.
- [ ] `authGuard` sans retour après login → toujours `/books` (`auth.guard.ts:14`).
- [ ] `/loans` accessible au bibliothécaire (pas de roleGuard, `app.routes.ts:17-20`).
- [ ] Wildcard `'**' → books` sans page 404 (`app.routes.ts:61`).

---

## ✅ CIBLE (ressource visuelle)

### Backend
1. Tests verts (31+ ✓)
2. Pas de secret en clair
3. Gestion d'erreurs centralisée (ApiError cohérent par statut HTTP)
4. DTOs partout, `open-in-view=false`, N+1 éliminés
5. `mvn test` + `mvn package` passent

### Frontend
1. Enums/modèles alignés avec le backend
2. Messages d'erreur backend visibles
3. Graders + 404 + sidebar mobile fonctionnels
4. `strict` TS + ESLint + quelques tests
5. `ng build` passe en production

---

## 🔧 COMMANDES DE VÉRIFICATION

```bash
# Backend
cd Backend && mvn test          # → Tests run: 31, Failures: 0, Errors: 0
cd Backend && mvn package       # build complet

# Frontend
cd frontend && npx tsc --noEmit  # après activation strict
cd frontend && ng lint          # après configuration ESLint
cd frontend && ng build         # build production
```

---

*Document créé le 2026-09-14 - À mettre à jour au fur et à mesure.*