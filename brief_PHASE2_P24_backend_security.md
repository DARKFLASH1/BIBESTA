# 📄 BRIEF — PHASE 2 / ÉTAPE 4 : P2.4 — BACKEND SÉCURITÉ & ROBUSTESSE

**Projet :** BIBESTA  
**Branche :** `dev`  
**Agents responsables :** `backend-developer` (lead) + `database-developer` (support P2.4.1 rate limiting)  
**Tâches :** P2.4.1 → P2.4.11  
**Dépendances :** P2.3 validée (pagination)  
**Gate qualité :** `code-reviewer` (doit valider avant l'étape 5)

---

## 🎯 OBJECTIF

Durcir le backend : protection brute-force login, stratégie refresh token/TTL, login uniforme 401, CORS/JDBC via env, remplacer `@Data` dangereux, HashUtil UTF-8, corriger typo, nettoyer DTOs et imports morts.

---

## 📋 TÂCHES DÉTAILLÉES

### P2.4.1 — Rate limiting / anti-brute-force sur `/api/auth/login`
**Agent : database-developer (support) + backend-developer (implémentation)**

Implémenter une protection contre les attaques par force brute sur l'endpoint de login :
- Compteur d'échecs par adresse IP (ou par email) stocké en base de données ou en mémoire (ConcurrentHashMap acceptable pour MVP).
- Après N échecs consécutifs (ex. 5), bloquer l'accès pendant T minutes (ex. 15 min).
- Réinitialiser le compteur en cas de succès.
- Ajouter un délai minimal (timing uniforme) pour éviter les attaques par canal temporel.

**Fichiers :** `SecurityConfig.java`, `AuthController.java`, nouvelle classe `LoginAttemptService` ou similaire.

### P2.4.2 — Refresh token / TTL JWT 30-60 min
**Agent : backend-developer**

Réduire le TTL du JWT à 30-60 minutes et implémenter une stratégie de refresh token :
- Option A : Refresh token avec rotation + stockage hashé + révocation (plus sécurisé).
- Option B : TTL réduit à 30-60 min sans "remember me", reconnexion requise après expiration (plus simple).

Choisir l'option et l'implémenter complètement. Documenter le choix dans le rapport.

**Fichiers :** `JwtUtil.java`, `AuthController.java`, `SecurityConfig.java`, éventuellement nouvelle entité `RefreshToken`.

### P2.4.3 — Login 401 uniforme + supprimer dummy-bcrypt
**Agent : backend-developer**

- Le login doit retourner 401 de manière uniforme (pas d'énumération de comptes via des codes différents ou des temps de réponse différents).
- Supprimer le dummy-bcrypt hardcodé utilisé pour la mitigation timing → remplacer par un hachage pré-brûlé généré à l'initialisation.
- Uniformiser : 401 pour échec auth, 403 seulement pour compte ACTIF contrôlé APRÈS mot de passe valide.

**Fichiers :** `AuthController.java`, `PasswordConfig.java`, `HashUtil.java`.

### P2.4.4 — CORS et JDBC via variables d'environnement
**Agent : backend-developer**

- Rendre les origines CORS configurables par env (`app.cors.allowed-origins`), ne pas hardcoder `localhost:4200`.
- Rendre JDBC `useSSL` et `allowPublicKeyRetrieval` via variables d'environnement, pas en dur.

**Fichiers :** `SecurityConfig.java`, `application.properties`, `application-dev.properties`, `application-prod.properties`.

### P2.4.5 — Remplacer `@Data` par `@Getter/@Setter/@ToString` sur entités lazy
**Agent : backend-developer**

Sur les 9 entités JPA avec relations lazy, remplacer `@Data` (Lombok) par :
- `@Getter` / `@Setter` uniquement
- `@ToString(onlyExplicitlyIncluded = true)` — éviter `toString` sur des proxies lazy
- Éviter `equals`/`hashCode` sur les collections

**Fichiers :** 9 entités dans `model/`.

### P2.4.6 — HashUtil UTF-8 explicite
**Agent : backend-developer**

Spécifier `StandardCharsets.UTF_8` dans `HashUtil` au lieu de compter sur le charset par défaut.

**Fichiers :** `security/HashUtil.java`.

### P2.4.7 — Corriger typo `exemplairesDiponibles` → `exemplairesDisponibles`
**Agent : backend-developer**

Corriger la typo dans `Mapper.java` et `LivreResponse.java`.

**Fichiers :** `dto/Mapper.java`, `dto/livre/LivreResponse.java`.

### P2.4.8 — Supprimer DTOs morts
**Agent : backend-developer`

Supprimer les DTOs inutilisés : `LivreRequest`, `ReservationRequest`, `dto.auth.LoginRequest`, méthodes Mapper inutilisées.

**Fichiers :** `dto/`, `Mapper.java`.

### P2.4.9 — Supprimer imports dupliqués `Page`/`Pageable`
**Agent : backend-developer`

Supprimer les imports dupliqués `Page`/`Pageable` dans `UtilisateurService.java` et autres fichiers.

**Fichiers :** `service/UtilisateurService.java`, autres fichiers concernés.

---

## ✅ CRITÈRES DE SORTIE DE L'ÉTAPE 4

| Critère | Vérification |
|---------|--------------|
| Rate limiting login implémenté | `LoginAttemptService` ou équivalent présent, testé |
| TTL JWT réduit (30-60 min) | `JwtUtil.java` ou `application.properties` |
| Refresh token implémenté (si option A) | Nouvelle entité `RefreshToken` + endpoint refresh |
| Login 401 uniforme | `AuthController.java` — 401 pour échec, pas d'énumération |
| Dummy-bcrypt supprimé | `HashUtil.java` / `PasswordConfig.java` — pas de hash hardcodé |
| CORS via env | `SecurityConfig.java` — `${app.cors.allowed-origins}` |
| JDBC SSL via env | `application.properties` — `${...}` |
| `@Data` remplacé sur entités lazy | 9 entités : `@Getter/@Setter/@ToString(onlyExplicitlyIncluded=true)` |
| `HashUtil` UTF-8 explicite | `StandardCharsets.UTF_8` |
| Typo `exemplairesDiponibles` corrigée | `Mapper.java`, `LivreResponse.java` |
| DTOs morts supprimés | `LivreRequest`, `ReservationRequest`, `dto.auth.LoginRequest` retirés |
| Imports dupliqués supprimés | `Page`/`Pageable` imports nettoyés |
| `mvn compile` OK | `./mvnw -o clean compile -q` |
| `mvn test` OK (31+ tests) | `./mvnw -o clean test` → 0 échec |
| Commit sur `dev` | `git log --oneline -1` montre le commit P2.4 |

---

## 🚨 RÈGLES DE SÉCURITÉ

- Aucun mot de passe, JWT secret, ou credential en dur dans les fichiers modifiés.
- Le dummy-bcrypt doit être remplacé par un hachage généré à l'init, pas une valeur en clair.
- Ne pas toucher aux fichiers CI/CD, Docker, ou `.env`.

---

## 👉 RÔLES

| Agent | Responsabilité |
|-------|---------------|
| **backend-developer** (lead) | Toutes les tâches P2.4.2 à P2.4.9, coordination P2.4.1, compilation, tests, commit |
| **database-developer** (support) | P2.4.1 : conception du stockage du compteur d'échecs (table DB ou mécanisme), requêtes pour le rate limiting |

**Lancez l'exécution et tenez-moi informé du résultat.**