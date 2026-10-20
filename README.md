# 📚 BIBESTA - Système de Gestion de Bibliothèque

[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-green.svg)](https://spring.io/projects/spring-boot)
[![Angular](https://img.shields.io/badge/Angular-22.1.2-red.svg)](https://angular.io/)
[![Java](https://img.shields.io/badge/Java-17-orange.svg)](https://openjdk.java.net/)
[![Docker](https://img.shields.io/badge/Docker-Ready-blue.svg)](https://www.docker.com/)

Application complète de gestion de bibliothèque avec authentification JWT, rôles utilisateurs et suivi des emprunts.

## 🏗️ Architecture

```
┌───────────────┐     ┌──────────────────┐     ┌─────────────┐
│    Angular    │────▶│   Spring Boot    │────▶│    MySQL    │
│ (Port 4200)   │     │ (Port 8080, /api)│     │ (Port 3306) │
│   Frontend    │◀────│     Backend      │◀────│  Database   │
└───────────────┘     └──────────────────┘     └─────────────┘
```

### Technologies Utilisées

**Backend:**
- Spring Boot 3.3.5 (version stable recommandée pour portfolio)
- Spring Security + JWT
- Spring Data JPA / Hibernate
- MySQL 8.0
- Maven
- Java 17

**Frontend:**
- Angular 22.1.2
- RxJS
- HttpClient
- Guards (Auth & Role)
- Interceptors (Auth & Error)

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

## 👥 Identifiants de Test

> ⚠️ Les compte rendus ci-dessous ne sont plus créés automatiquement (les scripts d'initialisation SQL ont été retirés). Créer l'utilisateur initial directement en base (mots de passe hachés BCrypt), puis les autres via l'API.

| Rôle | Email | Mot de passe | Permissions |
|------|-------|--------------|-------------|
| Administrateur | admin@bibesta.com | admin123 | Accès complet |
| Bibliothécaire | biblio@bibesta.com | biblio123 | Gestion livres, emprunts, utilisateurs |
| Étudiant | etudiant@bibesta.com | user123 | Emprunter, consulter historique |
| Enseignant | prof@bibesta.com | prof123 | Emprunter (quota étendu) |
| Public | public@bibesta.com | public123 | Emprunter (quota limité) |

## 📋 Fonctionnalités Implémentées

### Backend
- ✅ Authentification JWT (token en mémoire, pas de persistance)
- ✅ Gestion des rôles (ADMIN, BIBLIOTHECAIRE, ETUDIANT, ENSEIGNANT, PUBLIC)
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
    ├── proxy.conf.json       # Proxy dev /api → http://localhost:8080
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

### Backend
Les tests unitaires couvrent les règles métier critiques:
- Quota d'emprunts par rôle
- Calcul automatique des amendes
- Gestion de la file d'attente des réservations
- Validation des abonnements actifs

Exécuter: `./mvnw test`

### Frontend
Tests unitaires Vitest sur les services, guards et pages clés.

Exécuter: `npm test`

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
| GET | /api/amendes | Amendes utilisateur | ✅ Propriétaire |
| POST | /api/paiements | Payer une amende | ✅ Propriétaire |

## 📝 Notes de Développement

- **Version Spring Boot 3.3.5**: Version stable recommandée pour un portfolio. Évite les versions 4.x encore expérimentales.
- **JWT Secret**: Toujours utiliser une variable d'environnement en production (`.env`, `.env.example` contient le modèle). TTL par défaut : 30 minutes (`JWT_EXPIRATION`), sans refresh token persistant.
- **Base de données**: aucun script d'initialisation SQL versionné. En dev, Hibernate crée le schéma (`ddl-auto=update` via profil `dev` / Docker). En prod : `validate` (migrations à venir).
- **Proxy Frontend**: Le fichier `proxy.conf.json` redirige `/api` vers `http://localhost:8080`.

## 🎯 Prochaines Améliorations Possibles

- [ ] Tests d'intégration avec Testcontainers
- [ ] Swagger/OpenAPI documentation
- [ ] Pagination serveur pour les grandes listes
- [ ] Websockets pour notifications en temps réel
- [ ] Export PDF des rapports
- [ ] Recherche full-text Elasticsearch

## 📄 Licence

Projet académique - Usage libre pour apprentissage.

---

**Développé avec ❤️ pour démontrer les compétences Full-Stack Java/Angular**
