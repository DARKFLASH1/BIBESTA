import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';
import { environment } from '../../../../../environments/environment';
import { Abonnement } from '../../../../core/models/entities.model';
import {
  PageResponse,
  TAILLE_PAGE_DEFAUT,
  toPageResponse
} from '../../../../core/models/page.model';

/** Corps envoyé au backend pour créer un abonnement. */
export interface AbonnementPayload {
  type: string;
  dateDebut: string;
  dateFin: string;
  montant: number;
  statutPaiement: string;
}

/**
 * P2.3 — Service HTTP des abonnements (listes paginées).
 */
@Injectable({ providedIn: 'root' })
export class AbonnementService {

  private http   = inject(HttpClient);
  private apiUrl = `${environment.apiUrl}/abonnements`;

  /** Tous les abonnements (bibliothécaire) — paginé. */
  getAbonnements(
    page: number = 0,
    size: number = TAILLE_PAGE_DEFAUT
  ): Observable<PageResponse<Abonnement>> {
    return this.http.get<Abonnement[] | PageResponse<Abonnement>>(this.apiUrl, {
      params: { page: page.toString(), size: size.toString() }
    }).pipe(map((data) => toPageResponse<Abonnement>(data, page, size)));
  }

  /** Abonnements d'un utilisateur — paginé. */
  getParUtilisateur(
    utilisateurId: number,
    page: number = 0,
    size: number = TAILLE_PAGE_DEFAUT
  ): Observable<PageResponse<Abonnement>> {
    return this.http.get<Abonnement[] | PageResponse<Abonnement>>(
      `${this.apiUrl}/utilisateur/${utilisateurId}`,
      { params: { page: page.toString(), size: size.toString() } }
    ).pipe(map((data) => toPageResponse<Abonnement>(data, page, size)));
  }

  creer(utilisateurId: number, payload: AbonnementPayload): Observable<Abonnement> {
    return this.http.post<Abonnement>(
      `${this.apiUrl}/utilisateur/${utilisateurId}`,
      payload
    );
  }

  changerStatut(id: number, nouveauStatut: string): Observable<Abonnement> {
    const params = new HttpParams().set('nouveauStatut', nouveauStatut);
    return this.http.patch<Abonnement>(`${this.apiUrl}/${id}/statut`, null, { params });
  }

  supprimer(id: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }
}
