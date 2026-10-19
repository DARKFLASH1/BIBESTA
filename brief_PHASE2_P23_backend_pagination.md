# 📄 BRIEF — PHASE 2 / ÉTAPE 3 : P2.3 — PAGINATION (backend-developer)

**Projet :** BIBESTA  
**Branche :** `dev`  
**Agent responsable :** `backend-developer`  
**Tâche :** P2.3 — Pagination générale sur emprunts, réservations, amendes, paiements, abonnements, notifications  
**Dépendances :** P2.2 validée (DTOs + open-in-view=false + EntityGraph)  
**Coordination :** database-developer (requêtes JPA), frontend-developer (consommation Angular)  
**Gate qualité :** `code-reviewer` (doit valider avant l'étape 4)

---

## 🎯 OBJECTIF

Remplacer les listes non paginées (`List<XxxResponse>`) par des listes paginées (`Page<XxxResponse>`) sur tous les endpoints de liste, pour éviter de charger des milliers d'enregistrements en mémoire.

---

## 📋 TÂCHES DÉTAILLÉES

### 1. Inventaire des endpoints de liste non paginés

Identifier tous les `GET` qui retournent `List<XxxResponse>` sans pagination :

```bash
grep -rn "List<.*Response>" Backend/src/main/java/com/bibliotheque/bibesta/controller/ --include="*.java"
grep -rn "findAll" Backend/src/main/java/com/bibliotheque/bibesta/repository/ --include="*.java"
```

### 2. Modifier les Repository pour retourner Page<Entité>

Pour chaque repository concerné, ajouter ou vérifier la méthode paginée :

```java
Page<Emprunt> findAll(Pageable pageable);
Page<Reservation> findAll(Pageable pageable);
Page<Amende> findAll(Pageable pageable);
Page<Paiement> findAll(Pageable pageable);
Page<Abonnement> findAll(Pageable pageable);
Page<Notification> findAll(Pageable pageable);
```

Si des méthodes de recherche existent (ex. `findByUtilisateurId`), ajouter leur version paginée :
```java
Page<Emprunt> findByUtilisateurId(Integer utilisateurId, Pageable pageable);
```

### 3. Modifier les Contrôleurs

Remplacer le retour `List<XxxResponse>` par `Page<XxxResponse>` et ajouter le paramètre `Pageable` :

**Avant :**
```java
@GetMapping
public ResponseEntity<List<EmpruntResponse>> findAll() {
    return ResponseEntity.ok(mapper.toResponses(service.findAll()));
}
```

**Après :**
```java
@GetMapping
public ResponseEntity<Page<EmpruntResponse>> findAll(Pageable pageable) {
    return ResponseEntity.ok(mapper.toPageResponse(service.findAll(pageable)));
}
```

### 4. Mettre à jour le Service et le Mapper

- Le service doit appeler `repository.findAll(pageable)` et retourner `Page<Entité>`.
- Le Mapper doit convertir `Page<Entité>` → `Page<XxxResponse>` (conserver la pagination : `content`, `totalElements`, `totalPages`, `number`, `size`).

### 5. Endpoints de recherche multicritère

Si des endpoints de recherche existent (ex. `searchMulticriteres`), ajouter la pagination :
```java
Page<LivreResponse> search(String query, Pageable pageable);
```

### 6. Compiler et tester

```bash
cd Backend
./mvnw -o clean compile -q
./mvnw -o clean test
```

→ Doit passer avec **0 échec**.

### 7. Commit

```bash
git add -A
git commit -m "P2.3: Pagination générale emprunts/reservations/amendes/paiements/abonnements/notifications"
```

---

## ✅ CRITÈRES DE SORTIE

| Critère | Vérification |
|---------|--------------|
| Repository retournent `Page<Entité>` | `grep -rn "Page<" Backend/src/main/java/com/bibliotheque/bibesta/repository/` |
| Contrôleurs retournent `Page<XxxResponse>` | `grep -rn "Page<.*Response>" Backend/src/main/java/com/bibliotheque/bibesta/controller/` |
| `Pageable` paramètre sur tous les GET de liste | Vérifier chaque contrôleur de liste |
| `mvn compile` OK | `./mvnw -o clean compile -q` |
| `mvn test` OK (0 échec) | `./mvnw -o clean test` |
| Commit sur `dev` | `git log --oneline -1` |

---

## 🚨 RÈGLES

- Ne pas modifier le frontend (c'est l'agent `frontend-developer`).
- Ne pas toucher aux fichiers CI/CD, Docker, ou credentials.
- Conserver le contrat JSON des champs de chaque DTO (ajouter seulement la structure de pagination : `content`, `totalElements`, `totalPages`, `number`, `size`).

**Lance l'exécution.**