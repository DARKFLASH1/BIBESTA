# 📄 BRIEF D'EXÉCUTION — PHASE 1 : CI/CD & BUILD REPRODUISIBLE

**Projet :** BIBESTA — Système de Gestion de Bibliothèque  
**Branche :** `dev`  
**Agent responsable :** `devops-engineer`  
**Durée estimée :** 1-2 jours  
**Dépendances :** Phase 0 terminée et validée (critères de sortie respectés)  
**Référence :** `PLAN_CONSOLIDÉ_BIBESTA.md` (sections P1.1 → P1.6)

---

## 🎯 OBJECTIF DE LA PHASE

Build et tests passent en CI ; images Docker épinglées ; scan de vulnérabilités (Trivy) activé ; publication sur GHCR avec tag SHA + semver ; workflow de déploiement production ajouté.

---

## 📋 TÂCHES DÉTAILLÉES (P1.1 → P1.6)

### Tâche P1.1 — Vérifier/finir `.github/workflows/ci.yml`

**Contexte :** Un fichier ci.yml existe déjà (d'après l'exploration initiale). Il doit couvrir : backend (`mvn verify` + tests H2), frontend (`npm ci` + build prod + lint), triggers push/PR sur `dev` et `main`.

**Fichier :** `.github/workflows/ci.yml`

**Actions :**

1. Lire le fichier actuel `.github/workflows/ci.yml`.
2. Vérifier qu'il contient :
   - Un job `backend` (ubuntu-latest, JDK 17 temurin, maven cache) qui exécute `mvn -B -ntp verify` dans `Backend/` (profil test, H2).
   - Un job `frontend` (ubuntu-latest, Node 22, npm cache depuis `frontend/package-lock.json`) qui exécute `npm ci` puis `npm run build -- --configuration production` dans `frontend/`.
   - Un job `trivy` qui dépend des jobs backend + frontend, scanne `Backend/` et `frontend/`, génère un SARIF, l'upload vers GitHub Security.
   - Triggers : `push` et `pull_request` sur branches `dev` et `main`.
   - Concurrency : `ci-${{ github.ref }}` avec cancel-in-progress.
3. Si des éléments manquent ou sont incorrects, réécrire le fichier ci.yml conforme.
4. **Lint du frontend** : comme ESLint n'est pas encore configuré (tâche P3.1 de la Phase 3), le job frontend doit au moins exécuter `npm ci` + `npm run build`. Le script `lint` sera ajouté en Phase 3. Pour l'instant, ne pas faire échouer le CI sur un lint inexistant.

**Livrable :** `.github/workflows/ci.yml` fonctionnel ; push sur `dev` déclenche backend + frontend + trivy.

---

### Tâche P1.2 — Confirmer l'absence de `-DskipTests` dans le Dockerfile backend

**Contexte :** Le Dockerfile backend doit exécuter les tests au build (`mvn clean package` sans `-DskipTests`).

**Fichier :** `Backend/Dockerfile`

**Actions :**

1. Lire `Backend/Dockerfile`.
2. Vérifier qu'il n'y a **pas** de `-DskipTests` ni de `-Dmaven.test.skip=true` dans la commande de build.
3. Si présent, le retirer.
4. Confirmer que l'étape de build exécute `mvn clean package` (tests inclus) et que l'étape runtime copie le jar produit.

**Livrable :** `Backend/Dockerfile` sans `-DskipTests` ; `mvn package` exécute les tests au build Docker.

---

### Tâche P1.3 — Vérifier `.dockerignore` Backend et frontend

**Contexte :** Les `.dockerignore` doivent exclure les artefacts de build pour éviter de les inclure dans les images.

**Fichiers :** `Backend/.dockerignore`, `frontend/.dockerignore`

**Actions :**

1. Lire les deux fichiers `.dockerignore`.
2. Vérifier que chacun exclut au minimum : `target/`, `node_modules/`, `dist/`, `.git`, `*.log`, `.env`, dossiers IDE (`.vscode/`, `.idea/`).
3. Ajouter les entrées manquantes si nécessaire.

**Livrable :** `.dockerignore` complet pour Backend et frontend.

---

### Tâche P1.4 — Épingler les images Docker par digest ou tag à patch fixe

**Contexte :** Les images doivent être épingles pour garantir la reproductibilité du build.

**Fichiers :** `Backend/Dockerfile`, `frontend/Dockerfile`, `docker-compose.yml`

**Actions :**

1. `docker-compose.yml` : confirmer que MySQL utilise `mysql:8.4.11` (déjà présent, à confirmer).
2. `Backend/Dockerfile` : confirmer `maven:3.9.16-eclipse-temurin-17` pour le build et `eclipse-temurin:17-jre-alpine-3.24` pour le runtime (déjà présents, à confirmer). Si ce sont des tags flottants (ex: `maven:3.9`), les épingler à un tag de patch fixe ou un digest.
3. `frontend/Dockerfile` : confirmer `node:22.23.2-bookworm-slim` pour le build et `nginx:1.31.2-alpine` pour le runtime (déjà présents, à confirmer). Épingler si tags flottants.
4. Éventuellement remplacer les tags par des digests SHA256 pour une reproductibilité maximale.

**Livrable :** Toutes les images Docker épinglées (tag de patch fixe ou digest).

---

### Tâche P1.5 — Activer le scan Trivy + GHCR + tag SHA/semver

