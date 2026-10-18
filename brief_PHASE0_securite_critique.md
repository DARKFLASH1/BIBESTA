# 📄 BRIEF D'EXÉCUTION — PHASE 0 : SÉCURITÉ CRITIQUE

**Projet :** BIBESTA — Système de Gestion de Bibliothèque  
**Branche :** `dev`  
**Agent responsable :** `devops-engineer`  
**Durée estimée :** 1 jour (Immédiat)  
**Dépendances :** Aucune (c'est la première phase)

---

## 🎯 OBJECTIF DE LA PHASE

Aucun secret en clair dans le repository ni dans la sortie de `docker compose config` ; MySQL non exposé sur l'hôte ; le backend passe en état `healthy` au démarrage de `docker compose up`.

---

## 📋 TÂCHES DÉTAILLÉES (P0.1 → P0.6)

### Tâche P0.1 — Rotation des secrets exposés dans l'historique git

**Contexte :** Les commits `456690c` → `fbd34f2` contiennent des secrets en clair : `yellowflash` (mot de passe DB) et `changez_moi_en_dev...` (JWT secret). S'ils ont été utilisés hors dev local, ils doivent être révoqués.

**Actions :**

1. Vérifier l'exposition dans l'historique :
   ```bash
   git log --all -p | grep -iE "yellowflash|changez_moi"
   ```

2. Si des secrets sont trouvés dans l'historique :
   - Les considérer comme **compromis** → les révoquer/changer sur tous les services où ils ont pu être utilisés.
   - Nettoyer l'historique git (optionnel mais recommandé) :
     ```bash
     # Exemple avec git filter-repo ou BFG (à adapter selon l'outil disponible)
     # Ou simplement commettre de nouveaux secrets et considérer les anciens comme compromis
     ```

3. Commettre un nouveau `JWT_SECRET` fort et un nouveau mot de passe DB dans le `.env` local (non versionné).

**Livrable :** Aucune occurrence de `yellowflash` ni `changez_moi` dans `git log --all -p`.

---

### Tâche P0.2 — Créer `.env.example` versionné à la racine

**Contexte :** `.env` est déjà dans `.gitignore` (ligne 17-20). Il manque le fichier exemple versionné qui documente les variables requises.

**Actions :**

1. Créer le fichier `/home/darkflash1/projet/BIBESTA/.env.example` avec le contenu suivant :

   ```env
   # ============================================================
   # BIBESTA — Variables d'environnement (exemple)
   # Copier ce fichier vers .env et remplir les valeurs réelles.
   # .env NE DOIT JAMAIS ÊTRE VERSIONNÉ (déjà dans .gitignore).
   # ============================================================

   # Base de données MySQL
   MYSQL_ROOT_PASSWORD=root_password_ici
   MYSQL_DATABASE=bibliotheque
   MYSQL_USERNAME=bibesta_user
   MYSQL_PASSWORD=db_password_ici

   # Backend Spring Boot
   APP_PROFILE=prod
   DB_USERNAME=bibesta_user
   DB_PASSWORD=db_password_ici
   JWT_SECRET=jwt_secret_min_32_caracteres_aleatoires_ici
   CORS_ALLOWED_ORIGINS=http://localhost:4200

   # Chaîne JDBC (générée automatiquement dans docker-compose, surcharge optionnelle)
   # SPRING_DATASOURCE_URL=jdbc:mysql://mysql:3306/bibliotheque?useSSL=false&serverTimezone=UTC&zeroDateTimeBehavior=convertToNull
   ```

2. Vérifier que `.gitignore` contient bien `.env`, `.env.local`, `.env.*` avec l'exception `!.env.example` (déjà présent aux lignes 17-20).

**Livrable :** Fichier `.env.example` créé à la racine, versionnable, contenant tous les placeholders requis par `docker-compose.yml`.

---

### Tâche P0.3 — Retirer l'exposition du port MySQL sur l'hôte

**Contexte :** Actuellement `docker-compose.yml` publie le port MySQL `3306:3306` sur l'hôte, ce qui expose la base de données directement sur le réseau de l'hôte.

**Fichier :** `docker-compose.yml` (ligne 14)

**Actions :**

1. Ouvrir `docker-compose.yml`.
2. Supprimer le bloc `ports:` du service `mysql` (lignes 13-14 environ).
3. Le service mysql doit rester accessible uniquement via le réseau Docker interne `bibesta_network`.

**Avant :**
```yaml
    volumes:
      - mysql_data:/var/lib/mysql
      - ./Backend/src/main/resources/db:/docker-entrypoint-initdb.d
    networks:
      - bibesta_network
    healthcheck:
      test: ["CMD", "mysqladmin", "ping", "-h", "localhost"]
```

**Après (suppression de `ports` si présent) :**
```yaml
    volumes:
      - mysql_data:/var/lib/mysql
      - ./Backend/src/main/resources/db:/docker-entrypoint-initdb.d
    networks:
      - bibesta_network
    healthcheck:
      test: ["CMD", "mysqladmin", "ping", "-h", "localhost"]
```

*(Note : dans le fichier actuel, il n'y a pas de bloc `ports` sur mysql — vérifier et confirmer l'absence. Si présent, le retirer.)*

**Livrable :** `docker-compose.yml` sans exposition du port MySQL sur l'hôte.

---

### Tâche P0.4 — Supprimer les credentials commités de `application-dev.properties`

**Contexte :** `application-dev.properties` contient des credentials en dur qui doivent être remplacés par des références aux variables d'environnement.

**Fichier :** `Backend/src/main/resources/application-dev.properties`

**Actions :**

1. Lire le fichier actuel.
2. Remplacer toute valeur en dur de `spring.datasource.password`, `spring.datasource.username`, `app.jwt.secret` par des placeholders `${VAR:?message}` ou supprimer les lignes si elles sont déjà gérées par `application.properties`.
3. S'assurer qu'aucun mot de passe ni secret ne reste en clair dans ce fichier.

**Livrable :** `application-dev.properties` sans credentials en dur ; démarrage en échec si variable manquante.

---

### Tâche P0.5 — Vérifier `spring-boot-starter-actuator` et healthcheck backend

**Contexte :** Le healthcheck du backend dans `docker-compose.yml` utilise `wget` sur alpine (déjà corrigé précédemment, à confirmer). L'actuator doit être présent dans le pom pour exposer `/api/actuator/health`.

**Fichiers :** `Backend/pom.xml`, `docker-compose.yml` (lignes 42-47)

**Actions :**

1. Vérifier que `Backend/pom.xml` contient `spring-boot-starter-actuator` :
   ```bash
   grep -n "actuator" Backend/pom.xml
   ```
   Si absent, ajouter :
   ```xml
   <dependency>
       <groupId>org.springframework.boot</groupId>
       <artifactId>spring-boot-starter-actuator</artifactId>
   </dependency>
   ```

2. Vérifier le healthcheck dans `docker-compose.yml` :
   ```yaml
   healthcheck:
     test: ["CMD", "wget", "-q", "--spider", "http://localhost:8080/api/actuator/health"]
     interval: 30s
     timeout: 10s
     retries: 5
     start_period: 40s
   ```

3. Confirmer que l'image runtime (`eclipse-temurin:17-jre-alpine-3.24`) contient `wget` (alpine le possède généralement, ou installer via `apk add --no-cache wget` dans le Dockerfile si nécessaire).

**Livrable :** Actuator présent ; healthcheck `wget` fonctionnel sur alpine.

---

### Tâche P0.6 — Validation complète de la Phase 0

**Actions :**

1. Créer un `.env` local à partir de `.env.example` avec des valeurs de test (ne pas le committer) :
   ```bash
   cp .env.example .env
   # éditer .env avec des valeurs réelles
   ```

2. Lancer la configuration pour vérifier l'absence de secrets :
   ```bash
   docker compose config
   ```
   → Vérifier qu'aucune valeur de mot de passe ou JWT_SECRET n'apparaît en clair (seuls les placeholders `${...}` ou des valeurs masquées).

3. Lancer les services :
   ```bash
   docker compose up --build
   ```

4. Vérifier que le backend passe en état `healthy` :
   ```bash
   docker compose ps
   # Le conteneur bibesta_backend doit afficher "healthy"
   ```

5. Vérifier que MySQL n'est pas accessible sur localhost:3306 depuis l'hôte :
   ```bash
   # Ne doit pas répondre
   mysqladmin ping -h localhost -P 3306
   ```

6. Arrêter et nettoyer :
   ```bash
   docker compose down
   ```

7. Committer les modifications sur la branche `dev` :
   ```bash
   git add .env.example docker-compose.yml Backend/src/main/resources/application-dev.properties Backend/pom.xml
   git commit -m "P0: Sécurité critique — secrets retirés, MySQL non exposé, healthcheck OK"
   ```

**Livrable :** Commit sur `dev` avec toutes les corrections P0.

---

## ✅ CRITÈRES DE SORTIE DE LA PHASE 0

| Critère | Comment vérifier |
|---------|------------------|
| Aucun secret en clair dans `docker compose config` | `docker compose config` ne montre pas `yellowflash`, `changez_moi`, ni mot de passe DB en clair |
| `.env.example` créé et versionné | Fichier présent à la racine, dans `.gitignore` avec exception `!.env.example` |
| MySQL non exposé sur l'hôte | Pas de `ports: 3306:3306` dans `docker-compose.yml` pour le service mysql |
| `application-dev.properties` sans credentials en dur | Aucun mot de passe/JWT secret en clair dans ce fichier |
| `spring-boot-starter-actuator` présent | `grep actuator Backend/pom.xml` retourne une dépendance |
| Backend `healthy` au démarrage | `docker compose ps` affiche `bibesta_backend` en `healthy` |
| Commit sur `dev` | Toutes les modifications commitées sur la branche `dev` |

---

## 📦 FICHIERS CONCERNÉS RÉCAPITULATIF

| Fichier | Action |
|---------|--------|
| `.env.example` (nouveau) | Créer avec tous les placeholders |
| `.gitignore` | Vérifier `.env` + `!.env.exception` (déjà présent) |
| `docker-compose.yml` | Retirer `ports: 3306:3306` sur mysql ; confirmer healthcheck `wget` |
| `Backend/src/main/resources/application-dev.properties` | Supprimer credentials en dur |
| `Backend/pom.xml` | Ajouter `spring-boot-starter-actuator` si absent |
| `Backend/Dockerfile` | Vérifier que `wget` est disponible dans l'image alpine (ou l'ajouter) |

---

## 🚨 RÈGLES DE SÉCURITÉ POUR CETTE PHASE

1. **Ne jamais committer un `.env` avec des valeurs réelles.** Seul `.env.example` est versionné.
2. **Considérer les secrets trouvés dans l'historique git comme compromis.** Les révoquer sur tous les services concernés.
3. **Ne pas exposer MySQL sur l'hôte** en production (accès uniquement via réseau Docker interne).
4. **Le démarrage doit échouer si une variable d'environnement requise est manquante** (placeholders `${VAR:?message}` déjà en place dans docker-compose).

---

## 👉 PROCHAINE ÉTAPE

Une fois la Phase 0 terminée et validée, passer à la **Phase 1 — CI/CD & Build reproductible** avec l'agent `devops-engineer` (voir `PLAN_CONSOLIDÉ_BIBESTA.md`).