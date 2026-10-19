# 📄 BRIEF — PHASE 2 / ÉTAPE 3 : P2.3 — PAGINATION (frontend-developer)

**Projet :** BIBESTA  
**Branche :** `dev`  
**Agent responsable :** `frontend-developer`  
**Tâche :** P2.3 — Adaptation des services et pages Angular pour consommer des réponses paginées  
**Dépendances :** P2.2 validée ; backend exposes `Page<XxxResponse>`  
**Coordination :** backend-developer (contrats API), database-developer (requêtes JPA)  
**Gate qualité :** `code-reviewer`

---

## 🎯 OBJECTIF

Adapter les services HTTP Angular et les pages pour consommer des réponses paginées (`Page<XxxResponse>` avec `content`, `totalElements`, `totalPages`, `number`, `size`) au lieu de listes plates (`List<XxxResponse>`).

---

## 📋 TÂCHES DÉTAILLÉES

### 1. Identifier les services frontend consommant des listes

Rechercher tous les appels HTTP qui attendent une liste plate :

```bash
grep -rn "getAll\|findAll\|list" frontend/src/app/ --include="*.ts" | grep -i "http\|observable\|pipe\|subscribe" | head -40
```

Pages concernées probablement : `books-list`, `my-loans`, `manage-loans`, `reservations-list`, `fines-list`, `users-list`, `subscriptions-list`, `notifications-list`, `dashboard`.

### 2. Créer des interfaces de réponse paginée TypeScript

Dans `frontend/src/app/core/models/`, créer une interface générique :

```typescript
export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
  first: boolean;
  last: boolean;
  empty: boolean;
}
```

### 3. Mettre à jour les services HTTP

Pour chaque service qui consomme une liste, modifier le type de retour :

**Avant :**
```typescript
getAll(): Observable<EmpruntResponse[]> {
  return this.http.get<EmpruntResponse[]>(`${this.apiUrl}/emprunts`);
}
```

**Après :**
```typescript
getAll(page: number = 0, size: number = 10): Observable<PageResponse<EmpruntResponse>> {
  return this.http.get<PageResponse<EmpruntResponse>>(`${this.apiUrl}/emprunts`, {
    params: { page: page.toString(), size: size.toString() }
  });
}
```

### 4. Mettre à jour les pages (composants)

Pour chaque page affichant une liste :
- Ajouter des signaux/états pour `page`, `size`, `totalElements`, `totalPages`.
- Appeler le service avec les paramètres de pagination.
- Afficher `content` au lieu de la liste brute.
- Ajouter un composant de pagination (précédent, suivant, numéros de page, taille de page).

### 5. Mettre à jour les templates HTML

- Remplacer `*ngFor="let item of items"` par `*ngFor="let item of items().content"` (si signaux) ou `*ngFor="let item of items.content"`.
- Ajouter les contrôles de pagination (boutons précédent/suivant, indicateur de page).

### 6. Compiler et tester

```bash
cd frontend
npx tsc --noEmit
npm test
```

→ Doit passer avec **0 erreur**.

### 7. Commit

```bash
git add -A
git commit -m "P2.3: Frontend adapté à la pagination des listes backend"
```

---

## ✅ CRITÈRES DE SORTIE

| Critère | Vérification |
|---------|--------------|
| Interface `PageResponse<T>` créée | `frontend/src/app/core/models/` |
| Services retournent `PageResponse<T>` | `grep -rn "PageResponse" frontend/src/app/ --include="*.ts"` |
| Pages utilisent `.content` pour itérer | `grep -rn "\.content" frontend/src/app/ --include="*.html" --include="*.ts"` |
| Contrôles de pagination présents | Boutons précédent/suivant sur les pages de liste |
| `tsc --noEmit` OK | `npx tsc --noEmit` |
| `npm test` OK | `npm test` |
| Commit sur `dev` | `git log --oneline -1` |

---

## 🚨 RÈGLES

- Ne pas modifier le backend (c'est l'agent `backend-developer`).
- Ne pas toucher aux fichiers CI/CD, Docker, ou credentials.
- Conserver la rétrocompatibilité si possible, ou coordonner avec le backend-developer sur le changement de contrat.

**Lance l'exécution.**