**Contexte :** Un fichier `build-push.yml` existe déjà. Il doit publier sur GHCR, scanner avec Trivy, et taguer par SHA + semver.

**Fichier :** `.github/workflows/build-push.yml`

**Actions :**

1. Lire `.github/workflows/build-push.yml`.
2. Vérifier qu'il contient :
   - Trigger : `push` sur `main` et tags `v*`.
   - Registry : `ghcr.io` avec images `{repo}/backend` et `{repo}/frontend`.
   - Login avec `secrets.GITHUB_TOKEN`.
   - Docker metadata action pour les tags : `sha` (long), `ref` (branche), `semver` (pattern=`{{version}}`), `raw latest` (uniquement sur `main`).
   - `docker build-push-action@v6` pour backend (context: `Backend`) et frontend (context: `frontend`), avec cache GHA (`cache-from/to type=gha, mode=max`).
   - Scan Trivy + upload SARIF (backend au minimum, idéalement les deux).
3. Si des éléments manquent, les ajouter.
4. Confirmer que le scan Trivy génère un fichier SARIF et l'upload via `codeql-action/upload-sarif@v3` (avec `continue-on-error` pour ne pas bloquer le build en cas de vulnérabilités).

**Livrable :** `.github/workflows/build-push.yml` complet ; push sur `main` ou tag `v*` publie sur GHCR avec tags sha + semver + latest.

---

### Tâche P1.6 — Ajouter workflow de déploiement production

**Contexte :** Il n'existe pas encore de workflow de déploiement production. Il doit permettre de déployer sur prod (sur tag `v*` ou déclenchement manuel `workflow_dispatch`).

**Fichier :** `.github/workflows/deploy-prod.yml` (nouveau)

**Actions :**

1. Créer `.github/workflows/deploy-prod.yml`.
2. Le workflow doit :
   - Se déclencher sur `push` de tags `v*` OU `workflow_dispatch` (manuel).
   - Récupérer les images backend et frontend depuis GHCR (tags par SHA ou semver).
   - Déployer via `docker compose` sur un environnement de production avec un jeu d'env dédié (`.env.prod` ou secrets GitHub).
   - Inclure une étape de vérification healthcheck après déploiement.
3. Ne pas committer de `.env` avec des valeurs réelles en production.

**Livrable :** `.github/workflows/deploy-prod.yml` créé et committé sur `dev`.

---

## ✅ CRITÈRES DE SORTIE DE LA PHASE 1

| Critère | Comment vérifier |
|---------|------------------|
| ci.yml déclenche backend + frontend + trivy sur push/PR `dev` et `main` | Lire `.github/workflows/ci.yml` ; tester par un push de test sur `dev` |
| `mvn -B -ntp verify` passe dans le job backend | Vérifier les logs de la dernière exécution CI |
| `npm ci` + `npm run build -- --configuration production` passe dans le job frontend | Vérifier les logs de la dernière exécution CI |
| Aucun `-DskipTests` dans `Backend/Dockerfile` | `grep -i "skiptests" Backend/Dockerfile` → vide |
| `.dockerignore` présent et complet pour Backend + frontend | Lire les deux fichiers |
| Toutes les images épinglées (tag de patch ou digest) | `grep -E "FROM|image:"` dans Dockerfiles et docker-compose.yml |
| build-push.yml publie sur GHCR avec tags sha + semver | Lire `.github/workflows/build-push.yml` |
| Trivy scan configuré + upload SARIF | Lire `.github/workflows/build-push.yml` et `.github/workflows/ci.yml` |
| deploy-prod.yml créé | Fichier `.github/workflows/deploy-prod.yml` présent |
| Tout committé sur `dev` | `git status` propre, branche `dev` |

---

## 📦 FICHIERS CONCERNÉS RÉCAPITULATIF

| Fichier | Action |
|---------|--------|
| `.github/workflows/ci.yml` | Vérifier/compléter (backend, frontend, trivy, triggers) |
| `.github/workflows/build-push.yml` | Vérifier/compléter (GHCR, tags sha/semver, Trivy) |
| `.github/workflows/deploy-prod.yml` | **Créer** (déploiement production) |
| `Backend/Dockerfile` | Confirmer absence de `-DskipTests` ; épingler images |
| `frontend/Dockerfile` | Épingler images |
| `docker-compose.yml` | Épingler `mysql:8.4.11` |
| `Backend/.dockerignore` | Vérifier/compléter |
| `frontend/.dockerignore` | Vérifier/compléter |

---

## 🚨 RÈGLES DE SÉCURITÉ POUR CETTE PHASE

1. **Ne jamais committer de `.env` avec des valeurs réelles** (même en production). Utiliser les secrets GitHub (`secrets.GITHUB_TOKEN`, etc.).
2. **Le scan Trivy ne doit pas bloquer le build** (`continue-on-error`) mais les vulnérabilités CRITICAL/HIGH doivent être remontées dans l'onglet Security de GitHub.
3. **Les images doivent être épinglées** — pas de tags flottants comme `latest`, `node:22`, `maven:3` sans version de patch.
4. **Le deploy-prod.yml doit utiliser un jeu d'environnement dédié** (secrets GitHub pour les variables de production), jamais le `.env` de développement.

---

## 👉 PROCHAINE ÉTAPE

Une fois la Phase 1 terminée et validée, passer à la **Phase 2 — Backend sécurité & robustesse** avec les agents `architect`, `backend-developer`, `database-developer` (voir `PLAN_CONSOLIDÉ_BIBESTA.md`).