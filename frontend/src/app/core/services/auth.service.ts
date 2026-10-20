import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import { environment } from '../../../environments/environment';
import { LoginRequest, LoginResponse } from '../models/auth.model';

/** Payload utile du JWT (émis par le backend Spring Boot). */
interface JwtPayload {
  id?: number;
  role?: string;
  nom?: string;
  prenom?: string;
  sub?: string;
}

// P3.1 : le JWT n'est PLUS jamais stocké dans localStorage (exposition XSS).
// Il vit uniquement en mémoire, attaché au service (header Authorization).
// Conséquence voulue : rafraîchir la page = reconnexion (pas de session persistée).
@Injectable({ providedIn: 'root' })
export class AuthService {

  private http = inject(HttpClient);
  private router = inject(Router);
  private apiUrl = `${environment.apiUrl}/auth`;
  private token: string | null = null;

  private isBrowser(): boolean {
    return typeof window !== 'undefined';
  }

  login(request: LoginRequest): Observable<LoginResponse> {
    return this.http.post<LoginResponse>(`${this.apiUrl}/login`, request).pipe(
      tap(response => {
        // Stockage en mémoire uniquement (P3.1). Jamais dans localStorage.
        if (this.isBrowser()) this.token = response.token;
      })
    );
  }

  logout(): void {
    this.token = null;
    this.router.navigate(['/login']);
  }

  isLoggedIn(): boolean {
    return !!this.token && !!this.decodePayload();
  }

  getToken(): string | null {
    return this.token;
  }

  // Décode un segment JWT encodé en base64url (RFC 4648 §5).
  // `atob` ne gère PAS les caractères '-' et '_' du base64url → remplacement
  // propre par l'alphabet base64 standard avant décodage (P3.2).
  //
  // P3.3 : `atob` renvoie une chaîne « binaire » (1 caractère = 1 octet),
  // pas du texte Unicode. Les claims sont encodés en UTF-8 par le backend :
  // il faut donc reconstruire les octets puis les décoder avec TextDecoder,
  // sinon « Traoré » devient « TraorÃ© » (mojibake Latin-1).
  private decodeSegment(segment: string): JwtPayload | null {
    try {
      let s = segment.replace(/-/g, '+').replace(/_/g, '/');
      const pad = s.length % 4;
      if (pad === 2) s += '==';
      else if (pad === 3) s += '=';
      else if (pad === 1) return null; // longueur base64 impossible

      const binaire = atob(s);
      const octets = Uint8Array.from(binaire, (c) => c.charCodeAt(0));
      const payload: unknown = JSON.parse(new TextDecoder().decode(octets));

      // Vérifie que c'est bien un objet JSON (évite les payloads invalides)
      if (!payload || typeof payload !== 'object') return null;
      return payload as JwtPayload;
    } catch {
      return null;
    }
  }

  // Décode le payload JWT en UNE fois. Retourne null si absent/invalide.
  private decodePayload(): JwtPayload | null {
    const token = this.getToken();
    if (!token) return null;
    const parts = token.split('.');
    if (parts.length !== 3) return null;
    return this.decodeSegment(parts[1]);
  }

  getId(): number {
    return this.decodePayload()?.id ?? 0;
  }

  getRole(): string | null {
    return this.decodePayload()?.role ?? null;
  }

  getCurrentUserId(): number {
    return this.getId();
  }

  getCurrentUserRole(): string {
    return this.decodePayload()?.role || '';
  }

  isBibliothecaire(): boolean {
    return this.getRole() === 'BIBLIOTHECAIRE';
  }

  /**
   * Chemin d'accueil selon le rôle (P3.5 / P3.11).
   * Source unique de vérité pour le redirect post-login : `login`,
   * `authGuard` et `guestGuard` s'appuient tous dessus.
   */
  getRouteAccueil(): string {
    return this.isBibliothecaire() ? '/dashboard' : '/books';
  }

  getCurrentUserNom(): string {
    const payload = this.decodePayload();
    return payload?.nom || payload?.sub || '';
  }

  // P3.3 : les variables étaient inversées (nom ← prenom). Le rendu restait
  // correct par accident, mais toute évolution du format cassait l'ordre.
  getNomComplet(): string {
    const payload = this.decodePayload();
    if (!payload) return '';
    const prenom = payload?.prenom || '';
    const nom = payload?.nom || '';
    const complet = `${prenom} ${nom}`.trim();
    return complet || payload?.sub || '';
  }
}
