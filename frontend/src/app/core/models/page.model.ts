/**
 * P2.3 — Contrat de pagination partagé avec le backend Spring Boot.
 *
 * Le backend renvoie désormais des `org.springframework.data.domain.Page<T>`
 * sérialisés par Jackson avec la structure suivante :
 *   { content, totalElements, totalPages, number, size, first, last, empty }
 *
 * ⚠️ Contrat de coordination (backend-developer / database-developer) :
 *   - les endpoints de liste acceptent `page` (0-based) et `size` en query params ;
 *   - `number` = index de page 0-based (identique à `Page.getNumber()`).
 *
 * Ce module est PUR (aucune dépendance Angular) → testable directement en vitest.
 */

/** Réponse paginée normalisée (page 0-based, comme Spring Data). */
export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  /** Index de la page courante, 0-based. */
  number: number;
  size: number;
  first: boolean;
  last: boolean;
  empty: boolean;
}

/** Taille de page par défaut de l'application. */
export const TAILLE_PAGE_DEFAUT = 10;

/** Tailles proposées dans le sélecteur de pagination. */
export const TAILLES_PAGE = [5, 10, 20, 50];

/**
 * Taille utilisée pour remplir les listes déroulantes (sélection d'un livre,
 * d'un utilisateur…). On veut « tout » sans avoir à gérer une pagination dans
 * un `<select>` : 500 est largement suffisant pour l'inventaire de la
 * bibliothèque et reste borné (pas de chargement infini).
 */
export const TAILLE_LISTE_COMPLETE = 500;

/** Page vide (utile pour l'état initial des signaux). */
export function pageVide<T>(size: number = TAILLE_PAGE_DEFAUT): PageResponse<T> {
  return {
    content: [],
    totalElements: 0,
    totalPages: 0,
    number: 0,
    size,
    first: true,
    last: true,
    empty: true,
  };
}

/** Vrai si la valeur ressemble à une réponse paginée Spring Data. */
export function estPageResponse<T>(value: unknown): value is PageResponse<T> {
  return (
    !!value &&
    typeof value === 'object' &&
    !Array.isArray(value) &&
    Array.isArray((value as { content?: unknown }).content)
  );
}

/**
 * Normalise une réponse HTTP en `PageResponse<T>`.
 *
 * Rétrocompatibilité : tant que le backend n'a pas encore basculé un endpoint
 * en `Page<T>`, il renvoie un tableau plat. On construit alors une page
 * « virtuelle » en découpant la liste côté client (mêmes `content`, `number`,
 * `totalPages`…). Ainsi les pages Angular fonctionnent **avant et après** le
 * déploiement du backend paginé.
 */
export function toPageResponse<T>(
  data: PageResponse<T> | T[] | null | undefined,
  page: number = 0,
  size: number = TAILLE_PAGE_DEFAUT
): PageResponse<T> {
  if (estPageResponse<T>(data)) {
    const p = data;
    const content = p.content ?? [];
    const number = typeof p.number === 'number' ? p.number : page;
    const totalElements =
      typeof p.totalElements === 'number' ? p.totalElements : content.length;
    const totalPages =
      typeof p.totalPages === 'number'
        ? p.totalPages
        : Math.max(1, Math.ceil(totalElements / size));
    return {
      content,
      totalElements,
      totalPages,
      number,
      size: typeof p.size === 'number' ? p.size : size,
      first: typeof p.first === 'boolean' ? p.first : number <= 0,
      last: typeof p.last === 'boolean' ? p.last : number >= totalPages - 1,
      empty: typeof p.empty === 'boolean' ? p.empty : content.length === 0,
    };
  }

  // Fallback : liste plate → découpage client (backend pas encore paginé).
  const tous = Array.isArray(data) ? data : [];
  const totalElements = tous.length;
  const totalPages = Math.max(1, Math.ceil(totalElements / size));
  const safePage = Math.min(Math.max(page, 0), totalPages - 1);
  const debut = safePage * size;
  const content = tous.slice(debut, debut + size);

  return {
    content,
    totalElements,
    totalPages,
    number: safePage,
    size,
    first: safePage === 0,
    last: safePage >= totalPages - 1,
    empty: content.length === 0,
  };
}

/**
 * Construit les query params de pagination attendus par Spring Data.
 * `sort` est optionnel (ex. `titre`, `dateDebut,desc`).
 */
export function paramsPagination(
  page: number,
  size: number,
  sort?: string
): Record<string, string> {
  const params: Record<string, string> = {
    page: String(Math.max(page, 0)),
    size: String(Math.max(size, 1)),
  };
  if (sort) params['sort'] = sort;
  return params;
}
