# 📄 BRIEF D'EXÉCUTION — PHASE 2 / ÉTAPE 1 : P2.1 — UNIFICATION DU NOMMAGE

**Projet :** BIBESTA — Système de Gestion de Bibliothèque  
**Branche :** `dev`  
**Agent responsable :** `architect` (pilote technique Phase 2)  
**Tâche :** P2.1 — Résoudre le conflit de nommage `groupId com.bibliotheque` (pom.xml) vs package Java `com.example.BIBESTA`  
**Dépendances :** Phase 1 terminée et validée  
**Gate qualité :** `code-reviewer` (doit valider avant de passer à l'étape 2)

---

## 🎯 OBJECTIF

Unifier l'identité du projet : le `groupId` dans `pom.xml` (`com.bibliotheque`) et le package Java (`com.example.BIBESTA`) doivent être cohérents. Recommandation : adopter `com.bibliotheque.bibesta` partout.

---

## 📋 TÂCHES DÉTAILLÉES

### 1. Analyser l'état actuel

1. Lire `Backend/pom.xml` : noter le `groupId`, `artifactId`, `version`.
2. Lire quelques fichiers Java sources pour confirmer le package actuel :
   - `Backend/src/main/java/com/example/BIBESTA/BibestaApplication.java`
   - Un controller, un service, une entité, un DTO.
3. Rechercher toutes les occurrences de `com.example.BIBESTA` dans le code Java :
   ```bash
   grep -r "com.example.BIBESTA" Backend/src/ --include="*.java" | head -50
   ```
4. Rechercher toutes les occurrences de `com.bibliotheque` dans les fichiers de config :
   ```bash
   grep -r "com.bibliotheque" Backend/ --include="*.xml" --include="*.properties" --include="*.yml" --include="*.yaml"
   ```

### 2. Décider du nommage unifié

**Recommandation :** `com.bibliotheque.bibesta`
- `groupId` : `com.bibliotheque.bibesta`
- Package Java : `com.bibliotheque.bibesta`
- `artifactId` : `bibliotheque` (peut rester inchangé)

Alternative acceptable : garder `com.bibliotheque` pour le `groupId` et renommer les packages Java en `com.bibliotheque.*`.

**Vous devez choisir et justifier le choix dans votre rapport.**

### 3. Appliquer le changement

#### a) Modifier `Backend/pom.xml`
Remplacer :
```xml
<groupId>com.bibliotheque</groupId>
```
Par :
```xml
<groupId>com.bibliotheque.bibesta</groupId>
```
(ou le choix retenu)

#### b) Renommer les packages Java
Déplacer tous les fichiers de `com/example/BIBESTA/` vers `com/bibliotheque/bibesta/` (ou le package choisi).

Tous les dossiers concernés :
- `controller/`
- `service/`
- `repository/`
- `model/`
- `dto/` (y compris `dto/utilisateur/`, `dto/reservation/`, `dto.auth/`)
- `security/`
- `exception/`

#### c) Mettre à jour les déclarations `package` dans chaque fichier Java
Chaque fichier `.java` doit avoir sa première ligne `package` mise à jour :
```java
package com.bibliotheque.bibesta.controller;
package com.bibliotheque.bibesta.service;
// etc.
```

#### d) Mettre à jour les imports
Tous les imports inter-paquets doivent être mis à jour pour refléter le nouveau package racine.

#### e) Vérifier `BibestaApplication.java`
Le point d'entrée avec `@SpringBootApplication` doit scanner le bon package. Vérifier que l'annotation `@SpringBootApplication` ou `@ComponentScan` couvre bien le nouveau package racine.

#### f) Vérifier `application.properties` / `application-dev.properties` / `application-prod.properties`
S'il y a des références au package ou au `groupId`, les mettre à jour.

### 4. Compiler et tester

1. Se placer dans `Backend/` :
   ```bash
   cd Backend
   ```
2. Compiler :
   ```bash
   ./mvnw compile -q
   ```
   ou
   ```bash
   mvn compile -q
   ```
3. Exécuter les tests :
   ```bash
   ./mvnw test
   ```
   → Doit afficher **31 tests, 0 échec, 0 erreur**.

4. Si des tests utilisent des noms de classes avec le package complet, les mettre à jour.

### 5. Commit

1. Vérifier `git status` pour voir tous les fichiers modifiés/déplacés.
2. Committer sur la branche `dev` :
   ```bash
   git add -A
   git commit -m "P2.1: Unifier nommage Maven com.bibliotheque.bibesta et package Java"
   ```

---

## ✅ CRITÈRES DE SORTIE DE L'ÉTAPE 1

| Critère | Comment vérifier |
|---------|------------------|
| `groupId` dans `pom.xml` cohérent avec le package Java | `grep` sur `pom.xml` et fichiers `.java` |
| Aucun fichier Java ne reste dans `com.example.BIBESTA` | `find Backend/src -path "*com/example/BIBESTA*"` → vide |
| Tous les `package` déclarés utilisent le nouveau package | `grep -r "^package" Backend/src/main/java/` |
| `mvn compile` passe sans erreur | `./mvnw compile -q` → succès |
| `mvn test` passe (31 tests, 0 échec) | `./mvnw test` → succès |
| Commit sur `dev` | `git log --oneline -1` montre le commit P2.1 |

---

## 🚨 RÈGLES DE SÉCURITÉ

- Aucun secret ne doit apparaître dans les fichiers modifiés.
- Ne pas modifier `application-dev.properties` pour ajouter des credentials en dur (déjà traité en Phase 0).
- Ne pas toucher aux fichiers de configuration CI/CD ou Docker pour cette étape.

---

## 👉 SUITE

Une fois cette étape terminée et validée par le `code-reviewer`, nous passerons à l'étape 2 (P2.2 : `backend-developer` + `database-developer` pour `open-in-view=false` + DTOs).

**Lancez maintenant l'exécution et tenez-moi informé du résultat.**