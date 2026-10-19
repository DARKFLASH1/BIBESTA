import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';
import { environment } from '../../../../../environments/environment';
import { Livre } from '../../../../core/models/entities.model';
import {
  PageResponse,
  TAILLE_PAGE_DEFAUT,
  toPageResponse
} from '../../../../core/models/page.model';

@Injectable({
  providedIn: 'root' // disponible partout dans l'application
})
export class LivreService {

  private http = inject(HttpClient);

  // L'URL de base : http://localhost:8080/api/livres
  // (le backend utilise /livres, pas /books)
  private apiUrl = `${environment.apiUrl}/livres`;

  // ── Liste paginée des livres ──────────────────────
  // P2.3 : GET /livres/page?page=0&size=10&sort=titre
  // → PageResponse<Livre> { content, totalElements, totalPages, number, size }
  getTousLesLivres(
    page: number = 0,
    size: number = TAILLE_PAGE_DEFAUT,
    sort: string = 'titre'
  ): Observable<PageResponse<Livre>> {
    return this.http.get<PageResponse<Livre>>(`${this.apiUrl}/page`, {
      params: { page: page.toString(), size: size.toString(), sort }
    });
  }

  // ── Recherche paginée (titre, auteur, ISBN, genre, langue, catégorie) ──
  // P2.3 : deux contrats coexistent selon l'avancement du backend :
  //   a) `/search` multicritère (titre, auteur, …) → liste plate : on découpe
  //      la liste côté client via `toPageResponse` ;
  //   b) `/search?query=…` paginé (Page<LivreResponse>) → on transmet `page`
  //      et `size` et le serveur pagine.
  // On envoie donc À LA FOIS les filtres détaillés, un `query` « principal »
  // et les paramètres de pagination : les deux implémentations fonctionnent.
  rechercher(
    filtres: {
      titre?: string;
      auteur?: string;
      isbn?: string;
      genre?: string;
      langue?: string;
      categorie?: string;
    },
    page: number = 0,
    size: number = TAILLE_PAGE_DEFAUT
  ): Observable<PageResponse<Livre>> {
    // HttpParams construit l'URL : /livres/search?titre=Java&auteur=Martin
    let params = new HttpParams()
      .set('page', page.toString())
      .set('size', size.toString());

    if (filtres.titre)     params = params.set('titre',     filtres.titre);
    if (filtres.auteur)    params = params.set('auteur',    filtres.auteur);
    if (filtres.isbn)      params = params.set('isbn',      filtres.isbn);
    if (filtres.genre)     params = params.set('genre',     filtres.genre);
    if (filtres.langue)    params = params.set('langue',    filtres.langue);
    if (filtres.categorie) params = params.set('categorie', filtres.categorie);

    // Terme « principal » pour l'éventuel contrat `query` (recherche unique)
    const query =
      filtres.titre || filtres.auteur || filtres.isbn ||
      filtres.genre || filtres.langue || filtres.categorie;
    if (query) params = params.set('query', query);

    return this.http.get<Livre[] | PageResponse<Livre>>(`${this.apiUrl}/search`, { params }).pipe(
      map((livres) => toPageResponse<Livre>(livres, page, size))
    );
  }

  // ── Crée un nouveau livre (bibliothécaire uniquement) ──
  creer(livre: Livre): Observable<Livre> {
    return this.http.post<Livre>(this.apiUrl, livre);
  }

  // ── Modifie un livre existant ─────────────────────
  modifier(id: number, livre: Livre): Observable<Livre> {
    return this.http.put<Livre>(`${this.apiUrl}/${id}`, livre);
  }

  // ── Supprime un livre ─────────────────────────────
  supprimer(id: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }
}
