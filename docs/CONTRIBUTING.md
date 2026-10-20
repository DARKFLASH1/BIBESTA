# 🤝 Guide de Contribution — BIBESTA

> Ce document définit les conventions à respecter pour toute contribution au projet : commits, branches, revues de code, conventions de code, exécution en local et tests.

---

## Table des matières

1. [Workflow Git (Git Flow simplifié)](#1-workflow-git-git-flow-simplifié)
2. [Conventions de commit](#2-conventions-de-commit)
3. [Checklist de Pull Request](#3-checklist-de-pull-request)
4. [Conventions de code](#4-conventions-de-code)
5. [Lancer le projet en développement](#5-lancer-le-projet-en-développement)
6. [Lancer les tests](#6-lancer-les-tests)
7. [Règles d'or](#7-règles-dor)

---

## 1. Workflow Git (Git Flow simplifié)

Le projet utilise un Git Flow à deux branches de référence :

```
main ────────────► branche de production (releases uniquement)
  │
  └── dev ───────► branche d'intégration (frontière de travail par défaut)
        │
        └── feat|fix|docs/<sujet> ──► branches de fonctionnalité
```

- **`main`** : uniquement des merges de `dev` (état jugé stable/démo).
- **`dev`** : branche de travail par défaut. Toute contribution part de `dev` et y retourne.
- **Branches de fonctionnalité** : nommage `feat/<sujet>`, `fix/<sujet>`, `docs/<sujet>`, `refactor/<sujet>` (kebab-case, en minuscules).

```bash
# Démarrer une contribution
git checkout dev && git pull origin dev
git checkout -b feat/pagination-emprunts

# Rentrer le travail dans dev via une Pull Request (voir checklist §3)
# On ne pousse jamais directement sur main.
```

---

## 2. Conventions de commit

Format : `type(scope): description` (en français pour la description, minuscules).

```bash
feat(frontend): ajouter pagination sur la liste des livres
fix(backend): corriger le calcul des amendes au retour
docs(readme): mettre à jour les commandes de démarrage
chore(deps): montée de version de vitest
refactor(backend): extraire la logique de quota dans une classe dédiée
test(frontend): couvrir le auth guard sans token
```

Types autorisés :

| Type | Usage |
|---|---|
| `feat` | Nouvelle fonctionnalité |
| `fix` | Correction de bug |
| `docs` | Documentation uniquement |
| `refactor` | Recherche sans changement de comportement |
| `test` | Ajout ou correction de tests |
| `chore` | Dépendances, build, CI, tâches diverses |

Règles :

- **Un commit = une intention** cohérente (mélanger `feat` et `fix` dans un même commit est un signal d'alarme).
- Le scope correspond au périmètre modifié : `frontend`, `backend`, `docs`, `deps`, `docker`…
- En multi-phases (un même thème partagé en plusieurs commits), lister les bornes : "P4.1-P4.5: design system - tokens encre/laiton".
- Pas de secrets, pas d'IDs de tickets internes confidentiels dans le message.

---

## 3. Checklist de Pull Request

> **Cible : toujours `dev`.** Une PR ne passe pas en revue tant que la checklist n'est pas au complet.

### Qualité
- [ ] `mvn test` (ou `./mvnw test`) passe — backend
- [ ] `npm test` passe — frontend (Vitest)
- [ ] `npm run lint` passe (ESLint, aucune erreur) — frontend
- [ ] TypeScript compile sans erreur (`ng build`)

### Build (fabricabilité)
- [ ] `docker compose up --build` démarre proprement (MySQL healthy → backend healthy → frontend)
- [ ] Pas de régression sur les parcours principaux : login, catalogue, emprunt, retour

### Sécurité
- [ ] **Aucun credential en dur** (DB, JWT, IP, email) — tout passe par `.env` / variables d'environnement
- [ ] `.env` non versionné, `.env.example` à jour si une variable a été ajoutée
- [ ] Endpoint exposé : contrôle d'accès défini (public / authentifié / rôle / propriétaire)
- [ ] Aucune donnée sensible dans les logs ou les messages d'erreur

### Conventions
- [ ] Aucune couleur et aucun style codés en dur : tokens du design system uniquement (voir §4)
- [ ] Commits conformes au format `type(scope): description`
- [ ] Documentation (READMEs) à jour si le comportement, la config ou les commandes changent

---

## 4. Conventions de code

### Frontend (Angular 22, TypeScript strict)

- **Design system obligatoire** : pas de couleur hexadécimale ni de taille codée en dur dans les composants. Toutes les couleurs vivent dans les variables CSS de `frontend/src/styles.scss` (palette encre/laiton, espacements, rayons, ombres) — référence : `DESIGN_SYSTEM_FRONTEND.md` à la racine.
- **ESLint** : `npm run lint` doit passer sans erreur ; corriger la règle plutôt que la masquer dans le code (une exception est à justifier en revue).
- **TypeScript strict** : pas de `any` ; les interfaces doivent refléter les payloads réels de l'API (types dédiés, réutilisés).
- **Standalone + Signals** : composants standalone, état local en `signal()` / `computed()` ; `RxJS` réservé aux flux HTTP.
- **Pas de valeurs de mock** : tout appel doit passer par un service HTTP réel.
- **Token JWT** : en mémoire uniquement (`AuthService`), jamais dans `localStorage`/`sessionStorage`, pas de refresh token.

### Backend (Spring Boot 3.3.5, Java 17)

- **Aucun credential en dur** : toute la chaîne, du contrôleur au modèle, lit les secrets via variables d'environnement (`${DB_USERNAME}`, `${DB_PASSWORD}`, `${JWT_SECRET}`) — le démarrage échoue si elles sont absentes.
- **`@Transactional`** sur toute écriture multitable.
- **`ddl-auto`** : `update` uniquement en dev / Docker (profil `dev`) ; `prod` (`validate`) en prod.
- **Logique métier uniquement dans la couche `service`** (le `controller` sécurise et délègue).
- **Conventions Java** : `PascalCase` pour les enums et classes, `camelCase` pour champs/méthodes, `snake_case` en base (via `@Table`/`@Column`).
- **Open Session in View désactivé** : toute relation `lazy` doit être explicitement chargée (`EntityGraph`, `JOIN FETCH`).

---

## 5. Lancer le projet en développement

### Option A — Docker (recommandé)

```bash
cp .env.example .env    # puis remplir les valeurs
docker compose up --build
```

> Frontend : <http://localhost:4200> — Backend : <http://localhost:8080/api> — MySQL : réseau Docker interne uniquement.

### Option B — Manuelle

```bash
# Backend (profil dev : schema Hibernate en update, show-sql)
cp .env.example .env && \
set -a && source .env && set +a

cd Backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev

# Frontend (autre terminal)
cd frontend
npm install
npm start -- --proxy-config proxy.conf.json   # http://localhost:4200
```

---

## 6. Lancer les tests

### Backend

```bash
cd Backend
./mvnw test
```

Couverture attendue : règles métier critiques (quotas, amendes, file de réservations,
abonnements actifs), intégrité de la pagination (`PaginationIntegrityTest`),
contrat des DTO d'API (`ApiDtoContractTest`).

### Frontend

```bash
cd frontend
npm test        # Vitest (watch mode)
# ou
npm test -- --run   # exécution unique (CI)
```

```bash
# Lint
npm run lint
```

---

## 7. Règles d'or

1. **Pas de secret versionné** : jamais de vrai mot de passe ou clé dans `.env.example`, le code, la docs, ou le message de commit.
2. **`dev` avant `main`** : même une micro-correction passe par une branche + PR vers `dev`.
3. **Documentation à jour avec le code** : les deux `README` décrivent l'état réel (Angular 22, Java 17, `.env`, port 4200). Toute évolution impactant l'un ou l'autre se corrige dans le même lot.
4. **Ne pas improviser des scripts d'init SQL** : le schéma est géré par Hibernate (dev) ; les migrations formelles arriveront plus tard.
5. **Version Spring Boot stable** : rester sur la ligne 3.x (3.3.5) ; pas de montée de version majeure sans discussion en revue.

---

*BIBESTA — Projet académique. En cas de doute, la checklist PR fait foi.*
