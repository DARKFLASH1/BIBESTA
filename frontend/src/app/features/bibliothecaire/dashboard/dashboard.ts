import { Component, inject, signal, computed, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { CommonModule } from '@angular/common';
import { AuthService } from '../../../core/services/auth.service';
import { DashboardService, DashboardStats, ActiviteRecente, EmpruntRetard, StatistiqueMensuelle, LivrePopulaire } from './services/dashboard.service';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.scss'
})
export class DashboardPage implements OnInit {
  private dashboardService = inject(DashboardService);
  private authService = inject(AuthService);
  private router = inject(Router);

  // Infos utilisateur
  nomComplet = this.authService.getNomComplet();
  role = this.authService.getRole() ?? 'Bibliothécaire';

  // États de chargement
  loading = signal(true);
  erreur = signal<string | null>(null);

  // Données
  stats = signal<DashboardStats | null>(null);
  activiteRecente = signal<ActiviteRecente[]>([]);
  empruntsRetard = signal<EmpruntRetard[]>([]);
  statsMensuelles = signal<StatistiqueMensuelle[]>([]);
  livresPopulaires = signal<LivrePopulaire[]>([]);

  // Computed pour les statistiques dérivées
  tauxDisponibilite = computed(() => {
    const s = this.stats();
    // `livresDisponibles` contient le nombre d'exemplaires disponibles :
    // on le rapporte au nombre total d'exemplaires (et non au nombre de titres).
    if (!s || !s.totalExemplaires) return 0;
    return Math.round((s.livresDisponibles / s.totalExemplaires) * 100);
  });

  ngOnInit(): void {
    this.chargerDonnees();
  }

  chargerDonnees(): void {
    // Un seul appel /statistiques/dashboard alimente stats, graphiques et top.
    this.loading.set(true);
    this.erreur.set(null);

    this.dashboardService.getStats().subscribe({
      next: (data) => this.stats.set(data),
      error: () => this.erreur.set('Impossible de charger les statistiques.'),
      complete: () => this.loading.set(false)
    });

    this.dashboardService.getStatistiquesMensuelles().subscribe({
      next: (data) => this.statsMensuelles.set(data),
      error: () => this.erreur.set('Impossible de charger les statistiques mensuelles.')
    });

    this.dashboardService.getLivresPopulaires().subscribe({
      next: (data) => this.livresPopulaires.set(data),
      error: () => this.erreur.set('Impossible de charger les livres populaires.')
    });

    this.dashboardService.getActiviteRecente().subscribe({
      next: (data) => this.activiteRecente.set(data),
      error: () => this.activiteRecente.set([])
    });

    this.dashboardService.getEmpruntsEnRetard().subscribe({
      next: (data) => this.empruntsRetard.set(data),
      error: () => this.empruntsRetard.set([])
    });
  }

  logout(): void {
    this.authService.logout();
  }

  naviguer(route: string): void {
    this.router.navigate([route]);
  }

  formaterDate(date: string): string {
    const d = new Date(date);
    const maintenant = new Date();
    const diffMs = maintenant.getTime() - d.getTime();
    const diffHeures = Math.floor(diffMs / (1000 * 60 * 60));

    if (diffHeures < 1) return "Il y a moins d'une heure";
    if (diffHeures < 24) return `Il y a ${diffHeures}h`;
    const diffJours = Math.floor(diffHeures / 24);
    return `Il y a ${diffJours}j`;
  }

  getIconeActivite(type: string): string {
    switch (type) {
      case 'EMPRUNT': return '📖';
      case 'RETOUR': return '✅';
      case 'RESERVATION': return '🔖';
      case 'INSCRIPTION': return '👤';
      default: return '🔔';
    }
  }

  getCouleurActivite(type: string): string {
    switch (type) {
      case 'EMPRUNT': return 'warning';
      case 'RETOUR': return 'success';
      case 'RESERVATION': return 'system';
      case 'INSCRIPTION': return 'success';
      default: return 'system';
    }
  }

  calculerMaxEmprunts(): number {
    const max = Math.max(...this.statsMensuelles().map(s => s.emprunts));
    return max || 1;
  }

  calculerMaxLivresPopulaires(): number {
    const max = Math.max(...this.livresPopulaires().map(l => l.nombreEmprunts));
    return max || 1;
  }
}