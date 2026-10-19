import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';
import { environment } from '../../../../../environments/environment';
import { Utilisateur } from '../../../../core/models/entities.model';
import {
  PageResponse,
  TAILLE_PAGE_DEFAUT,
  toPageResponse
} from '../../../../core/models/page.model';

/** Corps envoyé au backend pour créer/modifier un utilisateur. */
export interface UtilisateurPayload {
  nom: string;
  prenom: string;
  email: string;
  identifiant: string;
  motDePasse?: string;
  contact?: string;
  dateNaissance?: string;
  sexe?: string;
  role?: string;
}

/**
 * P2.3 — Service HTTP des utilisateurs.
 *
 * La page `users-list` faisait auparavant ses appels HTTP « à la main » ;
 * tout passe désormais par ce service, comme pour les livres ou les emprunts.
 */
@Injectable({ providedIn: 'root' })
export class UtilisateurService {

  private http   = inject(HttpClient);
  private apiUrl = `${environment.apiUrl}/utilisateurs`;

  /**
   * Liste paginée : GET /utilisateurs/page?page=0&size=10
   * (renvoie directement un Page<UtilisateurResponse> côté backend).
   */
  getUtilisateurs(
    page: number = 0,
    size: number = TAILLE_PAGE_DEFAUT
  ): Observable<PageResponse<Utilisateur>> {
    return this.http.get<Utilisateur[] | PageResponse<Utilisateur>>(
      `${this.apiUrl}/page`,
      { params: { page: page.toString(), size: size.toString() } }
    ).pipe(map((data) => toPageResponse<Utilisateur>(data, page, size)));
  }

  creer(payload: UtilisateurPayload): Observable<Utilisateur> {
    return this.http.post<Utilisateur>(this.apiUrl, payload);
  }

  modifier(id: number, payload: UtilisateurPayload): Observable<Utilisateur> {
    return this.http.put<Utilisateur>(`${this.apiUrl}/${id}`, payload);
  }

  supprimer(id: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }
}
