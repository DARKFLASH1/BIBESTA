import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';

/**
 * P3.11 — Protège les routes authentifiées.
 *
 * Redirige vers /login quand il n'y a pas de session valide (token absent
 * ou expiré). Après reconnexion, `LoginComponent` renvoie vers l'accueil
 * du rôle via `AuthService.getRouteAccueil()`.
 */
export const authGuard: CanActivateFn = () => {
  const authService = inject(AuthService);
  const router = inject(Router);

  if (authService.isLoggedIn()) {
    return true; // connecté → accès autorisé
  }

  // pas connecté (ou token expiré) → redirige vers login
  return router.createUrlTree(['/login']);
};

/**
 * P3.11 — Empêche un utilisateur déjà connecté de revenir sur /login.
 * Il est renvoyé vers l'accueil de SON rôle :
 *   - BIBLIOTHECAIRE → /dashboard
 *   - autres rôles    → /books
 */
export const guestGuard: CanActivateFn = () => {
  const authService = inject(AuthService);
  const router = inject(Router);

  if (!authService.isLoggedIn()) {
    return true;
  }

  return router.createUrlTree([authService.getRouteAccueil()]);
};

/**
 * P3.5 — Accueil dépendant du rôle.
 * La route racine `''` ne redirige plus systématiquement vers /books :
 * un bibliothécaire atterrit sur son tableau de bord.
 */
export const homeGuard: CanActivateFn = () => {
  const authService = inject(AuthService);
  const router = inject(Router);

  return router.createUrlTree([authService.getRouteAccueil()]);
};
