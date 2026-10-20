import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree } from '@angular/router';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { AuthService } from '../services/auth.service';
import { authGuard, guestGuard, homeGuard } from './auth.guard';

/**
 * P3.3 / P3.4 / P3.5 / P3.11 — Gardes de navigation.
 *
 * `AuthService` et `Router` sont des doubles : on teste uniquement la
 * décision de la garde (autoriser / rediriger), pas le routage réel.
 */
describe('Gardes d’authentification', () => {
  let authMock: {
    isLoggedIn: ReturnType<typeof vi.fn>;
    getRouteAccueil: ReturnType<typeof vi.fn>;
  };
  let routerMock: { createUrlTree: ReturnType<typeof vi.fn> };

  const route = {} as ActivatedRouteSnapshot;
  const state = {} as RouterStateSnapshot;

  const executer = (garde: typeof authGuard): boolean | UrlTree =>
    TestBed.runInInjectionContext(() => garde(route, state)) as boolean | UrlTree;

  beforeEach(() => {
    authMock = {
      isLoggedIn: vi.fn(),
      getRouteAccueil: vi.fn()
    };
    // `createUrlTree` renvoie un marqueur facile à inspecter.
    routerMock = {
      createUrlTree: vi.fn((commands: unknown[]) => ({ commands }))
    };

    TestBed.configureTestingModule({
      providers: [
        { provide: AuthService, useValue: authMock },
        { provide: Router, useValue: routerMock }
      ]
    });
  });

  describe('authGuard', () => {
    it('laisse passer un utilisateur connecté', () => {
      authMock.isLoggedIn.mockReturnValue(true);

      expect(executer(authGuard)).toBe(true);
      expect(routerMock.createUrlTree).not.toHaveBeenCalled();
    });

    it('redirige vers /login sans session (token expiré inclus)', () => {
      authMock.isLoggedIn.mockReturnValue(false);

      expect(executer(authGuard)).toEqual({ commands: ['/login'] });
    });
  });

  describe('guestGuard', () => {
    it('laisse passer un visiteur non connecté sur /login', () => {
      authMock.isLoggedIn.mockReturnValue(false);

      expect(executer(guestGuard)).toBe(true);
    });

    it('renvoie un bibliothécaire connecté vers /dashboard', () => {
      authMock.isLoggedIn.mockReturnValue(true);
      authMock.getRouteAccueil.mockReturnValue('/dashboard');

      expect(executer(guestGuard)).toEqual({ commands: ['/dashboard'] });
    });

    it('renvoie un utilisateur connecté vers /books', () => {
      authMock.isLoggedIn.mockReturnValue(true);
      authMock.getRouteAccueil.mockReturnValue('/books');

      expect(executer(guestGuard)).toEqual({ commands: ['/books'] });
    });
  });

  describe('homeGuard', () => {
    it('redirige la racine selon le rôle', () => {
      authMock.getRouteAccueil.mockReturnValue('/dashboard');

      expect(executer(homeGuard)).toEqual({ commands: ['/dashboard'] });
      expect(authMock.getRouteAccueil).toHaveBeenCalledOnce();
    });
  });
});
