import { Component, inject, signal, computed, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import {
  LucideCreditCard, LucideAlertTriangle, LucideCheckCircle2,
  LucideX, LucideInfo
} from '@lucide/angular';
import { AmendeService } from './services/amende.service';
import { AuthService } from '../../../core/services/auth.service';
import { PaginationComponent } from '../../../shared/components/pagination/pagination.component';
import { ConfirmationDialogComponent } from '../../../shared/confirmation-dialog/confirmation-dialog.component';
import { Amende, StatutAmende } from '../../../core/models/entities.model';
import { TAILLE_PAGE_DEFAUT } from '../../../core/models/page.model';

@Component({
  selector: 'app-fines-list',
  standalone: true,
  imports: [
    ConfirmationDialogComponent,
    PaginationComponent,
    CommonModule, FormsModule,
    LucideCreditCard, LucideAlertTriangle,
    LucideCheckCircle2, LucideX, LucideInfo
  ],
  templateUrl: './fines-list.page.html',
  styleUrl: './fines-list.page.scss'
})
export class FinesListPage implements OnInit {

  private amendeService = inject(AmendeService);
  private authService   = inject(AuthService);

  estBibliothecaire = this.authService.isBibliothecaire();
  utilisateurId     = this.authService.getCurrentUserId();

  // ── Amendes ───────────────────────────────────────
  amendes     = signal<Amende[]>([]);
  loadingAmendes = signal(true);
  erreur      = signal('');
  filtreActif = signal<string>('tous');

  // ── Pagination (P2.3) ─────────────────────────────
  page          = signal(0);
  taillePage    = signal(TAILLE_PAGE_DEFAUT);
  totalElements = signal(0);
  totalPages    = signal(0);

  amendesFiltrees = computed(() => {
    const filtre = this.filtreActif();
    if (filtre === 'tous') return this.amendes();
    return this.amendes().filter(a => a.statut.toLowerCase() === filtre);
  });

  nbEnAttente = computed(() => this.amendes().filter(a => a.statut === 'EN_ATTENTE').length);
  nbPayees    = computed(() => this.amendes().filter(a => a.statut === 'PAYEE').length);
  totalDu     = computed(() =>
    this.amendes()
      .filter(a => a.statut === 'EN_ATTENTE')
      .reduce((sum, a) => sum + a.montant, 0)
  );

  // ── Modal paiement ────────────────────────────────
  modalPaiementOuvert = signal(false);
  amendeSelectionnee  = signal<Amende | null>(null);
  methodePaiement     = signal<string>('ESPECES');

  // ── Dialog confirmation annulation ────────────────
  amendeAAnnuler = signal<Amende | null>(null);
  paiementEnCours     = signal(false);

  ngOnInit(): void {
    this.chargerAmendes(0);
  }

  chargerAmendes(page: number = this.page()): void {
    this.loadingAmendes.set(true);
    const requete = this.estBibliothecaire
      ? this.amendeService.getAmendes(page, this.taillePage())
      : this.amendeService.getParUtilisateur(this.utilisateurId, page, this.taillePage());

    requete.subscribe({
      next: (reponse) => {
        this.amendes.set(reponse.content);
        this.page.set(reponse.number);
        this.totalElements.set(reponse.totalElements);
        this.totalPages.set(reponse.totalPages);
        this.loadingAmendes.set(false);
      },
      error: () => { this.erreur.set('Impossible de charger les amendes.'); this.loadingAmendes.set(false); }
    });
  }

  // ── Pagination ────────────────────────────────────
  onPageChange(page: number): void { this.chargerAmendes(page); }

  onSizeChange(taille: number): void {
    this.taillePage.set(taille);
    this.chargerAmendes(0);
  }

  // Ouvre le modal pour payer une amende
  ouvrirModalPaiement(amende: Amende): void {
    this.amendeSelectionnee.set(amende);
    this.methodePaiement.set('ESPECES');
    this.modalPaiementOuvert.set(true);
  }

  fermerModal(): void { this.modalPaiementOuvert.set(false); }

  payerAmende(): void {
    const amende = this.amendeSelectionnee();
    if (!amende) return;

    this.paiementEnCours.set(true);
    this.amendeService.payerAmende(amende.id!, this.methodePaiement()).subscribe({
      next: () => {
        // Met à jour le statut de l'amende localement
        this.amendes.update(list =>
          list.map(a => a.id === amende.id ? { ...a, statut: StatutAmende.PAYEE } : a)
        );
        this.paiementEnCours.set(false);
        this.fermerModal();
      },
      error: (err) => {
        this.erreur.set(err.error?.message || 'Erreur lors du paiement.');
        this.paiementEnCours.set(false);
      }
    });
  }

  annulerAmende(amende: Amende): void {
    this.amendeAAnnuler.set(amende);
  }

  onConfirmationAnnulation(confirme: boolean): void {
    const amende = this.amendeAAnnuler();
    this.amendeAAnnuler.set(null);
    if (!confirme || !amende) return;

    this.amendeService.annulerAmende(amende.id!).subscribe({
      next: (updated) => {
        this.amendes.update(list =>
          list.map(a => a.id === updated.id ? updated : a)
        );
      },
      error: (err) => this.erreur.set(err.error?.message || 'Erreur.')
    });
  }

  // Récupère le titre du livre depuis l'emprunt
  titreLivre(amende: Amende): string {
    return amende.emprunt?.exemplaire?.livre?.titre || 'Livre inconnu';
  }

  nomUtilisateur(amende: Amende): string {
    const u = amende.emprunt?.utilisateur;
    return u ? `${u.prenom} ${u.nom}` : '—';
  }

  badgeClass(statut: string): string {
    switch (statut) {
      case 'EN_ATTENTE': return 'badge-danger';
      case 'PAYEE':      return 'badge-success';
      case 'ANNULEE':    return 'badge-system';
      default:           return 'badge-system';
    }
  }

  libelleStatut(statut: string): string {
    switch (statut) {
      case 'EN_ATTENTE': return 'Impayée';
      case 'PAYEE':      return 'Payée';
      case 'ANNULEE':    return 'Annulée';
      default:           return statut;
    }
  }
}