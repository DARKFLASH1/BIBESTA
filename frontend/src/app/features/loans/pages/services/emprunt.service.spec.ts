import { TestBed } from '@angular/core/testing';
import {
  HttpClient,
  HttpErrorResponse,
  HttpHandlerFn,
  HttpRequest
} from '@angular/common/http';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { firstValueFrom, of, throwError } from 'rxjs';

import { EmpruntService } from './emprunt.service';
import { errorInterceptor } from '../../../../core/interceptors/error.interceptor';
import { AuthService } from '../../../../core/services/auth.service';
import {
  EmpruntRequest,
  EmpruntResponse,
  StatutEmprunt
} from '../../../../core/models/entities.model';
import { PageResponse } from '../../../../core/models/page.model';
import { environment } from '../../../../../environments/environment';

/**
 * P3.2 — Tests unitaires de `EmpruntService`.
 *
 * `HttpClient` est remplacé par un double (`vi.fn()`) injecté via `TestBed`
 * (équivalent Angular de `vi.mock`) : aucun appel réseau n'est effectué.
 *
 * On vérifie à la fois :
 *  - les URLs / verbes / params HTTP (contrat avec le backend) ;
 *  - la normalisation paginée (`toPageResponse`) y compris le repli sur
 *    l'ancien format « tableau plat » ;
 *  - la propagation des erreurs, notamment le 401 qui déclenche le logout
 *    global via `errorInterceptor`.
 */
