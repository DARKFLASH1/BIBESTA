import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';
import { environment } from '../../../../../environments/environment';
import { ReservationResponse } from '../../../../core/models/entities.model';
import {
  PageResponse,
  TAILLE_PAGE_DEFAUT,
  toPageResponse
} from '../../../../core/models/page.model';

export type Reservation = ReservationResponse;

@Injectable({ providedIn: 'root' })
export class ReservationService {

  private http   = inject(HttpClient);
  private apiUrl = `${environment.apiUrl}/reservations`;

  // P2.3 : listes paginées (Page<ReservationResponse>), avec repli
  // automatique sur l'ancien format « tableau plat ».
  getTous(
    page: number = 0,
    size: number = TAILLE_PAGE_DEFAUT
  ): Observable<PageResponse<ReservationResponse>> {
    return this.http.get<ReservationResponse[] | PageResponse<ReservationResponse>>(
      this.apiUrl,
      { params: { page: page.toString(), size: size.toString() } }
    ).pipe(map((data) => toPageResponse<ReservationResponse>(data, page, size)));
  }

  getParUtilisateur(
    utilisateurId: number,
    page: number = 0,
    size: number = TAILLE_PAGE_DEFAUT
  ): Observable<PageResponse<ReservationResponse>> {
    return this.http.get<ReservationResponse[] | PageResponse<ReservationResponse>>(
      `${this.apiUrl}/utilisateur/${utilisateurId}`,
      { params: { page: page.toString(), size: size.toString() } }
    ).pipe(map((data) => toPageResponse<ReservationResponse>(data, page, size)));
  }

  creer(utilisateurId: number, livreId: number): Observable<ReservationResponse> {
    const params = new HttpParams()
      .set('utilisateurId', utilisateurId)
      .set('livreId', livreId);
    return this.http.post<ReservationResponse>(this.apiUrl, null, { params });
  }

  annuler(id: number): Observable<ReservationResponse> {
    return this.http.put<ReservationResponse>(`${this.apiUrl}/${id}/annuler`, {});
  }

  confirmer(livreId: number): Observable<unknown> {
    return this.http.put(`${this.apiUrl}/confirmer/${livreId}`, {});
  }
}
