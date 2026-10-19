import { Component, inject, signal, computed, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import {
  LucideBookmark, LucideClock, LucideCheckCircle2,
  LucideAlertTriangle, LucideCalendar, LucideUndo2,
  LucidePlus, LucideX, LucideRefreshCw
} from '@lucide/angular';
import { EmpruntService } from './services/emprunt.service';
import { LivreService } from '../../books/books-list/service/livre.service';
import { UtilisateurService } from '../../users/pages/services/utilisateur.service';
import { Livre, Exemplaire, Utilisateur, EmpruntResponse } from '../../../core/models/entities.model';
import { TAILLE_LISTE_COMPLETE, TAILLE_PAGE_DEFAUT } from '../../../core/models/page.model';
import { environment } from '../../../../environments/environment';
import { HttpClient } from '@angular/common/http';
import { PaginationComponent } from '../../../shared/components/pagination/pagination.component';
import { ConfirmationDialogComponent } from '../../../shared/confirmation-dialog/confirmation-dialog.component';

@Component({
  selector: 'app-manage-loans',
  standalone: true,
  imports: [
    ConfirmationDialogComponent,
    PaginationComponent,
    CommonModule, FormsModule,
    LucideBookmark, LucideClock, LucideCheckCircle2,
    LucideAlertTriangle, LucideCalendar, LucideUndo2,
LucidePlus, LucideX, LucideRefreshCw
  ],
  templateUrl: './manage-loans.page.html',
  styleUrl: './manage-loans.page.scss'
})
export class ManageLoansPage implements OnInit {

  private empruntService = inject(EmpruntService);
  private livreService   = inject(LivreService);
  private utilisateurService = inject(UtilisateurService);
  private http           = inject(HttpClient);

  // ── État principal ────────────────────────────────
  emprunts  = signal<EmpruntResponse[]>([]);
  loading   = signal(true);
  erreur    = signal('');

  // ── Pagination (P2.3) ─────────────────────────────
  page          = signal(0);
  taillePage    = signal(TAILLE_PAGE_DEFAUT);
  totalElements = signal(0);
  totalPages    = signal(0);

  // ── Filtre onglets ────────────────────────────────
  // NB : les onglets filtrent la page COURANTE (le backend n'expose pas
  // encore de filtre par statut ; les compteurs sont donc ceux de la page).
  filtreActif = signal<string>('tous');

  empruntsFiltres = computed(() => {
    const filtre = this.filtreActif();
    if (filtre === 'tous') return this.emprunts();
    if (filtre === 'en_retard') return this.emprunts().filter(e => e.statut === 'EN_RETARD');
    if (filtre === 'en_cours')  return this.emprunts().filter(e => e.statut === 'EN_COURS');
    if (filtre === 'retourne')  return this.emprunts().filter(e => e.statut === 'RETOURNE');
    return this.emprunts();
  });

  nbEnCours  = computed(() => this.emprunts().filter(e => e.statut === 'EN_COURS').length);
  nbEnRetard = computed(() => this.emprunts().filter(e => e.statut === 'EN_RETARD').length);
  nbRetournes = computed(() => this.emprunts().filter(e => e.statut === 'RETOURNE').length);

  // ── Modal création emprunt ────────────────────────
  modalOuvert   = signal(false);
  sauvegarde    = signal(false);
  retourEnCours = signal<number | null>(null);

  // ── Dialog de confirmation retour ─────────────────
  empruntARetourner = signal<EmpruntResponse | null>(null);

  // Données pour le formulaire
  livres       = signal<Livre[]>([]);
  exemplaires  = signal<Exemplaire[]>([]);
  utilisateurs = signal<Utilisateur[]>([]);

  // Valeurs sélectionnées dans le formulaire
  livreSelectionne      = signal<number | null>(null);
  exemplaireSelectionne = signal<number | null>(null);
  utilisateurSelectionne = signal<number | null>(null);

  ngOnInit(): void {
    this.charger(0);
    this.chargerUtilisateurs();
    this.chargerLivres();
  }

  charger(page: number = this.page()): void {
    this.loading.set(true);
    this.empruntService.getTous(page, this.taillePage()).subscribe({
      next: (reponse) => {
        this.emprunts.set(reponse.content);
        this.page.set(reponse.number);
        this.totalElements.set(reponse.totalElements);
        this.totalPages.set(reponse.totalPages);
        this.loading.set(false);
      },
      error: () => { this.erreur.set('Impossible de charger les emprunts.'); this.loading.set(false); }
    });
  }

  // ── Pagination ────────────────────────────────────
  onPageChange(page: number): void { this.charger(page); }

  onSizeChange(taille: number): void {
    this.taillePage.set(taille);
    this.charger(0);
  }

  chargerUtilisateurs(): void {
    // Liste déroulante : on charge « tout » (borné) plutôt que la page courante
    this.utilisateurService.getUtilisateurs(0, TAILLE_LISTE_COMPLETE).subscribe({
      next: (reponse) => this.utilisateurs.set(reponse.content),
      error: () => this.erreur.set('Impossible de charger les utilisateurs.')
    });
  }

  chargerLivres(): void {
    this.livreService.getTousLesLivres(0, TAILLE_LISTE_COMPLETE).subscribe({
      next: (reponse) => this.livres.set(reponse.content),
      error: () => this.erreur.set('Impossible de charger les livres.')
    });
  }

  // Quand un livre est sélectionné → charge ses exemplaires disponibles
  onLivreChange(valeur: string | number | null): void {
    const livreId = typeof valeur === 'number'
      ? valeur
      : parseInt(valeur ?? '', 10);
    const id = Number.isFinite(livreId) && livreId > 0 ? livreId : null;
    this.livreSelectionne.set(id);
    this.exemplaireSelectionne.set(null);
    this.exemplaires.set([]);

    if (id === null) return;

    this.http.get<Exemplaire[]>(
      `${environment.apiUrl}/exemplaires/livre/${id}/disponibles`
    ).subscribe({
      next: (data) => this.exemplaires.set(data),
      error: () => this.exemplaires.set([])
    });
  }

  ouvrirModal(): void {
    this.livreSelectionne.set(null);
    this.exemplaireSelectionne.set(null);
    this.utilisateurSelectionne.set(null);
    this.exemplaires.set([]);
    this.modalOuvert.set(true);
  }

  fermerModal(): void { this.modalOuvert.set(false); }

  creerEmprunt(): void {
    const utilisateurId = this.utilisateurSelectionne();
    const exemplaireId  = this.exemplaireSelectionne();

    if (!utilisateurId || !exemplaireId) return;

    this.sauvegarde.set(true);
    this.empruntService.creer({ utilisateurId, exemplaireId }).subscribe({
      next: () => {
        // Recharge la page courante : le nouvel emprunt peut changer de page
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

  retourner(emprunt: EmpruntResponse): void {
    this.empruntARetourner.set(emprunt);
  }

  onConfirmationRetour(confirme: boolean): void {
    const emprunt = this.empruntARetourner();
    this.empruntARetourner.set(null);
    if (!confirme || !emprunt) return;

    this.retourEnCours.set(emprunt.id);
    this.empruntService.enregistrerRetour(emprunt.id).subscribe({
      next: (updated) => {
        this.emprunts.update(list => list.map(e => e.id === updated.id ? updated : e));
        this.retourEnCours.set(null);
      },
      error: () => this.retourEnCours.set(null)
    });
  }

  mettreAJourRetards(): void {
    this.empruntService.mettreAJourRetards().subscribe({
      next: () => this.charger(),
      error: () => this.erreur.set('Impossible de mettre à jour les retards.')
    });
  }

  joursRestants(dateRetourPrevue: string): number {
    const today = new Date();
    const retour = new Date(dateRetourPrevue);
    return Math.ceil((retour.getTime() - today.getTime()) / (1000 * 60 * 60 * 24));
  }

  badgeClass(statut: string): string {
    switch (statut) {
      case 'EN_COURS':  return 'badge-warning';
      case 'EN_RETARD': return 'badge-danger';
      case 'RETOURNE':  return 'badge-success';
      default:          return 'badge-system';
    }
  }

  libelleStatut(statut: string): string {
    switch (statut) {
      case 'EN_COURS':  return 'En cours';
      case 'EN_RETARD': return 'En retard';
      case 'RETOURNE':  return 'Retourné';
      default:          return statut;
    }
  }
}