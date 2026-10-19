import { Component, inject, signal, computed, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import {
  LucideBell, LucideCheckCircle2, LucideX,
  LucideInfo, LucideAlertTriangle, LucideClock
} from '@lucide/angular';
import { NotificationService } from './services/notification.service';
import { AuthService } from '../../../core/services/auth.service';
import { PaginationComponent } from '../../../shared/components/pagination/pagination.component';
import { Notification, TypeNotification } from '../../../core/models/entities.model';
import { TAILLE_PAGE_DEFAUT } from '../../../core/models/page.model';

@Component({
  selector: 'app-notifications-list',
  standalone: true,
  imports: [
    CommonModule,
    PaginationComponent,
    LucideBell, LucideCheckCircle2, LucideX,
    LucideInfo, LucideAlertTriangle, LucideClock
  ],
  templateUrl: './notifications-list.page.html',
  styleUrl: './notifications-list.page.scss'
})
export class NotificationsListPage implements OnInit {

  private notificationService = inject(NotificationService);
  private authService         = inject(AuthService);

  utilisateurId     = this.authService.getCurrentUserId();
  estBibliothecaire = this.authService.isBibliothecaire();
  notifications     = signal<Notification[]>([]);
  loading           = signal(true);
  erreur            = signal('');
  filtreActif       = signal<string>('tous');

  // ── Pagination (P2.3) ─────────────────────────────
  page          = signal(0);
  taillePage    = signal(TAILLE_PAGE_DEFAUT);
  totalElements = signal(0);
  totalPages    = signal(0);

  // Comptage global des non lues (endpoint /count), indépendant de la page
  nbNonLues = signal(0);

  notificationsFiltrees = computed(() => {
    const filtre = this.filtreActif();
    if (filtre === 'tous')     return this.notifications();
    if (filtre === 'non_lues') return this.notifications().filter(n => n.statut === 'NON_LU');
    if (filtre === 'lues')     return this.notifications().filter(n => n.statut === 'LU');
    return this.notifications();
  });

  nbNonLuesPage = computed(() =>
    this.notifications().filter(n => n.statut === 'NON_LU').length
  );

  ngOnInit(): void {
    this.charger(0);
    this.rafraichirCompteur();
  }

  charger(page: number = this.page()): void {
    this.loading.set(true);
    this.notificationService
      .getParUtilisateur(this.utilisateurId, page, this.taillePage())
      .subscribe({
        next: (reponse) => {
          this.notifications.set(reponse.content);
          this.page.set(reponse.number);
          this.totalElements.set(reponse.totalElements);
          this.totalPages.set(reponse.totalPages);
          this.loading.set(false);
        },
        error: () => { this.erreur.set('Impossible de charger les notifications.'); this.loading.set(false); }
      });
  }

  // Compteur global (badge) — ne dépend pas de la page affichée
  private rafraichirCompteur(): void {
    this.notificationService.compterNonLues(this.utilisateurId).subscribe({
      next: (total) => this.nbNonLues.set(total),
      error: () => this.nbNonLues.set(this.nbNonLuesPage())
    });
  }

  // ── Pagination ────────────────────────────────────
  onPageChange(page: number): void { this.charger(page); }

  onSizeChange(taille: number): void {
    this.taillePage.set(taille);
    this.charger(0);
  }

  marquerLue(notification: Notification): void {
    if (notification.statut === 'LU') return;

    this.notificationService.marquerLue(notification.id!).subscribe({
      next: (updated) => {
        this.notifications.update(list =>
          list.map(n => n.id === updated.id ? updated : n)
        );
        this.nbNonLues.update(n => Math.max(0, n - 1));
      },
      error: () => this.erreur.set('Impossible de marquer la notification comme lue.')
    });
  }

  marquerToutesLues(): void {
    this.notificationService.marquerToutesLues(this.utilisateurId).subscribe({
      next: () => {
        this.notifications.update(list =>
          list.map(n => ({ ...n, statut: 'LU' as const }))
        );
        this.nbNonLues.set(0);
      },
      error: () => this.erreur.set('Impossible de marquer les notifications comme lues.')
    });
  }

  supprimer(notification: Notification): void {
    const etaitNonLue = notification.statut === 'NON_LU';
    this.notificationService.supprimer(notification.id!).subscribe({
      next: () => {
        this.totalElements.update(n => Math.max(0, n - 1));
        if (etaitNonLue) this.nbNonLues.update(n => Math.max(0, n - 1));
        if (this.notifications().length === 1 && this.page() > 0) {
          this.charger(this.page() - 1);
        } else {
          this.notifications.update(list =>
            list.filter(n => n.id !== notification.id)
          );
        }
      },
      error: () => this.erreur.set('Impossible de supprimer la notification.')
    });
  }

  // Icône selon le type de notification (aligné sur l'enum Type du backend)
  iconeType(type: string): string {
    switch (type) {
      case 'AMENDE':               return 'alertTriangle';
      case 'RETARD':
      case 'RAPPEL_RETOUR':
      case 'RAPPEL_ABONNEMENT':
      case 'ABONNEMENT_EXPIRE':    return 'clock';
      case 'RETOUR':
      case 'PAIEMENT':
      case 'RESERVATION_DISPONIBLE': return 'checkCircle2';
      default:                     return 'info';
    }
  }

  // Classe CSS selon le type
  classeType(type: string): string {
    switch (type) {
      case 'AMENDE':               return 'type-danger';
      case 'RETARD':
      case 'RAPPEL_RETOUR':
      case 'RAPPEL_ABONNEMENT':
      case 'ABONNEMENT_EXPIRE':    return 'type-warning';
      case 'RETOUR':
      case 'PAIEMENT':
      case 'RESERVATION_DISPONIBLE': return 'type-success';
      default:                     return 'type-info';
    }
  }
}