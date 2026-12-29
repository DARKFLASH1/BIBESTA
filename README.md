# 📚 BIBESTA — Système de Gestion de Bibliothèque

[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-green.svg)](https://spring.io/projects/spring-boot)
[![Angular](https://img.shields.io/badge/Angular-22.1.7-red.svg)](https://angular.io/)
[![Java](https://img.shields.io/badge/Java-17-orange.svg)](https://openjdk.java.net/)
[![Docker](https://img.shields.io/badge/Docker-Ready-blue.svg)](https://www.docker.com/)
[![Démo en ligne](https://img.shields.io/badge/🌐_Démo-bibesta.netlify.app-brightgreen)](https://bibesta.netlify.app)
[![GitHub](https://img.shields.io/badge/Code-GitHub-black?logo=github)](https://github.com/DARKFLASH1/BIBESTA)

**Application full-stack de gestion de bibliothèque** : catalogue, exemplaires, emprunts,
réservations, amendes, abonnements, notifications et statistiques, avec authentification
JWT et contrôle des rôles (étudiant, enseignant, public, bibliothécaire).

**[🌐 Voir la démo live](https://bibesta.netlify.app)** · **[🔌 API](https://bibesta-api.onrender.com/api)** · **[💻 Code source](https://github.com/DARKFLASH1/BIBESTA)**

## 📸 Aperçu

| Connexion | Catalogue des livres |
|---|---|
| ![Connexion](docs/captures/01-login.png) | ![Catalogue](docs/captures/02-catalogue.png) |
| **Tableau de bord bibliothécaire** | **Gestion des emprunts** |
| ![Tableau de bord](docs/captures/03-dashboard-admin.png) | ![Gestion des emprunts](docs/captures/04-emprunts-admin.png) |
| **Statistiques et rapports** | **Réservations** |
| ![Statistiques](docs/captures/07-statistiques-admin.png) | ![Réservations](docs/captures/08-reservations-admin.png) |

<p align="center">
  <img src="docs/captures/05-login-mobile.png" alt="Connexion — version mobile" width="230" />
  &nbsp;&nbsp;
  <img src="docs/captures/06-catalogue-mobile.png" alt="Catalogue — version mobile" width="230" />
</p>

## 🌐 Démo en ligne

- **Application** : https://bibesta.netlify.app
- **API** : https://bibesta-api.onrender.com/api
- **Comptes de démonstration** (mot de passe `demo`) :

| Rôle | Identifiant | Mot de passe | Accès |
|---|---|---|---|
| Étudiant | `demo` | `demo` | Catalogue, réservations, emprunts, notifications |
| Bibliothécaire | `admin` | `demo` | Gestion complète : livres, emprunts, amendes, abonnements, rapports |

- **Données fictives** : base H2 en mémoire, réinitialisée à chaque redéploiement (18 livres, 5 utilisateurs, emprunts, amendes, notifications…).
- **Limite du plan gratuit** : premier chargement lent (~40–60 s) après une période
  d'inactivité (le service Render s'endort). Recharger la page si besoin.
- Sur la page de connexion, les boutons **Étudiant** et **Bibliothécaire** pré-remplissent le formulaire.

## ✨ Points techniques à retenir

- **Sécurité** : Spring Security stateless + JWT (JJWT), rôles et `@PreAuthorize`, mots de passe BCrypt.
- **Anti brute-force** : rate limiting persisté par IP **et** par identifiant (fenêtre glissante, blocage temporaire, réponses à temps constant).
- **API REST** : pagination serveur, validation Bean Validation, gestion centralisée des erreurs, DTOs typés.
- **Règles métier** : quotas d'emprunts par rôle, amendes automatiques, file de réservation FIFO, tâches planifiées (retards, expirations, rappels, purge).
- **Frontend Angular 22** : composants standalone, signals, guards + interceptors, JWT gardé **en mémoire** (pas de `localStorage`), design system SCSS avec tokens, accessibilité clavier.
- **Qualité** : tests JUnit 5 / Mockito côté backend, Vitest côté frontend, ESLint + Prettier, CI GitHub Actions.
- **DevOps** : Docker multi-stage, Docker Compose, images GHCR ; démo gratuite déployée sur **Render** (API Docker) + **Netlify** (frontend), profil `demo` sur H2 en mémoire.

## 🏗️ Architecture

**En production (démo portfolio, gratuite) :**

```
Navigateur ──▶ Netlify (Angular 22 statique, HTTPS)
                    │  appels API directs (CORS autorisé)
                    ▼
               Render (Spring Boot en Docker, profil demo)
                    ▼
               H2 en mémoire (données fictives rejouées au démarrage)
```

**En local / production classique :**

```
┌───────────────┐     ┌──────────────────┐     ┌─────────────┐
│ Angular/Nginx │────▶│   Spring Boot    │────▶│    MySQL    │
│ (Port 4200)   │     │ (8081 local, /api)│     │ (Port 3306) │
└───────────────┘     └──────────────────┘     └─────────────┘
```

### Technologies Utilisées

**Backend:**
- Spring Boot 3.3.5 (version stable recommandée pour portfolio)
- Spring Security + JWT (JJWT 0.11.5)
- Spring Data JPA / Hibernate
- MySQL 8.4 (H2 en mémoire pour les tests et le profil `demo`)
- Maven
- Java 17
- Rate limiting sur le login (anti brute-force)

**Frontend:**
- Angular 22.1.7 (composants standalone, TypeScript strict)
- RxJS 7.8 + HttpClient
- Guards (Auth & Role) + Interceptors (Auth & Error)
- Angular CDK, icônes Lucide
- Angular SSR (`@angular/ssr` + Express 5)
- Design system avec tokens SCSS (`_tokens.scss`, encre/laiton)
- Tests unitaires Vitest 4, lint ESLint (angular-eslint), Prettier

**DevOps:**
- Docker & Docker Compose
- Nginx (production frontend)

## 🚀 Démarrage Rapide

### Option 1: Avec Docker (Recommandé)

```bash
# 1. Créer le fichier d'environnement (obligatoire : les credentials
#    et JWT_SECRET sont exigés au démarrage, jamais en dur)
cp .env.example .env
#    → remplir les valeurs (MYSQL_PASSWORD, JWT_SECRET, ...)

# 2. Lancer tous les services (MySQL, Backend, Frontend)
docker compose up --build

# Ou en arrière-plan
docker compose up -d --build
```

L'application sera accessible sur:
- **Frontend:** http://localhost:4200 (conteneur Nginx `4200:80`)
- **Backend API:** http://localhost:8080/api
- **MySQL:** non exposé à l'hôte (réseau Docker interne uniquement)

### Option 2: Manuellement (Développement)

#### Prérequis
- Java 17+
- Node.js 20+
- Docker ou MySQL 8
- Maven 3.8+

#### 1. Base de données
```sql
CREATE DATABASE bibliotheque;
```

#### 2. Backend
Le backend exige les variables `DB_USERNAME`, `DB_PASSWORD` et `JWT_SECRET`
(démarrage en échec si absentes — aucun secret en dur dans le code).
Utiliser le profil `dev` avec un fichier `.env` à la racine :
```bash
cp .env.example .env   # puis remplir les valeurs

cd Backend
set -a && source ../.env && set +a
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Variables d'environnement principales (voir `.env.example`) :
```bash
export DB_USERNAME=votre_user
export DB_PASSWORD=votre_password
export JWT_SECRET=votre_cle_secrete
```

#### 3. Frontend
```bash
cd frontend
npm install
npm start -- --proxy-config proxy.conf.json
```

L'application sera accessible sur http://localhost:4200

## 👥 Identifiants de Test (environnement local)

> Compte présent dans la base de démonstration (volume Docker conservé) :
>
> | Rôle | Identifiant | Mot de passe |
> |------|-------------|--------------|
> | BIBLIOTHECAIRE (admin) | `admin` | `admin123` |
>
> Les autres comptes de la table `utilisateur` (`emartin`, `tdubois`, `spetit`,
> `mdurand`, `sleroy`, `mpetit`, `sblanc`, …) ont été créés via l'API : leur
> mot de passe n'est pas documenté, le réinitialiser (hash BCrypt) si besoin.
>
> Aucun script d'initialisation SQL n'est versionné : sur un clone vierge,
> créer le premier utilisateur directement en base (mots de passe hachés
> BCrypt), puis les autres via l'API.

| Rôle | Identifiant | Mot de passe | Permissions |
|------|-------------|--------------|-------------|
| BIBLIOTHECAIRE (admin) | admin | admin123 | Accès complet |
| BIBLIOTHECAIRE | biblio | biblio123 | Gestion livres, emprunts, utilisateurs |
| ETUDIANT | etudiant | user123 | Emprunter, consulter historique |
| ENSEIGNANT | prof | prof123 | Emprunter (quota étendu) |
| PUBLIC | public | public123 | Emprunter (quota limité) |

> Ces cinq lignes sont le **modèle des comptes à créer** (règles de rôle) :
> elles ne préexistent pas dans la base.

## 📋 Fonctionnalités Implémentées

### Backend
- ✅ Authentification JWT (token en mémoire, pas de persistance)
- ✅ Gestion des rôles (BIBLIOTHECAIRE, ETUDIANT, ENSEIGNANT, PUBLIC)
- ✅ CRUD complet: Livres, Exemplaires, Utilisateurs, Emprunts, Réservations, Amendes, Paiements, Abonnements, Notifications
- ✅ Règles métier: quotas d'emprunts, amendes automatiques, file d'attente de réservations
- ✅ Pagination server-side sur les listes principales
- ✅ Rate limiting sur l'endpoint de login (anti brute-force)
- ✅ Schéma généré par Hibernate (aucun script SQL d'initialisation)
- ✅ Tests unitaires (JUnit 5 + Mockito)
- ✅ CORS configuré pour localhost:4200
- ✅ Endpoint statistiques dashboard
- ✅ Endpoint emprunts récents

### Frontend
- ✅ Services HTTP pour toutes les entités
- ✅ Auth Interceptor (ajout automatique du token JWT)
- ✅ Error Interceptor (gestion globale des erreurs)
- ✅ Guards: auth.guard.ts, role.guard.ts
- ✅ Composants: Livres, Emprunts, Réservations, Amendes, Utilisateurs, Dashboard
- ✅ Pas de MOCK DATA - Tous les appels API sont réels
- ✅ Design system avec tokens SCSS (`_tokens.scss`, encre/laiton)
- ✅ Composant ConfirmationDialog accessible (clavier, variante danger)
- ✅ Proxy configuration pour développement
- ✅ Typage fort TypeScript (interfaces pour toutes les réponses API)
- ✅ Tests unitaires Vitest (services, guards)

## 📁 Structure du Projet

```
/workspace
├── README.md                 # Ce fichier
├── .env.example              # Modèle de variables d'environnement
├── docker-compose.yml        # Orchestration Docker (dev)
├── docker-compose.prod.yml   # Orchestration Docker (prod)
├── Backend/
│   ├── Dockerfile            # Image Spring Boot
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/com/bibliotheque/bibesta/
│       │   │   ├── BibestaApplication.java
│       │   │   ├── controller/   # 12 contrôleurs REST
│       │   │   ├── service/      # Logique métier
│       │   │   ├── repository/   # Spring Data JPA
│       │   │   ├── model/        # Entités JPA
│       │   │   ├── dto/          # Data Transfer Objects + Mapper
│       │   │   ├── security/     # JWT, SecurityConfig, rate limiting
│       │   │   └── exception/    # Gestion d'erreurs centralisée
│       │   └── resources/
│       │       ├── application.properties     # Config commune (variables d'env uniquement)
│       │       ├── application-dev.properties # Profil local (ddl-auto=update)
│       │       └── application-prod.properties
│       └── test/java/            # Tests JUnit 5 + Mockito
└── frontend/
    ├── Dockerfile            # Image Angular + Nginx
    ├── nginx.conf            # Configuration Nginx + headers sécurité
    ├── proxy.conf.json       # Proxy dev /api → http://localhost:8081
    ├── vitest.config.ts      # Configuration des tests Vitest
    ├── angular.json
    ├── package.json
    └── src/app/
        ├── core/
        │   ├── guards/       # auth.guard, role.guard
        │   ├── interceptors/ # auth.interceptor, error.interceptor
        │   ├── models/       # Interfaces TypeScript
        │   └── services/     # auth.service
        ├── features/         # Un dossier par domaine fonctionnel
        │   ├── auth/         # Connexion / déconnexion
        │   ├── users/        # Gestion des utilisateurs
        │   ├── books/        # Catalogue et gestion des livres
        │   ├── loans/        # Emprunts et retours
        │   ├── reservations/ # Réservations
        │   ├── fines/        # Amendes
        │   ├── subscriptions/# Abonnements
        │   ├── notifications/# Notifications
        │   ├── reports/      # Statistiques (dashboard)
        │   └── bibliothecaire/ # Pages réservées au bibliothécaire
        ├── layout/           # Gabarits globaux (navigation)
        └── shared/
            ├── components/   # Composants réutilisables
            └── confirmation-dialog/ # Boîte de dialogue accessible
```

## 🔧 Commandes Utiles

### Backend
```bash
# Compiler
./mvnw clean package

# Exécuter les tests
./mvnw test

# Lancer en dev
./mvnw spring-boot:run

# Vérifier les dépendances
./mvnw dependency:tree
```

### Frontend
```bash
# Installer les dépendances
npm install

# Lancer en dev avec proxy
npm start -- --proxy-config proxy.conf.json

# Build production
npm run build -- --configuration production

# Tests unitaires
npm test
```

### Docker
```bash
# Tout lancer
docker compose up --build

# Arrêter
docker compose down

# Voir les logs
docker compose logs -f

# Reconstruire un service
docker compose build backend
docker compose up -d backend
```

## 🧪 Tests

### Backend (JUnit 5 + Mockito)
Les tests unitaires couvrent les règles métier critiques:
- Quota d'emprunts par rôle
- Calcul automatique des amendes
- Gestion de la file d'attente des réservations
- Validation des abonnements actifs
- Contrats DTO, intégrité de la pagination et des fetch plans, résolution IP client, tentatives de login

Exécuter: `./mvnw test` (base H2, aucun MySQL requis)

### Frontend
Tests unitaires Vitest sur les services, guards et pages clés.

Exécuter: `npm test`

## 🧪 Procédure de test en local

### 0. Prérequis
- Java 17+, Maven (wrapper fourni), Node.js 20+, npm 11+, Docker (optionnel mais recommandé)

### 1. Environnement
```bash
cp .env.example .env
# Remplir : MYSQL_ROOT_PASSWORD, MYSQL_DATABASE, MYSQL_USERNAME,
# MYSQL_PASSWORD, JWT_SECRET (openssl rand -base64 48), JWT_EXPIRATION
```

### 2. Lancer la stack complète (Docker)
```bash
docker compose up --build
```
- Frontend : http://localhost:4200
- API Backend : http://localhost:8080/api
- Healthcheck API : http://localhost:8080/api/actuator/health

### 3. Tests automatisés Backend
```bash
cd Backend
./mvnw test                 # toute la suite (unitaire, H2)
./mvnw test -Dtest=EmpruntServiceTest   # une seule classe
./mvnw clean package        # compile + tests + jar
```

### 4. Tests automatisés Frontend
```bash
cd frontend
npm install
npm test        # tests Vitest (mode watch dans le terminal)
npm run lint    # ESLint
npm run build -- --configuration production   # vérifier le build prod
```

### 5. Vérification manuelle de bout en bout
1. Ouvrir http://localhost:4200 → page de connexion
2. Se connecter avec un compte de test (cf. tableau des identifiants ci-dessus — à créer en base, mots de passe BCrypt)
3. Vérifier : dashboard, catalogue livre, création d'emprunt, réservation, amende, abonnement, notification
4. Vérifier les règles de rôle : un compte ETUDIANT ne doit pas accéder aux pages BIBLIOTHECAIRE
5. Tester un endpoint protégé sans token (curl → 401) :
   ```bash
   curl -i http://localhost:8081/api/emprunts/en-retard
   ```
6. Recharger la page : le JWT étant en mémoire, la session repart sur la page de connexion (comportement attendu)

### 6. Développement sans Docker
```bash
# Terminal 1 — MySQL local, puis backend
cd Backend
set -a && source ../.env && set +a
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev

# Terminal 2 — frontend avec proxy /api → localhost:8081
cd frontend
npm start -- --proxy-config proxy.conf.json
```

Ports et base en local (réglages du `.env`, voir `.env.example`) :

| Réglage | Valeur | Raison |
|---|---|---|
| `SERVER_PORT` | `8081` | `8080` est souvent pris par un autre service local |
| `DB_URL` | `localhost:3309` | `docker-compose.override.yml` publie MySQL sur 3309 ; sans lui, `localhost:3306` peut viser un autre serveur MySQL |
| `DB_USERNAME` / `DB_PASSWORD` | même valeur que `MYSQL_*` | le backend lit `DB_*`, le compose lit `MYSQL_*` |

## 🛠️ Dépannage

### Erreur de connexion MySQL
```bash
# Vérifier que MySQL tourne
docker ps | grep mysql

# Ou en local
mysql -u root -p -e "SHOW DATABASES;"
```

### Erreur CORS
Vérifier que `SecurityConfig.java` autorise `http://localhost:4200`

### Token JWT expiré
Le JWT est stocké en mémoire uniquement (aucune persistance, pas de refresh token). Après expiration, l'utilisateur est redirigé vers la page de connexion et doit se reconnecter.

### Port déjà utilisé
```bash
# Changer le port backend dans application.properties
server.port=8081

# Changer le port frontend dans angular.json
"serve": {
  "options": {
    "port": 4201
  }
}
```

## 📊 Endpoints API Principaux

| Méthode | Endpoint | Description | Auth Requise |
|---------|----------|-------------|--------------|
| POST | /api/auth/login | Connexion utilisateur | ❌ |
| GET | /api/livres | Liste des livres | ❌ |
| GET | /api/emprunts/utilisateur/{id}/en-cours | Emprunts en cours | ✅ Propriétaire |
| POST | /api/emprunts | Créer un emprunt | ✅ BIBLIOTHECAIRE |
| GET | /api/emprunts/en-retard | Emprunts en retard | ✅ BIBLIOTHECAIRE |
| GET | /api/emprunts/recent?size=5 | Derniers emprunts | ✅ BIBLIOTHECAIRE |
| PUT | /api/emprunts/{id}/retour | Retourner un livre | ✅ BIBLIOTHECAIRE |
| GET | /api/statistiques/dashboard | Stats dashboard | ✅ BIBLIOTHECAIRE |
| GET | /api/reservations | Toutes réservations | ✅ BIBLIOTHECAIRE |
| POST | /api/reservations | Réserver un livre | ✅ Utilisateur connecté |
| GET | /api/amendes/utilisateur/{id} | Amendes d'un utilisateur | ✅ Propriétaire ou Bibliothécaire |
| POST | /api/paiements/amende/{id}?methodePaiement=ESPECES | Payer une amende | ✅ Bibliothécaire |

## 📝 Notes de Développement

- **Version Spring Boot 3.3.5**: Version stable recommandée pour un portfolio. Évite les versions 4.x encore expérimentales.
- **JWT Secret**: Toujours utiliser une variable d'environnement en production (`.env`, `.env.example` contient le modèle). TTL par défaut : 30 minutes (`JWT_EXPIRATION`), sans refresh token persistant.
- **Base de données**: aucun script d'initialisation SQL versionné. En dev, Hibernate crée le schéma (`ddl-auto=update` via profil `dev` / Docker). En prod : `validate` (migrations à venir).
- **Proxy Frontend**: Le fichier `proxy.conf.json` redirige `/api` vers `http://localhost:8081` (port local de l'API, `SERVER_PORT` dans `.env`).

## 🎯 Prochaines Améliorations Possibles

- [ ] Tests d'intégration avec Testcontainers
- [ ] Swagger/OpenAPI documentation
- [ ] Websockets pour notifications en temps réel
- [ ] Export PDF des rapports
- [ ] Recherche full-text Elasticsearch

## 📄 Licence

Projet académique - Usage libre pour apprentissage.

---

**Développé avec ❤️ pour démontrer les compétences Full-Stack Java/Angular**
