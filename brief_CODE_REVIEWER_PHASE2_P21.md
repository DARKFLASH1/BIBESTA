# 📄 BRIEF — CODE REVIEWER : Validation Phase 2 / Étape 1 (P2.1)

**Projet :** BIBESTA  
**Branche :** `dev`  
**Agent responsable :** `code-reviewer`  
**Tâche à valider :** P2.1 — Unification du nommage Maven `com.bibliotheque.bibesta` vs package Java  
**Commit à réviser :** `b9ac68c`

---

## 🎯 OBJECTIF

Vérifier que la tâche P2.1 a été correctement implémentée : pas de régression, pas de secret, critères de sortie respectés, cohérence architecture.

---

## 📋 CHECKLIST DE REVUE

### 1. Cohérence du nommage
- [ ] `Backend/pom.xml` : `groupId` = `com.bibliotheque.bibesta`
- [ ] Aucun fichier Java dans `com/example/BIBESTA/` (recherche `find Backend/src -path "*com/example*"` → vide)
- [ ] Toutes les déclarations `package` commencent par `com.bibliotheque.bibesta`
- [ ] Tous les imports inter-paquets utilisent `com.bibliotheque.bibesta.*`

### 2. Compilation et tests
- [ ] `./mvnw compile -q` passe (exit 0)
- [ ] `./mvnw test` passe : 31 tests, 0 échec, 0 erreur

### 3. Sécurité
- [ ] Aucun mot de passe, JWT secret, ou credential en dur dans les fichiers modifiés
- [ ] Aucun fichier `.env` avec valeurs réelles committé
- [ ] Aucun fichier de CI/CD, Docker, ou configuration infra modifié (sauf pom.xml et sources Java)

### 4. Git
- [ ] Commit `b9ac68c` présent sur la branche `dev`
- [ ] Message de commit clair : `P2.1: Unifier nommage Maven com.bibliotheque.bibesta et package Java`
- [ ] `git status` propre après le commit

---

## ✅ CRITÈRES DE VALIDATION

Si tous les points de la checklist sont OK → **P2.1 validé**. On peut passer à l'étape 2 (P2.2 : `backend-developer` + `database-developer` pour `open-in-view=false` + DTOs).

Si un point est manquant → retour à l'agent `backend-developer` pour correction avant de continuer.

---

## 📦 FICHIERS À VÉRIFIER

- `Backend/pom.xml` (groupId)
- `Backend/src/main/java/com/bibliotheque/bibesta/` (tous les sous-dossiers)
- `Backend/src/test/java/com/bibliotheque/bibesta/` (tests)
- `git log --oneline -1` (commit b9ac68c)

---

## 👉 PROCHAINE ÉTAPE (après validation)

P2.2 — Activer/expliciter `open-in-view=false` + DTOs partout + EntityGraph/JOIN FETCH. Agents : `backend-developer` + `database-developer`.

**Lance la revue et dis-moi le résultat.**