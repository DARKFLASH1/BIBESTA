import { Component, inject, signal, computed, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import {
  LucideBadgeCheck, LucidePlus, LucideX,
  LucideCheckCircle2, LucideClock, LucideAlertTriangle
} from '@lucide/angular';
import { AbonnementService, type AbonnementPayload } from './services/abonnement.service';
import { UtilisateurService } from '../../users/pages/services/utilisateur.service';
import { AuthService } from '../../../core/services/auth.service';
import { PaginationComponent } from '../../../shared/components/pagination/pagination.component';
import { ConfirmationDialogComponent } from '../../../shared/confirmation-dialog/confirmation-dialog.component';
import { Abonnement, Utilisateur } from '../../../core/models/entities.model';
import { TAILLE_LISTE_COMPLETE, TAILLE_PAGE_DEFAUT } from '../../../core/models/page.model';

interface AbonnementForm extends AbonnementPayload {}

@Component({
  selector: 'app-subscriptions-list',
  standalone: true,
  imports: [
    ConfirmationDialogComponent,
    PaginationComponent,
    CommonModule, FormsModule,
    LucideBadgeCheck, LucidePlus, LucideX,
    LucideCheckCircle2, LucideClock, LucideAlertTriangle
  ],
  templateUrl: './subscriptions-list.page.html',
  styleUrl: './subscriptions-list.page.scss'
})
export class SubscriptionsListPage implements OnInit {

  private abonnementService  = inject(AbonnementService);
  private utilisateurService = inject(UtilisateurService);
  private authService        = inject(AuthService);

  estBibliothecaire = this.authService.isBibliothecaire();
  utilisateurId     = this.authService.getCurrentUserId();

  abonnements  = signal<Abonnement[]>([]);
  loading      = signal(true);
  erreur       = signal('');
  filtreActif  = signal<string>('tous');
  abonnementASupprimer = signal<Abonnement | null>(null);

  // ── Pagination (P2.3) ─────────────────────────────
  page          = signal(0);
  taillePage    = signal(TAILLE_PAGE_DEFAUT);
  totalElements = signal(0);
  totalPages    = signal(0);

  abonnementsFiltres = computed(() => {
    const filtre = this.filtreActif();
    if (filtre === 'tous') return this.abonnements();
    return this.abonnements().filter(
      a => a.statutPaiement.toLowerCase() === filtre
    );
  });

  nbPayes    = computed(() => this.abonnements().filter(a => a.statutPaiement === 'PAYE').length);
  nbAttente  = computed(() => this.abonnements().filter(a => a.statutPaiement === 'EN_ATTENTE').length);
  nbExpires  = computed(() => this.abonnements().filter(a => a.statutPaiement === 'EXPIRE').length);

  // Modal
  modalOuvert           = signal(false);
  sauvegarde            = signal(false);
  utilisateurs          = signal<Utilisateur[]>([]);
  utilisateurSelectionne = signal<number | null>(null);

  form: AbonnementForm = {
    type: 'MENSUEL',
    dateDebut: new Date().toISOString().split('T')[0],
    dateFin: '',
    montant: 5000,
    statutPaiement: 'EN_ATTENTE'
  };

  ngOnInit(): void {
    this.charger(0);
    if (this.estBibliothecaire) this.chargerUtilisateurs();
  }

  charger(page: number = this.page()): void {
    this.loading.set(true);
    const requete = this.estBibliothecaire
      ? this.abonnementService.getAbonnements(page, this.taillePage())
      : this.abonnementService.getParUtilisateur(this.utilisateurId, page, this.taillePage());

    requete.subscribe({
      next: (reponse) => {
        this.abonnements.set(reponse.content);
        this.page.set(reponse.number);
        this.totalElements.set(reponse.totalElements);
        this.totalPages.set(reponse.totalPages);
        this.loading.set(false);
      },
      error: () => { this.erreur.set('Impossible de charger les abonnements.'); this.loading.set(false); }
    });
  }

  // ── Pagination ────────────────────────────────────
  onPageChange(page: number): void { this.charger(page); }

  onSizeChange(taille: number): void {
    this.taillePage.set(taille);
    this.charger(0);
  }

  chargerUtilisateurs(): void {
    this.utilisateurService.getUtilisateurs(0, TAILLE_LISTE_COMPLETE).subscribe({
      next: (reponse) => this.utilisateurs.set(reponse.content)
    });
  }

  // Calcule automatiquement la date de fin selon le type
  onTypeChange(): void {
    const debut = new Date(this.form.dateDebut);
    if (this.form.type === 'MENSUEL') {
      debut.setMonth(debut.getMonth() + 1);
    } else if (this.form.type === 'ANNUEL') {
      debut.setFullYear(debut.getFullYear() + 1);
    } else if (this.form.type === 'TRIMESTRIEL') {
      debut.setMonth(debut.getMonth() + 3);
      this.form.montant = 12000;
    }
    if (this.form.type === 'MENSUEL') this.form.montant = 5000;
    if (this.form.type === 'ANNUEL')  this.form.montant = 15000;
    this.form.dateFin = debut.toISOString().split('T')[0];
  }

  ouvrirModal(): void {
    this.utilisateurSelectionne.set(
      this.estBibliothecaire ? null : this.utilisateurId
    );
    this.form = {
      type: 'MENSUEL',
      dateDebut: new Date().toISOString().split('T')[0],
      dateFin: '',
      montant: 5000,
      statutPaiement: 'EN_ATTENTE'
    };
    this.onTypeChange();
    this.modalOuvert.set(true);
  }

  fermerModal(): void { this.modalOuvert.set(false); }

  sauvegarder(): void {
    const uid = this.utilisateurSelectionne();
    if (!uid) return;

    this.sauvegarde.set(true);
    this.abonnementService.creer(uid, this.form).subscribe({
      next: () => {
        this.sauvegarde.set(false);
        this.fermerModal();
        this.charger(this.page());
      },
      error: (err) => {
        this.erreur.set(err.error?.message || 'Erreur lors de la création.');
        this.sauvegarde.set(false);
      }
    });
  }

  payerAbonnement(abonnement: Abonnement): void {
    this.abonnementService.changerStatut(abonnement.id!, 'PAYE').subscribe({
      next: (updated) => {
        this.abonnements.update(list =>
          list.map(a => a.id === updated.id ? updated : a)
        );
      },
      error: (err) => this.erreur.set(err.error?.message || 'Erreur.')
    });
  }

  supprimer(abonnement: Abonnement): void {
    this.abonnementASupprimer.set(abonnement);
  }

  onConfirmationSupprimer(confirme: boolean): void {
    const abonnement = this.abonnementASupprimer();
    this.abonnementASupprimer.set(null);
    if (!confirme || !abonnement) return;
    this.abonnementService.supprimer(abonnement.id!).subscribe({
      next: () => {
        this.totalElements.update(n => Math.max(0, n - 1));
        if (this.abonnements().length === 1 && this.page() > 0) {
          this.charger(this.page() - 1);
        } else {
          this.abonnements.update(list => list.filter(a => a.id !== abonnement.id));
        }
      },
      error: (err) => this.erreur.set(err.error?.message || 'Erreur.')
    });
  }

  // Vérifie si l'abonnement est actif (date de fin dans le futur)
  estActif(abonnement: Abonnement): boolean {
    return new Date(abonnement.dateFin) > new Date()
      && abonnement.statutPaiement === 'PAYE';
  }

  joursRestants(dateFin: string): number {
    return Math.ceil(
      (new Date(dateFin).getTime() - new Date().getTime()) / (1000 * 60 * 60 * 24)
    );
  }

  badgeClass(statut: string): string {
    switch (statut) {
      case 'PAYE':       return 'badge-success';
      case 'EN_ATTENTE': return 'badge-warning';
      case 'EXPIRE':     return 'badge-danger';
      default:           return 'badge-system';
    }
  }

  libelleStatut(statut: string): string {
    switch (statut) {
      case 'PAYE':       return 'Payé';
      case 'EN_ATTENTE': return 'En attente';
      case 'EXPIRE':     return 'Expiré';
      default:           return statut;
    }
  }
}