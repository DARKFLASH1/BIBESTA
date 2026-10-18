# 📄 BRIEF D'EXÉCUTION — PHASE 2 / ÉTAPE 2 : P2.2 — open-in-view=false + DTOs + EntityGraph

**Projet :** BIBESTA — Système de Gestion de Bibliothèque  
**Branche :** `dev`  
**Agents responsables :** `backend-developer` (lead) + `database-developer` (support requêtes/JPA)  
**Tâche :** P2.2 — Activer `open-in-view=false` (déjà présent) + convertir tous les retours lecture/écriture en DTOs + `@EntityGraph`/`JOIN FETCH` là où nécessaire  
**Dépendances :** P2.1 validée (nommage `com.bibliotheque.bibesta`)  
**Gate qualité :** `code-reviewer` (doit valider avant l'étape 3)

---

## 🎯 OBJECTIF

Aucune `LazyInitializationException` avec `open-in-view=false` ; tous les contrôleurs retournent des DTOs (jamais d'entités JPA brutes en sérialisation JSON) ; les relations lazy sont chargées explicitement via `@EntityGraph` ou `JOIN FETCH` là où nécessaire.

---

## 📋 CONSTAT (déjà en place)

- `spring.jpa.open-in-view=false` est **déjà présent** dans `application.properties` (L39-41).
- `EmpruntResponse` existe déjà (dto/emprunt/EmpruntResponse.java).
- Mapper.java existe déjà (dto/Mapper.java).

---

## 📋 TÂCHES DÉTAILLÉES

### 1. Inventaire des contrôleurs retournant des entités brutes

Lister tous les contrôleurs dans `Backend/src/main/java/com/bibliotheque/bibesta/controller/` qui retournent des entités JPA directement (sans DTO).

```bash
grep -rn "ResponseEntity" Backend/src/main/java/com/bibliotheque/bibesta/controller/ --include="*.java"
grep -rn "@GetMapping\|@PostMapping\|@PutMapping\|@DeleteMapping" Backend/src/main/java/com/bibliotheque/bibesta/controller/ --include="*.java"
```

### 2. Créer/compléter les DTOs manquants

Dans `Backend/src/main/java/com/bibliotheque/bibesta/dto/`, créer ou compléter les DTOs pour chaque entité exposée par les contrôleurs :

| Entité | DTO réponse | DTO request | Fichier |
|--------|------------|-------------|---------|
| Utilisateur | UtilisateurResponse | UtilisateurRequest | dto/utilisateur/ |
| Livre | LivreResponse | LivreRequest | dto/livre/ |
| Exemplaire | ExemplaireResponse | ExemplaireRequest | dto/exemplaire/ |
| Emprunt | EmpruntResponse (existe) | EmpruntRequest | dto/emprunt/ |
| Reservation | ReservationResponse | ReservationRequest | dto/reservation/ |
| Amende | AmendeResponse | AmendeRequest | dto/amende/ |
| Paiement | PaiementResponse | PaiementRequest | dto/paiement/ |
| Abonnement | AbonnementResponse | AbonnementRequest | dto/abonnement/ |
| Notification | NotificationResponse | NotificationRequest | dto/notification/ |
| Historique | HistoriqueResponse | — | dto/historique/ |
| Statistique | StatistiqueResponse | — | dto/statistique/ |

Chaque DTO doit :
- Ne contenir que les champs nécessaires à l'API (jamais de mot de passe, jamais de relations lazy complètes).
- Utiliser des types simples (String, Integer, LocalDate, enum, etc.).
- Ne pas importer d'entités JPA.

### 3. Mettre à jour le Mapper

Dans `Backend/src/main/java/com/bibliotheque/bibesta/dto/Mapper.java` :
- Ajouter des méthodes de conversion `toXxxResponse(Entite e)` et `toXxxEntity(XxxRequest r)` pour chaque DTO.
- Ne jamais exposer d'entité JPA dans une méthode publique de réponse.

### 4. Mettre à jour les contrôleurs

Pour chaque contrôleur, remplacer le retour d'entités JPA par des DTOs :

**Avant :**
```java
@GetMapping("/{id}")
public ResponseEntity<Livre> getLivre(@PathVariable Integer id) { ... }
```

**Après :**
```java
@GetMapping("/{id}")
public ResponseEntity<LivreResponse> getLivre(@PathVariable Integer id) { ... }
```

### 5. Ajouter @EntityGraph / JOIN FETCH sur les listes

Pour les endpoints de liste (GET sans ID), ajouter le chargement explicite des relations lazy pour éviter les N+1 :

```java
@EntityGraph(attributePaths = {"exemplaire.livre"})
@GetMapping
public List<EmpruntResponse> findAll() { ... }
```

Ou en JPQL avec `JOIN FETCH` dans les repository.

Priorité sur ces endpoints (liste = risque N+1 élevé) :
- `GET /emprunts` → `exemplaire.livre`, `utilisateur`
- `GET /reservations` → `livre`, `utilisateur`
- `GET /amendes` → `emprunt`, `utilisateur`
- `GET /paiements` → `abonnement`, `amende`, `utilisateur`
- `GET /abonnements` → `utilisateur`
- `GET /notifications` → `utilisateur`
- `GET /livres` → `exemplaires`
- `GET /utilisateurs` → (pas de relation lazy critique)

### 6. Mettre à jour les tests

Vérifier que les tests existants (`EmpruntServiceTest`, etc.) passent avec les nouvelles signatures de DTO. Si des tests manipulent des entités directement, les adapter.

### 7. Compiler et tester

```bash
cd Backend
./mvnw clean compile -q
./mvnw test
```

→ Doit afficher **31 tests, 0 échec, 0 erreur** (ou plus si de nouveaux tests ont été ajoutés).

### 8. Commit

```bash
git add -A
git commit -m "P2.2: DTOs partout + open-in-view=false + EntityGraph/JOIN FETCH"
```

---

## ✅ CRITÈRES DE SORTIE DE L'ÉTAPE 2

| Critère | Comment vérifier |
|---------|------------------|
| `open-in-view=false` actif | `grep "open-in-view" Backend/src/main/resources/application*.properties` |
| Aucun contrôleur ne retourne d'entité JPA brute | `grep -rn "ResponseEntity<[A-Z][a-z]+>" Backend/src/main/java/com/bibliotheque/bibesta/controller/` → doit retourner des `ResponseEntity<XxxResponse>` |
| Chaque DTO ne contient pas d'entité JPA | Vérifier qu'aucun DTO n'importe `com.bibliotheque.bibesta.model.*` |
| `@EntityGraph` ou `JOIN FETCH` sur les listes | `grep -rn "@EntityGraph\|JOIN FETCH" Backend/src/main/java/com/bibliotheque/bibesta/` |
| `mvn compile` OK | `./mvnw clean compile -q` → succès |
| `mvn test` OK (31+ tests) | `./mvnw test` → 0 échec |
| Commit sur `dev` | `git log --oneline -1` montre le commit P2.2 |

---

## 🚨 RÈGLES DE SÉCURITÉ

- Aucun mot de passe dans les DTOs (utilisateur.motDePasse doit être `@JsonIgnore` ou absent du DTO).
- Aucun secret en dur.
- Ne pas modifier les fichiers CI/CD, Docker, ou `.env`.

---

## 👉 RÔLES DES DEUX AGENTS

| Agent | Responsabilité |
|-------|---------------|
| **backend-developer** (lead) | Créer les DTOs, mettre à jour le Mapper, modifier les contrôleurs, ajouter @EntityGraph, compiler, tester, committer |
| **database-developer** (support) | Revue des requêtes JPA/JPQL, validation des `@EntityGraph` et `JOIN FETCH`, vérification des N+1, validation des requêtes paginées (préparation P2.3) |

**Lancez l'exécution et tenez-moi informé du résultat de chaque agent.**