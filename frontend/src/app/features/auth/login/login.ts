import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { CommonModule } from '@angular/common';
import { AuthService } from '../../../core/services/auth.service';
import { LoginRequest } from '../../../core/models/auth.model';
import { LucideLibrary, LucideEye } from '@lucide/angular';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [FormsModule, CommonModule, LucideLibrary, LucideEye],
  templateUrl: './login.html',
  styleUrl: './login.scss'
})
export class LoginComponent {
  private authService = inject(AuthService);
  private router = inject(Router);

  credentials: LoginRequest = {
    identifiant: '',
    motDePasse: ''
  };

  erreur      = signal('');
  chargement  = signal(false);
  motDePasseVisible = false; // toggle afficher/masquer mot de passe

  /** Pré-remplit un compte de démonstration (profil backend `demo`). */
  remplirCompte(identifiant: 'demo' | 'admin'): void {
    this.credentials = { identifiant, motDePasse: 'demo' };
    this.erreur.set('');
  }

  onLogin(): void {
    if (!this.credentials.identifiant || !this.credentials.motDePasse) {
      this.erreur.set('Veuillez remplir tous les champs.');
      return;
    }

    this.erreur.set('');
    this.chargement.set(true);

    this.authService.login(this.credentials).subscribe({
      next: () => {
        // P3.4 / P3.5 : redirect selon rôle — bibliothécaire → dashboard,
        // utilisateur → books. La règle vit dans AuthService (source unique).
        this.router.navigateByUrl(this.authService.getRouteAccueil());
      },
      error: (err) => {
        this.chargement.set(false);
        this.erreur.set(err.error?.message || 'Identifiant ou mot de passe incorrect.');
      }
    });
  }
}