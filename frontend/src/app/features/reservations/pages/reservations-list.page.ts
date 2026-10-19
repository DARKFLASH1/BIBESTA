import { Component, inject, signal, computed, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import {
  LucideCalendarClock, LucideClock, LucideCheckCircle2,
  LucideX, LucidePlus, LucideBell
} from '@lucide/angular';
import { ReservationService, type Reservation } from './services/reservation.service';
import { AuthService } from '../../../core/services/auth.service';
import { LivreService } from '../../books/books-list/service/livre.service';
import { UtilisateurService } from '../../users/pages/services/utilisateur.service';
import { Livre, Utilisateur } from '../../../core/models/entities.model';
import { TAILLE_LISTE_COMPLETE, TAILLE_PAGE_DEFAUT } from '../../../core/models/page.model';
import { PaginationComponent } from '../../../shared/components/pagination/pagination.component';
import { ConfirmationDialogComponent } from '../../../shared/confirmation-dialog/confirmation-dialog.component';

@Component({
  selector: 'app-reservations-list',
  standalone: true,
  imports: [
    ConfirmationDialogComponent,
    PaginationComponent,
    CommonModule, FormsModule,
    LucideCalendarClock, LucideClock, LucideCheckCircle2,
LucideX, LucidePlus, LucideBell
  ],
  templateUrl: './reservations-list.page.html',
  styleUrl: './reservations-list.page.scss'
})
export class ReservationsListPage implements OnInit {

  private reservationService = inject(ReservationService);
  private authService        = inject(AuthService);
  private livreService       = inject(LivreService);
  private utilisateurService = inject(UtilisateurService);

  reservations  = signal<Reservation[]>([]);
  loading       = signal(true);
  erreur        = signal('');
  filtreActif   = signal<string>('tous');
  confirmationEnCours = signal<number | null>(null);
  reservationAAnnuler   = signal<Reservation | null>(null);
  reservationAConfirmer = signal<Reservation | null>(null);

  // ── Pagination (P2.3) ─────────────────────────────
  page          = signal(0);
  taillePage    = signal(TAILLE_PAGE_DEFAUT);
  totalElements = signal(0);
  totalPages    = signal(0);

  // Modal
  modalOuvert  = signal(false);
  sauvegarde   = signal(false);
  livres       = signal<Livre[]>([]);
  utilisateurs = signal<Utilisateur[]>([]);
  livreSelectionne      = signal<number | null>(null);
  utilisateurSelectionne = signal<number | null>(null);

  estBibliothecaire = this.authService.isBibliothecaire();
  utilisateurId     = this.authService.getCurrentUserId();

  // Filtres
  reservationsFiltrees = computed(() => {
    const filtre = this.filtreActif();
    if (filtre === 'tous') return this.reservations();
    return this.reservations().filter(
      r => r.statut.toLowerCase() === filtre
    );
  });

  nbEnAttente  = computed(() =>
    this.reservations().filter(r => r.statut === 'EN_ATTENTE').length);
  nbConfirmee = computed(() =>
    this.reservations().filter(r => r.statut === 'CONFIRMEE').length);
  nbAnnulee    = computed(() =>
    this.reservations().filter(r => r.statut === 'ANNULEE').length);

  ngOnInit(): void {
    this.charger(0);
    if (this.estBibliothecaire) {
      this.chargerUtilisateurs();
    }
    this.chargerLivres();
  }

  charger(page: number = this.page()): void {
    this.loading.set(true);
    const obs = this.estBibliothecaire
      ? this.reservationService.getTous(page, this.taillePage())
      : this.reservationService.getParUtilisateur(this.utilisateurId, page, this.taillePage());

    obs.subscribe({
      next: (reponse) => {
        this.reservations.set(reponse.content);
        this.page.set(reponse.number);
        this.totalElements.set(reponse.totalElements);
        this.totalPages.set(reponse.totalPages);
        this.loading.set(false);
      },
      error: () => { this.erreur.set('Impossible de charger les réservations.'); this.loading.set(false); }
    });
  }

  // ── Pagination ────────────────────────────────────
  onPageChange(page: number): void { this.charger(page); }

  onSizeChange(taille: number): void {
    this.taillePage.set(taille);
    this.charger(0);
  }

  chargerLivres(): void {
    // Liste déroulante : chargement « complet » borné
    this.livreService.getTousLesLivres(0, TAILLE_LISTE_COMPLETE).subscribe({
      next: (reponse) => this.livres.set(reponse.content),
      error: () => this.erreur.set('Impossible de charger les livres.')
    });
  }

  chargerUtilisateurs(): void {
    this.utilisateurService.getUtilisateurs(0, TAILLE_LISTE_COMPLETE).subscribe({
      next: (reponse) => this.utilisateurs.set(reponse.content),
      error: () => this.erreur.set('Impossible de charger les utilisateurs.')
    });
  }

  ouvrirModal(): void {
    this.livreSelectionne.set(null);
    this.utilisateurSelectionne.set(
      this.estBibliothecaire ? null : this.utilisateurId
    );
    this.modalOuvert.set(true);
  }

  fermerModal(): void { this.modalOuvert.set(false); }

  creerReservation(): void {
    const utilisateurId = this.utilisateurSelectionne();
    const livreId       = this.livreSelectionne();
    if (!utilisateurId || !livreId) return;

    this.sauvegarde.set(true);
    this.reservationService.creer(utilisateurId, livreId).subscribe({
      next: () => {
        this.sauvegarde.set(false);
        this.fermerModal();
        this.charger(this.page());
      },
      error: (err) => {
        this.erreur.set(err.error?.message || 'Erreur lors de la réservation.');
        this.sauvegarde.set(false);
      }
    });
  }

  annuler(reservation: Reservation): void {
    this.reservationAAnnuler.set(reservation);
  }

  onConfirmationAnnuler(confirme: boolean): void {
    const r = this.reservationAAnnuler();
    this.reservationAAnnuler.set(null);
    if (!confirme || !r) return;
    this.reservationService.annuler(r.id).subscribe({
      next: (updated) => this.reservations.update(list => list.map(x => x.id === updated.id ? updated : x)),
      error: (err) => this.erreur.set(err.error?.message || 'Erreur lors de l\'annulation.')
    });
  }

  confirmerDisponibilite(reservation: Reservation): void {
    this.reservationAConfirmer.set(reservation);
  }

  onConfirmationDisponibilite(confirme: boolean): void {
    const r = this.reservationAConfirmer();
    this.reservationAConfirmer.set(null);
    if (!confirme || !r) return;
    this.confirmationEnCours.set(r.livre.id);
    this.reservationService.confirmer(r.livre.id).subscribe({
      next: () => { this.confirmationEnCours.set(null); this.charger(); },
      error: (err) => {
        this.erreur.set(err.error?.message || 'Erreur lors de la confirmation.');
        this.confirmationEnCours.set(null);
      }
    });
  }

  badgeClass(statut: string): string {
    switch (statut) {
      case 'EN_ATTENTE':  return 'badge-warning';
      case 'CONFIRMEE':   return 'badge-success';
      case 'ANNULEE':     return 'badge-system';
      default:            return 'badge-system';
    }
  }

  libelleStatut(statut: string): string {
    switch (statut) {
      case 'EN_ATTENTE':  return 'En attente';
      case 'CONFIRMEE':   return 'Disponible';
      case 'ANNULEE':     return 'Annulée';
      default:            return statut;
    }
  }
}