describe('EmpruntService (P3.2)', () => {
  const apiUrl = `${environment.apiUrl}/emprunts`;

  let service: EmpruntService;
  let httpMock: {
    get: ReturnType<typeof vi.fn>;
    post: ReturnType<typeof vi.fn>;
    put: ReturnType<typeof vi.fn>;
  };
  let authMock: { logout: ReturnType<typeof vi.fn> };

  const emprunt = (id: number, utilisateurId = 7): EmpruntResponse => ({
    id,
    dateDebut: '2026-09-01',
    dateRetourPrevue: '2026-09-15',
    dateRetourReelle: null,
    statut: StatutEmprunt.EN_COURS,
    utilisateurId,
    utilisateurNom: 'Diallo',
    utilisateurPrenom: 'Awa',
    livreId: 100 + id,
    livreTitre: `Livre ${id}`,
    livreAuteur: 'Auteur Test',
    exemplaireNumero: `EX-${id}`
  });

  const pageBackend = (
    content: EmpruntResponse[]
  ): PageResponse<EmpruntResponse> => ({
    content,
    totalElements: content.length,
    totalPages: 1,
    number: 0,
    size: 10,
    first: true,
    last: true,
    empty: content.length === 0
  });

  beforeEach(() => {
    httpMock = { get: vi.fn(), post: vi.fn(), put: vi.fn() };
    authMock = { logout: vi.fn() };

    TestBed.configureTestingModule({
      providers: [
        EmpruntService,
        { provide: HttpClient, useValue: httpMock },
        { provide: AuthService, useValue: authMock }
      ]
    });

    service = TestBed.inject(EmpruntService);
  });

  describe('getTous()', () => {
    it('appelle GET /emprunts avec les params de pagination', async () => {
      httpMock.get.mockReturnValue(of(pageBackend([emprunt(1), emprunt(2)])));

      const page = await firstValueFrom(service.getTous(0, 10));

      expect(httpMock.get).toHaveBeenCalledWith(apiUrl, {
        params: { page: '0', size: '10' }
      });
      expect(page.content).toHaveLength(2);
      expect(page.totalElements).toBe(2);
      expect(page.number).toBe(0);
    });

    it('transmet la page demandée au backend', async () => {
      httpMock.get.mockReturnValue(of(pageBackend([])));

      await firstValueFrom(service.getTous(2, 5));

      expect(httpMock.get).toHaveBeenCalledWith(apiUrl, {
        params: { page: '2', size: '5' }
      });
    });

    it('convertit un ancien tableau plat en page (rétrocompatibilité)', async () => {
      httpMock.get.mockReturnValue(
        of([emprunt(1), emprunt(2), emprunt(3), emprunt(4), emprunt(5)])
      );

      const page = await firstValueFrom(service.getTous(1, 2));

      expect(page.content.map((e) => e.id)).toEqual([3, 4]);
      expect(page.totalElements).toBe(5);
      expect(page.totalPages).toBe(3);
      expect(page.number).toBe(1);
      expect(page.first).toBe(false);
      expect(page.last).toBe(false);
      expect(page.empty).toBe(false);
    });

    it('retourne une page vide quand le backend renvoie null', async () => {
      httpMock.get.mockReturnValue(of(null));

      const page = await firstValueFrom(service.getTous());

      expect(page.content).toEqual([]);
      expect(page.totalElements).toBe(0);
      expect(page.empty).toBe(true);
    });
  });

  describe('getParUtilisateur()', () => {
    it('appelle GET /emprunts/utilisateur/:id', async () => {
      httpMock.get.mockReturnValue(of(pageBackend([emprunt(10, 7)])));

      const page = await firstValueFrom(service.getParUtilisateur(7, 0, 10));

      expect(httpMock.get).toHaveBeenCalledWith(`${apiUrl}/utilisateur/7`, {
        params: { page: '0', size: '10' }
      });
      expect(page.content[0].utilisateurId).toBe(7);
    });

    it('applique les valeurs de pagination par défaut', async () => {
      httpMock.get.mockReturnValue(of(pageBackend([])));

      await firstValueFrom(service.getParUtilisateur(3));

      expect(httpMock.get).toHaveBeenCalledWith(`${apiUrl}/utilisateur/3`, {
        params: { page: '0', size: '10' }
      });
    });
  });

  describe('getEnRetard()', () => {
    it('appelle GET /emprunts/en-retard avec pagination', async () => {
      httpMock.get.mockReturnValue(of(pageBackend([])));

      await firstValueFrom(service.getEnRetard(1, 20));

      expect(httpMock.get).toHaveBeenCalledWith(`${apiUrl}/en-retard`, {
        params: { page: '1', size: '20' }
      });
    });
  });

  describe('creer()', () => {
    it('poste la demande d’emprunt sur /emprunts', async () => {
      const request: EmpruntRequest = { utilisateurId: 7, exemplaireId: 99 };
      const created = emprunt(55, 7);
      httpMock.post.mockReturnValue(of(created));

      const resultat = await firstValueFrom(service.creer(request));

      expect(httpMock.post).toHaveBeenCalledWith(apiUrl, request);
      expect(resultat.id).toBe(55);
    });
  });

  describe('enregistrerRetour()', () => {
    it('appelle PUT /emprunts/:id/retour', async () => {
      const rendu: EmpruntResponse = {
        ...emprunt(55),
        dateRetourReelle: '2026-09-12',
        statut: StatutEmprunt.RETOURNE
      };
      httpMock.put.mockReturnValue(of(rendu));

      const resultat = await firstValueFrom(service.enregistrerRetour(55));

      expect(httpMock.put).toHaveBeenCalledWith(`${apiUrl}/55/retour`, {});
      expect(resultat.statut).toBe(StatutEmprunt.RETOURNE);
      expect(resultat.dateRetourReelle).toBe('2026-09-12');
    });
  });

  describe('mettreAJourRetards()', () => {
    it('appelle PUT /emprunts/retards/update', async () => {
      httpMock.put.mockReturnValue(of(undefined));

      await firstValueFrom(service.mettreAJourRetards());

      expect(httpMock.put).toHaveBeenCalledWith(`${apiUrl}/retards/update`, {});
    });
  });

  describe('gestion des erreurs', () => {
    it('propage l’HttpErrorResponse 401 à l’appelant', async () => {
      httpMock.get.mockReturnValue(
        throwError(
          () =>
            new HttpErrorResponse({
              status: 401,
              statusText: 'Unauthorized',
              url: apiUrl
            })
        )
      );

      await expect(firstValueFrom(service.getTous())).rejects.toMatchObject({
        status: 401
      });
    });

    it('un 401 intercepté déclenche le logout global', async () => {
      const requete = new HttpRequest('GET', apiUrl);
      const next: HttpHandlerFn = () =>
        throwError(
          () => new HttpErrorResponse({ status: 401, statusText: 'Unauthorized' })
        );

      const flux$ = TestBed.runInInjectionContext(() =>
        errorInterceptor(requete, next)
      );

      await expect(firstValueFrom(flux$)).rejects.toBeInstanceOf(
        HttpErrorResponse
      );
      expect(authMock.logout).toHaveBeenCalledOnce();
    });

    it('un 500 intercepté ne déconnecte pas l’utilisateur', async () => {
      const requete = new HttpRequest('GET', apiUrl);
      const next: HttpHandlerFn = () =>
        throwError(
          () =>
            new HttpErrorResponse({
              status: 500,
              statusText: 'Internal Server Error'
            })
        );

      const flux$ = TestBed.runInInjectionContext(() =>
        errorInterceptor(requete, next)
      );

      await expect(firstValueFrom(flux$)).rejects.toBeInstanceOf(
        HttpErrorResponse
      );
      expect(authMock.logout).not.toHaveBeenCalled();
    });
  });
});
