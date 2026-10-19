import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';
import { environment } from '../../../../../environments/environment';
import { Notification } from '../../../../core/models/entities.model';
import {
  PageResponse,
  TAILLE_PAGE_DEFAUT,
  toPageResponse
} from '../../../../core/models/page.model';

/**
 * P2.3 — Service HTTP des notifications.
 * Les listes sont paginées ; le badge « non lues » dispose d'un endpoint
 * de comptage dédié (`/count`) pour ne pas dépendre de la page courante.
 */
@Injectable({ providedIn: 'root' })
export class NotificationService {

  private http   = inject(HttpClient);
  private apiUrl = `${environment.apiUrl}/notifications`;

  /** Notifications d'un utilisateur — paginé. */
  getParUtilisateur(
    utilisateurId: number,
    page: number = 0,
    size: number = TAILLE_PAGE_DEFAUT
  ): Observable<PageResponse<Notification>> {
    return this.http.get<Notification[] | PageResponse<Notification>>(
      `${this.apiUrl}/utilisateur/${utilisateurId}`,
      { params: { page: page.toString(), size: size.toString() } }
    ).pipe(map((data) => toPageResponse<Notification>(data, page, size)));
  }

  /** Nombre de notifications non lues (badge). */
  compterNonLues(utilisateurId: number): Observable<number> {
    return this.http.get<number>(
      `${this.apiUrl}/utilisateur/${utilisateurId}/count`
    );
  }

  marquerLue(notificationId: number): Observable<Notification> {
    return this.http.patch<Notification>(`${this.apiUrl}/${notificationId}/lue`, {});
  }

  marquerToutesLues(utilisateurId: number): Observable<unknown> {
    return this.http.patch(
      `${this.apiUrl}/utilisateur/${utilisateurId}/toutes-lues`,
      {}
    );
  }

  supprimer(notificationId: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${notificationId}`);
  }
}
