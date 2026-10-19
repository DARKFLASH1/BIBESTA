import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../../../environments/environment';
import { EmpruntResponse, EmpruntRequest } from '../../../../core/models/entities.model';
import {
  PageResponse,
  TAILLE_PAGE_DEFAUT,
  toPageResponse
} from '../../../../core/models/page.model';
import { map } from 'rxjs/operators';

@Injectable({ providedIn: 'root' })
export class EmpruntService {

  private http   = inject(HttpClient);
  private apiUrl = `${environment.apiUrl}/emprunts`;

  // P2.3 : les endpoints de liste renvoient une Page<EmpruntResponse>.
  // `toPageResponse` tolère l'ancien format (tableau plat) pour ne pas
  // casser l'application si le backend n'est pas encore redéployé.
  getTous(
    page: number = 0,
    size: number = TAILLE_PAGE_DEFAUT
  ): Observable<PageResponse<EmpruntResponse>> {
    return this.http.get<EmpruntResponse[] | PageResponse<EmpruntResponse>>(this.apiUrl, {
      params: { page: page.toString(), size: size.toString() }
    }).pipe(map((data) => toPageResponse<EmpruntResponse>(data, page, size)));
  }

  getParUtilisateur(
    utilisateurId: number,
    page: number = 0,
    size: number = TAILLE_PAGE_DEFAUT
  ): Observable<PageResponse<EmpruntResponse>> {
    return this.http.get<EmpruntResponse[] | PageResponse<EmpruntResponse>>(
      `${this.apiUrl}/utilisateur/${utilisateurId}`,
      { params: { page: page.toString(), size: size.toString() } }
    ).pipe(map((data) => toPageResponse<EmpruntResponse>(data, page, size)));
  }

  getEnRetard(
    page: number = 0,
    size: number = TAILLE_PAGE_DEFAUT
  ): Observable<PageResponse<EmpruntResponse>> {
    return this.http.get<EmpruntResponse[] | PageResponse<EmpruntResponse>>(
      `${this.apiUrl}/en-retard`,
      { params: { page: page.toString(), size: size.toString() } }
    ).pipe(map((data) => toPageResponse<EmpruntResponse>(data, page, size)));
  }

  creer(request: EmpruntRequest): Observable<EmpruntResponse> {
    return this.http.post<EmpruntResponse>(this.apiUrl, request);
  }

  enregistrerRetour(id: number): Observable<EmpruntResponse> {
    return this.http.put<EmpruntResponse>(`${this.apiUrl}/${id}/retour`, {});
  }

  mettreAJourRetards(): Observable<void> {
    return this.http.put<void>(`${this.apiUrl}/retards/update`, {});
  }
}
