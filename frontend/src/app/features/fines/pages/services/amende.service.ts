import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';
import { environment } from '../../../../../environments/environment';
import { Amende, Paiement } from '../../../../core/models/entities.model';
import {
  PageResponse,
  TAILLE_PAGE_DEFAUT,
  toPageResponse
} from '../../../../core/models/page.model';

/**
 * P2.3 — Service HTTP amendes & paiements.
 * Extrait de `fines-list.page.ts` pour centraliser les appels et la pagination.
 */
@Injectable({ providedIn: 'root' })
export class AmendeService {

  private http = inject(HttpClient);

  /** Toutes les amendes (bibliothécaire) — paginé. */
  getAmendes(
    page: number = 0,
    size: number = TAILLE_PAGE_DEFAUT
  ): Observable<PageResponse<Amende>> {
    return this.http.get<Amende[] | PageResponse<Amende>>(
      `${environment.apiUrl}/amendes`,
      { params: { page: page.toString(), size: size.toString() } }
    ).pipe(map((data) => toPageResponse<Amende>(data, page, size)));
  }

  /** Amendes d'un utilisateur — paginé. */
  getParUtilisateur(
    utilisateurId: number,
    page: number = 0,
    size: number = TAILLE_PAGE_DEFAUT
  ): Observable<PageResponse<Amende>> {
    return this.http.get<Amende[] | PageResponse<Amende>>(
      `${environment.apiUrl}/amendes/utilisateur/${utilisateurId}`,
      { params: { page: page.toString(), size: size.toString() } }
    ).pipe(map((data) => toPageResponse<Amende>(data, page, size)));
  }

  /** Paiement d'une amende (bibliothécaire). */
  payerAmende(amendeId: number, methodePaiement: string): Observable<Paiement> {
    const params = new HttpParams().set('methodePaiement', methodePaiement);
    return this.http.post<Paiement>(
      `${environment.apiUrl}/paiements/amende/${amendeId}`,
      null,
      { params }
    );
  }

  /** Annulation d'une amende (bibliothécaire). */
  annulerAmende(amendeId: number): Observable<Amende> {
    return this.http.patch<Amende>(
      `${environment.apiUrl}/amendes/${amendeId}/annuler`,
      {}
    );
  }
}
