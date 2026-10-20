import { TestBed } from '@angular/core/testing';
import { HttpClient, HttpParams } from '@angular/common/http';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { firstValueFrom, of, throwError } from 'rxjs';

import { ReservationService } from './reservation.service';
import {
  ReservationResponse,
  StatutReservation
} from '../../../../core/models/entities.model';
import { PageResponse } from '../../../../core/models/page.model';
import { environment } from '../../../../../environments/environment';

/**
 * P3.2 — Tests unitaires de `ReservationService`.
 *
 * `HttpClient` est remplacé par un double (`vi.fn()`) injecté via `TestBed`
 * (équivalent Angular de `vi.mock`) : aucun appel réseau réel.
 *
 * Couverture :
 *  - listes paginées + repli sur l'ancien format tableau ;
 *  - réservations par utilisateur ;
 *  - création (utilisateurId + livreId en query params) ;
 *  - annulation et confirmation ;
 *  - propagation des erreurs HTTP.
 */
describe('ReservationService (P3.2)', () => {
  const apiUrl = `${environment.apiUrl}/reservations`;

  let service: ReservationService;
  let httpMock: {
    get: ReturnType<typeof vi.fn>;
    post: ReturnType<typeof vi.fn>;
    put: ReturnType<typeof vi.fn>;
  };

  const reservation = (
    id: number,
    statut: StatutReservation = StatutReservation.EN_ATTENTE
  ): ReservationResponse => ({
    id,
    dateReservation: '2026-10-01T10:00:00',
    dateConfirmation: null,
    statut,
    utilisateur: {
      id: 7,
      nom: 'Diallo',
      prenom: 'Awa',
      identifiant: 'awa.diallo'
    },
    livre: { id: 100 + id, titre: `Livre ${id}`, auteur: 'Auteur Test' }
  });

  const pageBackend = (
    content: ReservationResponse[]
  ): PageResponse<ReservationResponse> => ({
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

    TestBed.configureTestingModule({
      providers: [
        ReservationService,
        { provide: HttpClient, useValue: httpMock }
      ]
    });

    service = TestBed.inject(ReservationService);
  });

  describe('getTous()', () => {
    it('appelle GET /reservations avec pagination', async () => {
      httpMock.get.mockReturnValue(
        of(pageBackend([reservation(1), reservation(2)]))
      );

      const page = await firstValueFrom(service.getTous(0, 10));

      expect(httpMock.get).toHaveBeenCalledWith(apiUrl, {
        params: { page: '0', size: '10' }
      });
      expect(page.content).toHaveLength(2);
      expect(page.totalElements).toBe(2);
    });

    it('transmet la page et la taille demandées', async () => {
      httpMock.get.mockReturnValue(of(pageBackend([])));

      await firstValueFrom(service.getTous(3, 50));

      expect(httpMock.get).toHaveBeenCalledWith(apiUrl, {
        params: { page: '3', size: '50' }
      });
    });

    it('convertit un tableau plat en page paginée', async () => {
      httpMock.get.mockReturnValue(
        of([reservation(1), reservation(2), reservation(3)])
      );

      const page = await firstValueFrom(service.getTous(0, 2));

      expect(page.content.map((r) => r.id)).toEqual([1, 2]);
      expect(page.totalElements).toBe(3);
      expect(page.totalPages).toBe(2);
      expect(page.last).toBe(false);
    });
  });

  describe('getParUtilisateur()', () => {
    it('appelle GET /reservations/utilisateur/:id', async () => {
      httpMock.get.mockReturnValue(of(pageBackend([reservation(9)])));

      const page = await firstValueFrom(service.getParUtilisateur(7, 0, 10));

      expect(httpMock.get).toHaveBeenCalledWith(`${apiUrl}/utilisateur/7`, {
        params: { page: '0', size: '10' }
      });
      expect(page.content[0].utilisateur.id).toBe(7);
    });

    it('utilise la pagination par défaut', async () => {
      httpMock.get.mockReturnValue(of(pageBackend([])));

      await firstValueFrom(service.getParUtilisateur(7));

      expect(httpMock.get).toHaveBeenCalledWith(`${apiUrl}/utilisateur/7`, {
        params: { page: '0', size: '10' }
      });
    });
  });

  describe('creer()', () => {
    it('poste utilisateurId et livreId en query params', async () => {
      httpMock.post.mockReturnValue(of(reservation(12)));

      const resultat = await firstValueFrom(service.creer(7, 3));

      expect(httpMock.post).toHaveBeenCalledTimes(1);
      const [url, body, options] = httpMock.post.mock.calls[0];
      expect(url).toBe(apiUrl);
      expect(body).toBeNull();

      const params = options.params as HttpParams;
      expect(params).toBeInstanceOf(HttpParams);
      expect(params.get('utilisateurId')).toBe('7');
      expect(params.get('livreId')).toBe('3');
      expect(resultat.id).toBe(12);
    });
  });

  describe('annuler()', () => {
    it('appelle PUT /reservations/:id/annuler', async () => {
      httpMock.put.mockReturnValue(
        of(reservation(12, StatutReservation.ANNULEE))
      );

      const resultat = await firstValueFrom(service.annuler(12));

      expect(httpMock.put).toHaveBeenCalledWith(`${apiUrl}/12/annuler`, {});
      expect(resultat.statut).toBe(StatutReservation.ANNULEE);
    });
  });

  describe('confirmer()', () => {
    it('appelle PUT /reservations/confirmer/:livreId', async () => {
      httpMock.put.mockReturnValue(of(undefined));

      await firstValueFrom(service.confirmer(3));

      expect(httpMock.put).toHaveBeenCalledWith(`${apiUrl}/confirmer/3`, {});
    });
  });

  describe('gestion des erreurs', () => {
    it('propage les erreurs HTTP à l’appelant', async () => {
      httpMock.get.mockReturnValue(
        throwError(() => new Error('Backend indisponible'))
      );

      await expect(firstValueFrom(service.getTous())).rejects.toThrow(
        'Backend indisponible'
      );
    });

    it('propage les erreurs lors de l’annulation', async () => {
      httpMock.put.mockReturnValue(
        throwError(() => new Error('Réservation introuvable'))
      );

      await expect(firstValueFrom(service.annuler(999))).rejects.toThrow(
        'Réservation introuvable'
      );
    });
  });
});
