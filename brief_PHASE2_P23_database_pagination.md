# 📄 BRIEF — PHASE 2 / ÉTAPE 3 : P2.3 — PAGINATION (database-developer)

**Projet :** BIBESTA  
**Branche :** `dev`  
**Agent responsable :** `database-developer`  
**Tâche :** P2.3 — Support requêtes JPA paginées + requêtes de compte optimisées  
**Dépendances :** P2.2 validée  
**Coordination :** backend-developer (contrôleurs), frontend-developer (Angular)  
**Gate qualité :** `code-reviewer`

---

## 🎯 OBJECTIF

Valider et optimiser les requêtes JPA pour la pagination : `Pageable`, requêtes de compte (`COUNT`), index, et élimination des N+1 restants.

---

## 📋 TÂCHES DÉTAILLÉES

### 1. Auditer les Repository pour la pagination

Vérifier que chaque repository de liste hérite de `JpaRepository` ou `PagingAndSortingRepository` (ou déclare explicitement `Page<T> findAll(Pageable)`).

```bash
grep -rn "extends JpaRepository\|extends PagingAndSortingRepository" Backend/src/main/java/com/bibliotheque/bibesta/repository/ --include="*.java"
```

### 2. Ajouter les méthodes paginées manquantes

Pour chaque repository de liste, s'assurer qu'une méthode paginée existe :

| Repository | Méthode à vérifier/ajouter |
|------------|---------------------------|
| `EmpruntRepository` | `Page<Emprunt> findAll(Pageable)`, `Page<Emprunt> findByUtilisateurId(Integer, Pageable)` |
| `ReservationRepository` | `Page<Reservation> findAll(Pageable)`, `Page<Reservation> findByUtilisateurId(Integer, Pageable)` |
| `AmendeRepository` | `Page<Amende> findAll(Pageable)`, `Page<Amende> findByUtilisateurId(Integer, Pageable)` |
| `PaiementRepository` | `Page<Paiement> findAll(Pageable)`, `Page<Paiement> findByUtilisateurId(Integer, Pageable)` |
| `AbonnementRepository` | `Page<Abonnement> findAll(Pageable)`, `Page<Abonnement> findByUtilisateurId(Integer, Pageable)` |
| `NotificationRepository` | `Page<Notification> findAll(Pageable)`, `Page<Notification> findByUtilisateurId(Integer, Pageable)` |

### 3. Optimiser les requêtes de compte (COUNT)

Pour éviter les `COUNT` coûteux sur de grandes tables, vérifier que les requêtes de pagination utilisent bien des index sur les colonnes filtrées.

Si des requêtes `@Query` personnalisées existent, ajouter `Pageable` et s'assurer qu'elles retournent `Page<T>` :

```java
@Query("SELECT e FROM Emprunt e WHERE e.utilisateur.id = ?1")
Page<Emprunt> findByUtilisateurId(Integer utilisateurId, Pageable pageable);
```

### 4. Vérifier les index de base de données

Vérifier que les colonnes utilisées dans les filtres de pagination sont indexées :
- `emprunts.utilisateur_id`, `emprunts.statut`, `emprunts.date_debut`
- `reservations.utilisateur_id`, `reservations.livre_id`, `reservations.statut`
- `amendes.utilisateur_id`, `amendes.statut`
- `paiements.utilisateur_id`, `paiements.statut`
- `abonnements.utilisateur_id`, `abonnements.statut_paiement`
- `notifications.utilisateur_id`, `notifications.statut`

### 5. Tests de pagination

Ajouter ou vérifier des tests qui confirment :
- La pagination retourne le bon nombre d'éléments par page.
- `totalElements` correspond au total.
- Le tri (`sort`) fonctionne.
- Pas de `LazyInitializationException` avec `open-in-view=false` sur des pages paginées.

### 6. Ne pas committer directement

Le `backend-developer` est le lead de cette étape. Il committera l'ensemble après coordination. Tu peux cependant préparer les fichiers et les laisser prêts.

### 7. Rapport

Fais un rapport de synthèse : repositories audités, méthodes ajoutées, index vérifiés, tests de pagination, recommandations pour le frontend.

**Lance l'exécution.**