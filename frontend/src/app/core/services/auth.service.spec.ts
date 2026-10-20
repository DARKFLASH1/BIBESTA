import { TestBed } from '@angular/core/testing';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { of } from 'rxjs';

import { AuthService } from './auth.service';
import { LoginRequest, LoginResponse } from '../models/auth.model';
import { environment } from '../../../environments/environment';

/**
 * P3.2 — Tests unitaires de `AuthService`.
 *
 * Aucun appel HTTP réel : `HttpClient` et `Router` sont remplacés par des
 * doubles (`vi.fn()`) injectés via `TestBed` (l'équivalent Angular de
 * `vi.mock` : on mocke la dépendance, pas le module entier, pour ne pas
 * casser les symboles Angular voisins comme `HttpParams`).
 *
 * Points sensibles couverts :
 *  - décodage base64url des JWT (caractères `-` et `_`, padding) ;
 *  - lecture des claims (id, role, nom, prénom, sub) ;
 *  - stockage du token UNIQUEMENT en mémoire (jamais localStorage) ;
 *  - logout → token nul + navigation vers /login ;
 *  - robustesse face aux tokens absents / malformés.
 */
describe('AuthService (P3.2)', () => {
  let service: AuthService;
  let httpMock: { post: ReturnType<typeof vi.fn> };
  let routerMock: { navigate: ReturnType<typeof vi.fn> };

  /**
   * Encode une chaîne en base64url (RFC 4648 §5), sans padding.
   * P3.3 : encodage UTF-8 explicite — `btoa` seul ne gère que le Latin-1
   * et produirait un JWT différent de celui émis par le backend pour les
   * caractères accentués (« Traoré »).
   */
  const base64url = (texte: string): string => {
    const octets = new TextEncoder().encode(texte);
    let binaire = '';
    for (const o of octets) binaire += String.fromCharCode(o);
    return btoa(binaire).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
  };

  /** Fabrique un JWT factice (signature non vérifiée côté frontend). */
  const forgeToken = (payload: Record<string, unknown>): string => {
    const header = base64url(JSON.stringify({ alg: 'HS256', typ: 'JWT' }));
    const body = base64url(JSON.stringify(payload));
    return `${header}.${body}.signatureDeTest`;
  };

  const tokenValide = forgeToken({
    id: 42,
    role: 'BIBLIOTHECAIRE',
    nom: 'Diallo',
    prenom: 'Awa',
    sub: 'awa.diallo'
  });

  /** Simule une connexion réussie (le token est mémorisé au subscribe). */
  const connecter = (token: string): void => {
    const reponse: LoginResponse = {
      token,
      role: 'BIBLIOTHECAIRE',
      nom: 'Diallo',
      prenom: 'Awa',
      identifiant: 'awa.diallo',
      id: 42
    };
    httpMock.post.mockReturnValue(of(reponse));
    service.login({ identifiant: 'awa.diallo', motDePasse: 'secret' }).subscribe();
  };

  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();

    httpMock = { post: vi.fn() };
    routerMock = { navigate: vi.fn() };

    TestBed.configureTestingModule({
      providers: [
        AuthService,
        { provide: HttpClient, useValue: httpMock },
        { provide: Router, useValue: routerMock }
      ]
    });

    service = TestBed.inject(AuthService);
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  describe('login()', () => {
    it('envoie les identifiants au bon endpoint et mémorise le token', () => {
      const credentials: LoginRequest = {
        identifiant: 'awa.diallo',
        motDePasse: 'secret'
      };
      httpMock.post.mockReturnValue(of({ token: tokenValide } as LoginResponse));

      service.login(credentials).subscribe();

      expect(httpMock.post).toHaveBeenCalledTimes(1);
      expect(httpMock.post).toHaveBeenCalledWith(
        `${environment.apiUrl}/auth/login`,
        credentials
      );
      expect(service.getToken()).toBe(tokenValide);
    });

    it('ne stocke le token qu’à l’émission (stockage en mémoire)', () => {
      httpMock.post.mockReturnValue(of({ token: tokenValide } as LoginResponse));

      const flux$ = service.login({
        identifiant: 'awa.diallo',
        motDePasse: 'secret'
      });

      // Observable froid : rien n'est stocké tant qu'on n'est pas abonné.
      expect(service.getToken()).toBeNull();

      flux$.subscribe();

      expect(service.getToken()).toBe(tokenValide);
      // P3.1 : aucune persistance navigateur (protection XSS).
      expect(localStorage.getItem('token')).toBeNull();
      expect(localStorage.length).toBe(0);
      expect(sessionStorage.length).toBe(0);
    });
  });

  describe('décodage base64url', () => {
    it('décode un payload contenant le caractère base64url « _ »', () => {
      // Le JSON `{"role":"ETUDIANT","sub":"? "}` produit un « / » en base64,
      // remplacé par « _ » en base64url. Un atob() naïf échouerait ici.
      const token = forgeToken({ role: 'ETUDIANT', sub: '? ' });
      expect(token.split('.')[1]).toContain('_');

      connecter(token);

      expect(service.getRole()).toBe('ETUDIANT');
    });

    it('décode un payload contenant le caractère base64url « - »', () => {
      // `{"role":"BIBLIOTHECAIRE","sub":"> "}` produit un « + » en base64,
      // remplacé par « - » en base64url.
      const token = forgeToken({ role: 'BIBLIOTHECAIRE', sub: '> ' });
      expect(token.split('.')[1]).toContain('-');

      connecter(token);

      expect(service.getRole()).toBe('BIBLIOTHECAIRE');
    });

    it('gère les payloads dont la longueur impose un padding', () => {
      // Plusieurs longueurs → mod 4 = 0, 2 ou 3 avant ré-ajout du padding.
      const tokens = [
        forgeToken({ role: 'PUBLIC' }),
        forgeToken({ role: 'ETUDIANT', id: 7 }),
        forgeToken({ role: 'ENSEIGNANT', id: 1234, nom: 'Traoré' })
      ];

      for (const token of tokens) {
        connecter(token);
        expect(service.isLoggedIn()).toBe(true);
      }
    });

    it('retourne null pour un payload qui n’est pas un objet JSON', () => {
      const token = `${base64url('{"alg":"HS256"}')}.${base64url('"chaine"')}.sig`;
      connecter(token);

      expect(service.getRole()).toBeNull();
      expect(service.isLoggedIn()).toBe(false);
    });
  });

  describe('lecture des claims', () => {
    beforeEach(() => connecter(tokenValide));

    it('getId() retourne l’id du JWT', () => {
      expect(service.getId()).toBe(42);
      expect(service.getCurrentUserId()).toBe(42);
    });

    it('getRole() retourne le rôle du JWT', () => {
      expect(service.getRole()).toBe('BIBLIOTHECAIRE');
      expect(service.getCurrentUserRole()).toBe('BIBLIOTHECAIRE');
    });

    it('isBibliothecaire() est vrai pour le rôle BIBLIOTHECAIRE', () => {
      expect(service.isBibliothecaire()).toBe(true);
    });

    it('isBibliothecaire() est faux pour les autres rôles', () => {
      connecter(forgeToken({ role: 'ETUDIANT', id: 8 }));

      expect(service.isBibliothecaire()).toBe(false);
    });

    it('getNomComplet() retourne « prénom nom »', () => {
      expect(service.getNomComplet()).toBe('Awa Diallo');
    });

    it('préserve les caractères accentués (UTF-8)', () => {
      // P3.3 — non-régression : `atob` seul renvoyait « TraorÃ© ».
      connecter(forgeToken({ role: 'BIBLIOTHECAIRE', nom: 'Traoré', prenom: 'Awa' }));

      expect(service.getNomComplet()).toBe('Awa Traoré');
      expect(service.getCurrentUserNom()).toBe('Traoré');
    });

    it('préserve les caractères multi-octets (arabe, emoji)', () => {
      connecter(forgeToken({ nom: 'Ôumar 中文', prenom: 'Fatimata', sub: 'f.oumar' }));

      expect(service.getNomComplet()).toBe('Fatimata Ôumar 中文');
    });

    it('getRouteAccueil() renvoie /dashboard pour un bibliothécaire', () => {
      expect(service.getRouteAccueil()).toBe('/dashboard');
    });

    it('getRouteAccueil() renvoie /books pour les autres rôles', () => {
      connecter(forgeToken({ role: 'ETUDIANT', id: 8 }));

      expect(service.getRouteAccueil()).toBe('/books');
    });

    it('getRouteAccueil() renvoie /books sans rôle', () => {
      connecter(forgeToken({ id: 9 }));

      expect(service.getRouteAccueil()).toBe('/books');
    });

    it('getNomComplet() retombe sur le nom seul si le prénom est absent', () => {
      connecter(forgeToken({ nom: 'Diallo', sub: 'awa.diallo' }));

      expect(service.getNomComplet()).toBe('Diallo');
    });

    it('getNomComplet() retombe sur « sub » si nom et prénom sont absents', () => {
      connecter(forgeToken({ sub: 'awa.diallo' }));

      expect(service.getNomComplet()).toBe('awa.diallo');
    });

    it('getCurrentUserNom() retourne le nom puis « sub » en repli', () => {
      expect(service.getCurrentUserNom()).toBe('Diallo');

      connecter(forgeToken({ sub: 'awa.diallo' }));

      expect(service.getCurrentUserNom()).toBe('awa.diallo');
    });

    it('getId() retourne 0 quand le claim id est absent', () => {
      connecter(forgeToken({ role: 'ETUDIANT' }));

      expect(service.getId()).toBe(0);
    });

    it('getRole() retourne null quand le claim role est absent', () => {
      connecter(forgeToken({ id: 3 }));

      expect(service.getRole()).toBeNull();
      expect(service.getCurrentUserRole()).toBe('');
      expect(service.isBibliothecaire()).toBe(false);
    });
  });

  describe('logout()', () => {
    it('efface le token et navigue vers /login', () => {
      connecter(tokenValide);
      expect(service.isLoggedIn()).toBe(true);

      service.logout();

      expect(service.getToken()).toBeNull();
      expect(service.isLoggedIn()).toBe(false);
      expect(routerMock.navigate).toHaveBeenCalledOnce();
      expect(routerMock.navigate).toHaveBeenCalledWith(['/login']);
    });

    it('est idempotent même sans session active', () => {
      service.logout();

      expect(service.getToken()).toBeNull();
      expect(routerMock.navigate).toHaveBeenCalledWith(['/login']);
    });
  });

  describe('isLoggedIn()', () => {
    it('retourne false sans token', () => {
      expect(service.isLoggedIn()).toBe(false);
    });

    it('retourne true avec un JWT valide', () => {
      connecter(tokenValide);

      expect(service.isLoggedIn()).toBe(true);
    });

    it('retourne false pour un token sans les 3 segments', () => {
      connecter('token-sans-points');

      expect(service.isLoggedIn()).toBe(false);
      expect(service.getRole()).toBeNull();
    });

    it('retourne false pour un payload JSON invalide', () => {
      const token = `${base64url('{"alg":"HS256"}')}.${base64url('{pas-du-json')}.sig`;
      connecter(token);

      expect(service.isLoggedIn()).toBe(false);
    });
  });
});
