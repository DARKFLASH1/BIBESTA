import { describe, it, expect } from 'vitest';
import {
  PageResponse,
  TAILLE_PAGE_DEFAUT,
  estPageResponse,
  pageVide,
  paramsPagination,
  toPageResponse
} from './page.model';

/**
 * P2.3 — Tests unitaires du contrat de pagination (module pur, sans Angular).
 *
 * Objectif : garantir que les pages Angular reçoivent TOUJOURS une structure
 * `PageResponse<T>` exploitable, que le backend renvoie :
 *   - une vraie Page<Spring Data> (`{ content, totalElements, … }`), ou
 *   - l'ancien format « tableau plat » (rétrocompatibilité).
 */
describe('P2.3 — page.model', () => {

  describe('toPageResponse', () => {
    it('retourne les métadonnées telles quelles quand le backend pagine', () => {
      const page: PageResponse<string> = {
        content: ['a', 'b'],
        totalElements: 5,
        totalPages: 3,
        number: 1,
        size: 2,
        first: false,
        last: false,
        empty: false
      };

      const resultat = toPageResponse(page, 0, TAILLE_PAGE_DEFAUT);

      expect(resultat.content).toEqual(['a', 'b']);
      expect(resultat.totalElements).toBe(5);
      expect(resultat.totalPages).toBe(3);
      expect(resultat.number).toBe(1);
      expect(resultat.size).toBe(2);
      expect(resultat.first).toBe(false);
      expect(resultat.last).toBe(false);
      expect(resultat.empty).toBe(false);
    });

    it('découpe une liste plate (ancien contrat) selon page et size', () => {
      const liste = [1, 2, 3, 4, 5, 6, 7];

      const page0 = toPageResponse(liste, 0, 3);
      expect(page0.content).toEqual([1, 2, 3]);
      expect(page0.totalElements).toBe(7);
      expect(page0.totalPages).toBe(3);
      expect(page0.number).toBe(0);
      expect(page0.first).toBe(true);
      expect(page0.last).toBe(false);

      const page2 = toPageResponse(liste, 2, 3);
      expect(page2.content).toEqual([7]);
      expect(page2.number).toBe(2);
      expect(page2.first).toBe(false);
      expect(page2.last).toBe(true);
    });

    it('borne une page hors limites sur la dernière page', () => {
      const resultat = toPageResponse([1, 2, 3], 99, 2);

      expect(resultat.number).toBe(1);
      expect(resultat.content).toEqual([3]);
      expect(resultat.last).toBe(true);
    });

    it('gère null / undefined comme une page vide', () => {
      const resultat = toPageResponse<string>(null, 0, 10);

      expect(resultat.content).toEqual([]);
      expect(resultat.totalElements).toBe(0);
      expect(resultat.empty).toBe(true);
      expect(resultat.last).toBe(true);
    });
  });

  describe('estPageResponse', () => {
    it('reconnaît une Page Spring Data', () => {
      expect(estPageResponse({ content: [], totalElements: 0 })).toBe(true);
    });

    it('rejette un tableau plat et les valeurs nulles', () => {
      expect(estPageResponse([])).toBe(false);
      expect(estPageResponse(null)).toBe(false);
      expect(estPageResponse({ items: [] })).toBe(false);
    });
  });

  describe('pageVide', () => {
    it('initialise une page vide cohérente', () => {
      const vide = pageVide<string>(20);

      expect(vide.content).toEqual([]);
      expect(vide.totalElements).toBe(0);
      expect(vide.totalPages).toBe(0);
      expect(vide.number).toBe(0);
      expect(vide.size).toBe(20);
      expect(vide.first).toBe(true);
      expect(vide.last).toBe(true);
      expect(vide.empty).toBe(true);
    });
  });

  describe('paramsPagination', () => {
    it('construit page et size en chaînes', () => {
      expect(paramsPagination(2, 20)).toEqual({ page: '2', size: '20' });
    });

    it('ajoute sort si fourni et borne les valeurs négatives', () => {
      expect(paramsPagination(-3, 0, 'titre,asc')).toEqual({
        page: '0',
        size: '1',
        sort: 'titre,asc'
      });
    });
  });
});
