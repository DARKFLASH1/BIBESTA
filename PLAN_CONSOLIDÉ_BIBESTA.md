# 📋 PLAN CONSOLIDÉ — BIBESTA

> **Source de vérité unique** — Fusion des plans v1 (`PLAN_DE_CORRECTION.md`), v2 (`PLAN_CORRECTIONS_AUDIT.md`) et v3 (`PLAN_CORRECTIONS_V3.md`).
> Les items déjà marqués ✅ FAIT dans l'historique git ont été retirés. Ce plan ne contient que le **backlog résiduel** à exécuter.
>
> Date de consolidation : 2026-10-18
> Dernière mise à jour : 2026-10-20 — archivage des plans v1/v2/v3 (P5.4)
> Branche de travail : `dev`
>
> 📦 **Archivage :** les trois anciens plans ont été déplacés dans [`docs/archive/`](docs/archive/)
> le 2026-10-20. Ils sont conservés à titre historique, en lecture seule, et ne doivent plus
> être modifiés. Voir [§ Archivage des anciens plans](#-archivage-des-anciens-plans-p54).

---

## 📊 État des lieux

| Domaine | État | Commentaire |
|---------|------|-------------|
| Backend compilation | ✅ OK | `mvn compile` passe |
| Backend tests | ✅ 103/103 OK | JUnit 5 + Mockito + H2 (11 classes : services, contrat DTO, fetch plans, pagination, sécurité) |
| Frontend build prod | ✅ OK | `ng build --configuration production` passe |
| TypeScript strict | ✅ Activé | `strict: true`, `strictTemplates: true` |
| Frontend tests/lint | ✅ OK | ESLint (`@angular-eslint`) + specs Vitest (auth, emprunt, réservation) |
| Docker compose | ✅ Fonctionnel | MySQL + Backend + Frontend |
| CI/CD GitHub Actions | ✅ Configuré | ci.yml + build-push.yml + Trivy |
| Secrets en dur | ⚠️ Partiel | Retirés du code, rotation git history en attente (P0.1) |
| Design system | ⚠️ Presque | Tokens encre/laiton + composants globaux appliqués (P4.1-P4.6) ; vérification fonts/build (P4.7) à confirmer |
| Plan de référence | ✅ Unifié | v1/v2/v3 archivés dans `docs/archive/` ; ce fichier est la seule source de vérité |

---

## 🎯 Phases d'exécution

```
Phase 0 — Sécurité critique        (Immédiat, Jour 1)
Phase 1 — CI/CD & Build reproductible (1-2 jours)
Phase 2 — Backend sécurité & robustesse (1 semaine)
Phase 3 — Frontend qualité & sécurité (1 semaine)
Phase 4 — Design system & cohérence UI (2-3 jours)
Phase 5 — Docs & hygiène           (Continu)
```

---

# PHASE 0 — SÉCURITE CRITIQUE (Immédiat)

**Objectif :** Aucun secret en clair dans le repo ni dans `docker compose config` ; MySQL non exposé sur l'hôte ; backend `healthy` au démarrage.

| Ref | Tâche | Fichier(s) concernés | Agent responsable |
|-----|-------|----------------------|-------------------|
| P0.1 | Rotation des secrets exposés dans l'historique git (commits 456690c → fbd34f2 : `yellowflash`, `changez_moi_en_dev...`). Révoquer si utilisés hors dev local. | Historique git | devops-engineer |
| P0.2 | Créer `.env.example` versionné à la racine avec tous les placeholders requis. `.env` est déjà dans `.gitignore`. | `.env.example` (nouveau), `.gitignore` | devops-engineer |
| P0.3 | Retirer `ports: 3306:3306` de `docker-compose.yml` (MySQL accessible uniquement via réseau Docker interne). | `docker-compose.yml:14` | devops-engineer |
| P0.4 | Supprimer les credentials commités de `application-dev.properties` ; basculer sur `${ENV}` + `.env` dev uniquement. | `Backend/src/main/resources/application-dev.properties` | backend-developer |
| P0.5 | Vérifier `spring-boot-starter-actuator` dans `pom.xml` ; confirmer que le healthcheck backend (`wget` sur alpine) fonctionne. | `Backend/pom.xml`, `docker-compose.yml:42-47` | devops-engineer |
| P0.6 | Valider : `docker compose config` ne doit exposer aucun secret ; `docker compose up` doit montrer le backend `healthy`. | Tous | devops-engineer + code-reviewer |

**Critère de sortie Phase 0 :** `docker compose up --build` démarre les 3 services, backend healthy, aucun secret visible dans `docker compose config`.

---

# PHASE 1 — CI/CD & BUILD REPRODUISIBLE (Jours 1-2)

**Objectif :** Build et tests passent en CI ; images épinglées ; scan de vulnérabilités activé ; déploiement GHCR.

| Ref | Tâche | Fichier(s) concernés | Agent responsable |
|-----|-------|----------------------|-------------------|
| P1.1 | Vérifier/finir `.github/workflows/ci.yml` : backend (`mvn verify` + tests H2), frontend (`npm ci` + build prod + lint), triggers push/PR sur `dev` et `main`. | `.github/workflows/ci.yml` | devops-engineer |
| P1.2 | Confirmer l'absence de `-DskipTests` dans le Dockerfile backend ; `mvn package` exécute les tests au build. | `Backend/Dockerfile` | devops-engineer |
| P1.3 | Vérifier `.dockerignore` Backend + frontend (exclure `target/`, `node_modules/`, `dist/`, `.git`, logs, `.env`). | `Backend/.dockerignore`, `frontend/.dockerignore` | devops-engineer |
| P1.4 | Épingler images par digest ou tag à patch fixe : `mysql:8.4`, `maven:3.9-eclipse-temurin-17`, `node:22-bookworm-slim`, `nginx:alpine` version patchée. | `Backend/Dockerfile`, `frontend/Dockerfile`, `docker-compose.yml` | devops-engineer |
| P1.5 | Activer scan Trivy sur images avant push GHCR ; tag `${{ github.sha }}` + semver ; déploiement prod avec jeu d'env dédié. | `.github/workflows/build-push.yml` | devops-engineer |
| P1.6 | Ajouter workflow de déploiement production (sur tag `v*` ou manuel). | `.github/workflows/deploy-prod.yml` (nouveau) | devops-engineer |

**Critère de sortie Phase 1 :** Push sur `dev` déclenche CI (backend + frontend + Trivy) verte ; push sur `main` ou tag `v*` publie sur GHCR.

---

# PHASE 2 — BACKEND : SÉCURITÉ & ROBUSTESSE (Jours 3-5)

**Objectif :** `open-in-view=false`, pagination, rate-limit login, refresh token/TTL, DTOs partout, nettoyage code Java.

| Ref | Tâche | Fichier(s) concernés | Agent responsable |
|-----|-------|----------------------|-------------------|
| P2.1 | Résoudre le conflit de nommage : `groupId com.bibliotheque` (pom.xml) vs package Java `com.example.BIBESTA` → unifier (recommandation : `com.bibliotheque.bibesta`). | `Backend/pom.xml`, packages Java | architect + backend-developer |
| P2.2 | Activer `spring.jpa.open-in-view=false` ; convertir tous les retours lecture/écriture en DTOs (`EmpruntResponse` déjà fait, étendre aux autres contrôleurs) + `@EntityGraph`/`JOIN FETCH` là où nécessaire. | `application.properties`, `controller/`, `service/`, `dto/`, `Mapper.java` | backend-developer + database-developer |
| P2.3 | Pagination générale sur emprunts, réservations, amendes, paiements, abonnements, notifications (Pageable + Page). Coordonner avec le frontend (contrat JSON change). | `controller/`, `repository/`, frontend services | backend-developer + database-developer + frontend-developer |
| P2.4 | Rate limiting / anti-brute-force sur `/api/auth/login` (Bucket4j ou compteur DB + lock après N échecs). | `SecurityConfig.java`, `AuthController.java` | backend-developer |
| P2.5 | Refresh token : rotation + stockage hashé + révocation, OU réduire TTL JWT à 30-60 min sans "remember me". | `JwtUtil.java`, `AuthController.java` | backend-developer |
| P2.6 | Réponse 401 uniforme au login (pas d'énumération de comptes) ; supprimer le dummy-bcrypt hardcodé → hachage pré-brûlé généré à l'init. | `AuthController.java`, `PasswordConfig.java`, `HashUtil.java` | backend-developer |
| P2.7 | CORS origines configurables par env (`app.cors.allowed-origins`) ; JDBC `useSSL` et `allowPublicKeyRetrieval` via variables d'environnement. | `SecurityConfig.java`, `application.properties` | backend-developer |
| P2.8 | Remplacer `@Data` par `@Getter/@Setter/@ToString(onlyExplicitlyIncluded=true)` sur les 9 entités avec relations lazy ; éviter equals/hashCode sur collections. | 9 entités dans `model/` | backend-developer |
| P2.9 | `HashUtil` : spécifier `StandardCharsets.UTF_8` explicite. | `security/HashUtil.java` | backend-developer |
| P2.10 | Corriger typo `exemplairesDiponibles` → `exemplairesDisponibles`. | `Mapper.java`, `LivreResponse.java` | backend-developer |
| P2.11 | Supprimer DTOs morts (`LivreRequest`, `ReservationRequest`, `dto.auth.LoginRequest`, méthodes Mapper inutilisées) ; supprimer imports dupliqués `Page`/`Pageable`. | `dto/`, `Mapper.java`, `UtilisateurService.java` | backend-developer |
| P2.12 | Ajouter `@SpringBootTest` d'intégration (flux login → emprunt → retour) avec H2. | `src/test/java/` | test-writer + qa-engineer |

**Critère de sortie Phase 2 :** `mvn test` + `mvn package` verts ; `open-in-view=false` ; pagination active ; aucun secret en dur ; DTOs partout.

---

# PHASE 3 — FRONTEND : QUALITÉ & SÉCURITÉ (Jours 6-8)

**Objectif :** ESLint configuré, tests front, JWT sécurisé, guards complets, 404 page, nettoyage.

| Ref | Tâche | Fichier(s) concernés | Agent responsable |
|-----|-------|----------------------|-------------------|
| P3.1 | Installer et configurer ESLint + `@angular-eslint` ; ajouter script `lint` dans `angular.json` ; faire passer le lint. | `angular.json`, `package.json`, `.eslintrc` (nouveau) | frontend-developer |
| P3.2 | Ajouter specs Vitest : login (existe), puis services clés (auth, emprunt, réservation) et composants critiques. | `src/**/*.spec.ts`, `vitest.config.ts` | test-writer + frontend-developer |
| P3.3 | Confirmer JWT en mémoire uniquement (déjà fait) ; vérifier décodage base64url propre (déjà fait) ; pas de refresh token promis non implémenté. | `auth.service.ts`, `jwt.ts` | frontend-developer |
| P3.4 | Ajouter `roleGuard` sur `/loans` ; vérifier guards sur toutes les routes protégées. | `app.routes.ts`, `role.guard.ts` | frontend-developer |
| P3.5 | Créer route 404 dédiée + redirect post-login selon rôle (biblio → dashboard, user → books). | `app.routes.ts`, `auth.guard.ts` | frontend-developer |
| P3.6 | Supprimer promesses "refresh token" du README (ou implémenter réellement côté backend P2.5). | `README.md` | doc-writer |
| P3.7 | Supprimer commentaires de debug, imports inutiles, `console.error` production, code mort. | Tous `.ts`, `.scss`, `.html` | frontend-developer |
| P3.8 | Corriger `<title>Frontend</title>` → "BIBESTA — Gestion de bibliothèque" + meta description. | `index.html` | frontend-developer |
| P3.9 | Corriger chemin d'import bizarre `'.././../../../../environments/environment'` → relatif propre ; `templateUrl: 'books-list.html'` → `'./books-list.html'`. | `reservation.service.ts`, `books-list.ts` | frontend-developer |
| P3.10 | Supprimer `provideToastr`/`provideAnimations` inutilisés ou ajouter CSS ngx-toastr ; nettoyer DTOs inutilisés. | `app.config.ts`, `services/` | frontend-developer |
| P3.11 | `authGuard` : redirection post-login selon rôle (pas toujours `/books`). | `auth.guard.ts` | frontend-developer |

**Critère de sortie Phase 3 :** `ng build --configuration production` passe ; ESLint vert ; tests front passent ; 404 page fonctionnelle ; guards cohérents.

---

# PHASE 4 — DESIGN SYSTEM & COHÉRENCE UI (Jours 9-11)

**Objectif :** Sidebar refondue avec tokens encre/laiton ; couleurs centralisées ; composants unifiés ; headers sécurité Nginx.

| Ref | Tâche | Fichier(s) concernés | Agent responsable |
|-----|-------|----------------------|-------------------|
| P4.1 | Refonte sidebar : remplacer palette Material (`#3E2723`, `#8D6E63`, `#D7CCC8`, `#A1887F`, `#C9BBA0`) par tokens encre/laiton du design system. | `main-layout.component.scss` | frontend-developer |
| P4.2 | Centraliser toutes les couleurs hex hardcodées en tokens CSS dans `styles.scss`. | Tous `.scss` | frontend-developer |
| P4.3 | Définir 3 variantes de police en tokens (`--font-display`, `--font-body`, `--font-mono`) avec fallback système. | `styles.scss`, `index.html` | frontend-developer |
| P4.4 | Unifier composants : boutons, badges, tables, modales, skeletons, empty-states, cartes emprunt — via tokens uniquement. | `shared/`, `styles.scss` | frontend-developer |
| P4.5 | Extraire CSS dupliqué (`.btn`, `.badge`, `.modal`, `.skeleton`) vers `styles.scss` (classes globales). | Tous `.scss` | frontend-developer |
| P4.6 | Ajouter headers sécurité Nginx (CSP, X-Frame-Options, HSTS, X-Content-Type-Options) + `Cache-Control` pour assets hashés. | `frontend/nginx.conf` | devops-engineer |
| P4.7 | Vérifier `font-display: swap` + préconnect + optimisation fonts build prod. | `index.html`, `styles.scss` | frontend-developer |

**Critère de sortie Phase 4 :** Design system appliqué à 100 % ; audit d'écart (DESIGN_SYSTEM_FRONTEND.md §8) vide ; headers sécurité Nginx actifs.

---

# PHASE 5 — DOCS & HYGIÈNE (Jours 12-13, continu)

**Objectif :** Une seule source de vérité ; documentation à jour ; contributeurs guidés.

| Ref | Tâche | Fichier(s) concernés | Agent responsable |
|-----|-------|----------------------|-------------------|
| P5.1 | Corriger README.md racine : Angular 22 (pas 19), Java 17 (pas 21), frontend sur localhost:4200 (pas 80), supprimer refs `schema.sql`/`data.sql` retirés, retirer promesse refresh-token. | `README.md` | doc-writer |
| P5.2 | Mettre à jour `Backend/README.md` : pipeline basé sur `.env`, pas de credentials en dur, Java 17. | `Backend/README.md` | doc-writer |
| P5.3 | Créer `docs/CONTRIBUTING.md` : conventions de commit, workflow Git Flow, checklist PR (tests, lint, secret scan). | `docs/CONTRIBUTING.md` (nouveau) | doc-writer |
| P5.4 | ✅ **Fait le 2026-10-20** — Fusionner/supprimer les doublons `PLAN_*` : archiver `PLAN_DE_CORRECTION.md`, `PLAN_CORRECTIONS_AUDIT.md` et `PLAN_CORRECTIONS_V3.md` dans `docs/archive/` ; conserver ce `PLAN_CONSOLIDÉ_BIBESTA.md` comme source de vérité (voir backlog résiduel ci-dessous). | `docs/archive/*`, `.gitignore` | architect + doc-writer |
| P5.5 | ✅ **Fait le 2026-10-20** — Documentation API REST complète. | `docs/API.md`, `Backend/README.md` | doc-writer + backend-developer |

> **État Phase 5 (2026-10-20) :** P5.1, P5.2, P5.3 et P5.5 sont livrés (commits `dfe4468`, `e19af4f`).
> P5.4 est livré par le commit d'archivage : les trois plans v1/v2/v3 sont dans `docs/archive/`
> et les éléments résiduels non couverts ont été reportés dans la section suivante.

**Critère de sortie Phase 5 :** Documentation cohérente avec le code réel ; un seul plan de référence ; `CONTRIBUTING.md` présent.

---

# 🧹 BACKLOG RÉSIDUEL ISSU DES ANCIENS PLANS (v1 / v2 / v3)

Ces éléments figuraient dans les plans archivés mais **n'étaient pas couverts** par les phases
P0-P5 ci-dessus. Ils sont conservés ici pour ne rien perdre lors de l'archivage. Aucun n'est
bloquant pour la clôture de la Phase 5 ; ils relèvent de l'hygiène et du durcissement.

| Ref | Origine | Tâche | Fichier(s) concernés | Agent | Priorité |
|-----|---------|-------|----------------------|-------|----------|
| R1 | v1 P1.3 / v3 P3.1 | Déconnexion **proactive** à l'expiration du JWT (aujourd'hui réactive : le logout n'intervient qu'à la première réponse 401). Ajouter un timer basé sur `exp` ou vérifier `exp` avant chaque requête. | `core/services/auth.service.ts`, `core/interceptors/auth.interceptor.ts` | frontend-developer | P3 |
| R2 | v1 P1.1 | `proxy.conf.json` est présent mais **orphelin** (aucune référence dans `angular.json` ni `package.json`). Le brancher (`ng serve --proxy-config proxy.conf.json`) ou le supprimer et documenter l'usage direct de `http://localhost:8080/api`. | `frontend/proxy.conf.json`, `angular.json`, `package.json` | frontend-developer | P3 |
| R3 | v2 P2.5 | Séparer `UtilisateurCreateRequest` / `UtilisateurUpdateRequest` pour rendre `motDePasse` obligatoire **déclarativement** à la création (`@NotBlank`) au lieu du contrôle impératif dans le service. | `dto/utilisateur/`, `UtilisateurController.java`, `UtilisateurService.java` | backend-developer | P2 |
| R4 | v1 P0.3 | Journalisation structurée (JSON ou pattern enrichi) et niveaux par profil via une configuration Logback dédiée (actuellement configuration Spring Boot par défaut, aucun `logback-spring.xml`). | `Backend/src/main/resources/logback-spring.xml` (nouveau), `application-*.properties` | backend-developer + devops-engineer | P3 |
| R5 | v1 P0.4 | Généraliser SLF4J dans les services métier : seuls `EmpruntService` et `LoginAttemptService` journalisent aujourd'hui. Ajouter des logs pertinents (création/annulation/erreurs) dans réservation, amende, paiement, abonnement, notification et historique. | `service/*.java` | backend-developer | P3 |
| R6 | v2 P1.1 | Typer `methodePaiement` avec une union (`MethodePaiement`) de bout en bout : modèle déjà typé, mais le signal (`signal<string>`) et `payerAmende(..., string)` restent non contraints. | `core/models/entities.model.ts`, `features/fines/pages/fines-list.page.ts`, `features/fines/pages/services/amende.service.ts` | frontend-developer | P3 |
| R7 | v2 P1.14 | Budget bundle initial fixé à 500 kB (warning observé ~514 kB lors de l'audit v2). Re-mesurer après refonte design, puis soit optimiser le bundle, soit ajuster le budget avec justification. | `frontend/angular.json` (`budgets`) | frontend-developer | P3 |
| R8 | v2 P3 | Supprimer le fichier `app.scss` vide (0 octet) et la référence `styleUrl` associée, ou y déplacer des styles réellement globaux au composant racine. | `frontend/src/app/app.scss`, `frontend/src/app/app.ts` | frontend-developer | P3 |
| R9 | v2 P3 | Uniformiser le nommage FR/EN des méthodes et colonnes (cosmétique, sans impact fonctionnel). À traiter uniquement lors d'un refactoring planifié. | `model/`, `dto/`, `service/` | architect | P3 |
| R10 | v2 P1.13 | Configuration SSR incohérente : `outputMode: static` + `ssr: false` alors que `@angular/ssr`, `app.routes.server.ts` et le script `serve:ssr:frontend` subsistent. Décider : activer le SSR, ou retirer la configuration et le script morts. | `frontend/angular.json`, `frontend/src/app/app.routes.server.ts`, `frontend/package.json` | architect + frontend-developer | P3 |

## ✅ Éléments des anciens plans vérifiés comme déjà couverts ou clos

| Origine | Élément | Vérification |
|---------|---------|--------------|
| v1 P0.2 / P0.3 | `schema.sql` / `data.sql` absents, profil dev dédié, pas de secret en dur | Scripts supprimés ; `application-dev.properties` basé sur `${ENV}` ; `ddl-auto` dev = `update` |
| v1 P1.2 / P1.4 | Services frontend manquants et interfaces TS incomplètes | Services présents par feature (`amende`, `abonnement`, `emprunt`, `notification`, `reservation`, `statistique`, `utilisateur`, `dashboard`) ; toutes les interfaces sont dans `core/models/entities.model.ts` |
| v1 P2.1 / P2.2 | Tests des services métier + test d'intégration | `AbonnementServiceTest`, `AmendeServiceTest`, `EmpruntServiceTest`, `PaiementServiceTest`, `ReservationServiceTest`, `LoginAttemptServiceTest` + tests de contrat/fetch/pagination |
| v1 P3.1 / P3.2 | Dockerisation + documentation finale | Dockerfiles + compose opérationnels ; READMEs et `docs/API.md` à jour |
| v2 P1.1 / P1.2 | Enums paiement et modèle Notification alignés | `entities.model.ts` aligné sur le backend (12 types de notification, 3 méthodes de paiement) |
| v2 P1.4 / P2.1 / P2.6 | Gestion d'erreurs centralisée et sémantique REST | `GlobalExceptionHandler` + `@ControllerAdvice` ; POST → 201, DELETE → 204 |
| v2 P1.7 / P2.2-P2.4 / P2.11 | N+1, pagination, verrous, recherche multicritères | `@EntityGraph`/`JOIN FETCH`, pagination généralisée, `PESSIMISTIC_WRITE`, `searchMulticriteres` |
| v2 P1.14 / P3 | ESLint, tests Vitest, TS strict, warnings Angular | ESLint flat config + 3 specs Vitest ; `strict` et `strictTemplates` actifs |
| v3 P2.1 / P2.3 | `show-sql` désactivé en prod, `ddl-auto=validate` | `application.properties:28-32` + `application-prod.properties` |
| v3 P3.1 / v2 P2.16 | JWT hors `localStorage` (mémoire uniquement), claims = source de vérité | `auth.service.ts:17,35` ; le localStorage n'est plus utilisé pour le token |
| v3 P5.4 | Nommage Maven vs package Java | `com.bibliotheque.bibesta` unifié (P2.1) |

---

# 🔧 Commandes de vérification

```bash
# Backend
cd Backend && mvn test          # → Tests run: 103, Failures: 0, Errors: 0 (2026-10-20)
cd Backend && mvn package       # build complet

# Frontend
cd frontend && npx tsc --noEmit # vérification types
cd frontend && npm run lint     # après configuration ESLint
cd frontend && npm run build    # build production

# Docker
docker compose config           # doit afficher aucun secret en clair
docker compose up --build       # backend doit devenir healthy

# Git / Secrets
git log --all -p | grep -i "yellowflash\|changez_moi"  # doit être vide après rotation
```

---

# 📋 Règles de passage entre phases

Une phase n'est considérée terminée que lorsque :
1. Toutes ses tâches sont implémentées et commitées sur la branche `dev`
2. Le `code-reviewer` a validé la revue de code (pas de secrets, pas de régression)
3. Les vérifications passent (backend `mvn test` + `mvn package`, frontend `ng build` + ESLint + tests, Docker `docker compose up`)

---

# 📦 Archivage des anciens plans (P5.4)

**Date d'archivage :** 2026-10-20 · **Branche :** `dev`

| Ancien plan | Version | Emplacement actuel | Statut |
|-------------|---------|--------------------|--------|
| `PLAN_DE_CORRECTION.md` | v1 | [`docs/archive/PLAN_DE_CORRECTION.md`](docs/archive/PLAN_DE_CORRECTION.md) | 🗄️ Archivé |
| `PLAN_CORRECTIONS_AUDIT.md` | v2 | [`docs/archive/PLAN_CORRECTIONS_AUDIT.md`](docs/archive/PLAN_CORRECTIONS_AUDIT.md) | 🗄️ Archivé |
| `PLAN_CORRECTIONS_V3.md` | v3 | [`docs/archive/PLAN_CORRECTIONS_V3.md`](docs/archive/PLAN_CORRECTIONS_V3.md) | 🗄️ Archivé |

- Les fichiers ont été **déplacés** (pas supprimés) et sont désormais en **lecture seule**.
- Un index explicatif est disponible dans [`docs/archive/README.md`](docs/archive/README.md).
- `PLAN_CORRECTIONS_AUDIT.md` était auparavant ignoré par Git ; une exception a été ajoutée
  dans `.gitignore` afin que sa copie archivée soit versionnée.
- Les éléments résiduels non couverts par ce plan ont été reportés dans
  [§ Backlog résiduel](#-backlog-résiduel-issu-des-anciens-plans-v1--v2--v3).

---

> **Fin de l'archivage (2026-10-20).** Ce document est l'unique source de vérité.
> Les anciens plans v1, v2 et v3 sont archivés dans `docs/archive/` et ne doivent plus être modifiés.