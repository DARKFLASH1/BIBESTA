import { Component, inject, signal, computed, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import {
  LucideUsers, LucidePlus, LucideX,
  LucidePencil, LucideSearch, LucideUser
} from '@lucide/angular';
import { UtilisateurService } from './services/utilisateur.service';
import { PaginationComponent } from '../../../shared/components/pagination/pagination.component';
import { ConfirmationDialogComponent } from '../../../shared/confirmation-dialog/confirmation-dialog.component';
import { Utilisateur } from '../../../core/models/entities.model';
import { TAILLE_PAGE_DEFAUT } from '../../../core/models/page.model';

interface UtilisateurForm {
  nom: string;
  prenom: string;
  email: string;
  identifiant: string;
  motDePasse: string;
  contact: string;
  dateNaissance: string;
  sexe: string;
  role: string;
}

@Component({
  selector: 'app-users-list',
  standalone: true,
  imports: [
    ConfirmationDialogComponent,
    PaginationComponent,
    CommonModule, FormsModule,
    LucideUsers, LucidePlus, LucideX,
    LucidePencil, LucideSearch, LucideUser
  ],
  templateUrl: './users-list.page.html',
  styleUrl: './users-list.page.scss'
})
export class UsersListPage implements OnInit {

  private utilisateurService = inject(UtilisateurService);

  // ── État ──────────────────────────────────────────
  utilisateurs  = signal<Utilisateur[]>([]);
  loading       = signal(true);
  erreur        = signal('');
  recherche     = signal('');

  // ── Pagination (P2.3) ─────────────────────────────
  page          = signal(0);
  taillePage    = signal(TAILLE_PAGE_DEFAUT);
  totalElements = signal(0);
  totalPages    = signal(0);

  // ── Filtre par rôle ───────────────────────────────
  filtreRole = signal<string>('tous');

  utilisateursFiltres = computed(() => {
    let liste = this.utilisateurs();
    const r = this.recherche().toLowerCase();
    const role = this.filtreRole();

    if (r) {
      liste = liste.filter(u =>
        u.nom.toLowerCase().includes(r) ||
        u.prenom.toLowerCase().includes(r) ||
        u.email.toLowerCase().includes(r) ||
        u.identifiant.toLowerCase().includes(r)
      );
    }

    if (role !== 'tous') {
      liste = liste.filter(u => u.role === role);
    }

    return liste;
  });

  // Compteurs par rôle
  nbEtudiants   = computed(() => this.utilisateurs().filter(u => u.role === 'ETUDIANT').length);
  nbEnseignants = computed(() => this.utilisateurs().filter(u => u.role === 'ENSEIGNANT').length);
  nbPublic      = computed(() => this.utilisateurs().filter(u => u.role === 'PUBLIC').length);
  nbBiblios     = computed(() => this.utilisateurs().filter(u => u.role === 'BIBLIOTHECAIRE').length);

  // ── Modal ─────────────────────────────────────────
  modalOuvert  = signal(false);
  modeEdition  = signal(false);
  sauvegarde   = signal(false);
  utilisateurASupprimer = signal<Utilisateur | null>(null);
  userEnCours  = signal<number | null>(null); // id en cours de modif

  form: UtilisateurForm = {
    nom: '', prenom: '', email: '', identifiant: '',
    motDePasse: '', contact: '', dateNaissance: '', sexe: 'M', role: 'ETUDIANT'
  };

  motDePasseVisible = false;

  ngOnInit(): void { this.charger(0); }

  charger(page: number = this.page()): void {
    this.loading.set(true);
    this.utilisateurService.getUtilisateurs(page, this.taillePage()).subscribe({
      next: (reponse) => {
        this.utilisateurs.set(reponse.content);
        this.page.set(reponse.number);
        this.totalElements.set(reponse.totalElements);
        this.totalPages.set(reponse.totalPages);
        this.loading.set(false);
      },
      error: () => { this.erreur.set('Impossible de charger les utilisateurs.'); this.loading.set(false); }
    });
  }

  // ── Pagination ────────────────────────────────────
  onPageChange(page: number): void { this.charger(page); }

  onSizeChange(taille: number): void {
    this.taillePage.set(taille);
    this.charger(0);
  }

  ouvrirModalAjout(): void {
    this.modeEdition.set(false);
    this.userEnCours.set(null);
    this.form = {
      nom: '', prenom: '', email: '', identifiant: '',
      motDePasse: '', contact: '', dateNaissance: '', sexe: 'M', role: 'ETUDIANT'
    };
    this.modalOuvert.set(true);
  }

  ouvrirModalModif(u: Utilisateur): void {
    this.modeEdition.set(true);
    this.userEnCours.set(u.id ?? null);
    this.form = {
      nom: u.nom,
      prenom: u.prenom,
      email: u.email,
      identifiant: u.identifiant,
      motDePasse: '', // on ne pré-remplit jamais le mot de passe
      contact: u.contact || '',
      dateNaissance: u.dateNaissance,
      sexe: u.sexe,
      role: u.role
    };
    this.modalOuvert.set(true);
  }

  fermerModal(): void { this.modalOuvert.set(false); }

  sauvegarder(): void {
    if (!this.form.nom || !this.form.prenom || !this.form.email) return;

    this.sauvegarde.set(true);

    if (this.modeEdition() && this.userEnCours()) {
      // Modification
      this.utilisateurService.modifier(this.userEnCours()!, this.form).subscribe({
        next: (updated) => {
          this.utilisateurs.update(list =>
            list.map(u => u.id === updated.id ? updated : u)
          );
          this.sauvegarde.set(false);
          this.fermerModal();
        },
        error: (err) => {
          this.erreur.set(err.error?.message || 'Erreur lors de la modification.');
          this.sauvegarde.set(false);
        }
      });
    } else {
      // Création
      this.utilisateurService.creer(this.form).subscribe({
        next: () => {
          // Le serveur trie par nom : on recharge la page courante pour
          // afficher l'utilisateur au bon endroit.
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
  }

  supprimer(u: Utilisateur): void {
    this.utilisateurASupprimer.set(u);
  }

  onConfirmationSupprimer(confirme: boolean): void {
    const u = this.utilisateurASupprimer();
    this.utilisateurASupprimer.set(null);
    if (!confirme || !u) return;

    this.utilisateurService.supprimer(u.id!).subscribe({
      next: () => {
        this.totalElements.update(n => Math.max(0, n - 1));
        if (this.utilisateurs().length === 1 && this.page() > 0) {
          this.charger(this.page() - 1);
        } else {
          this.utilisateurs.update(list => list.filter(x => x.id !== u.id));
        }
      },
      error: (err) => this.erreur.set(err.error?.message || 'Erreur lors de la suppression.')
    });
  }

  badgeRole(role: string): string {
    switch (role) {
      case 'BIBLIOTHECAIRE': return 'badge-accent';
      case 'ETUDIANT':       return 'badge-info';
      case 'ENSEIGNANT':     return 'badge-success';
      case 'PUBLIC':         return 'badge-system';
      default:               return 'badge-system';
    }
  }

  libelleRole(role: string): string {
    switch (role) {
      case 'BIBLIOTHECAIRE': return 'Bibliothécaire';
      case 'ETUDIANT':       return 'Étudiant';
      case 'ENSEIGNANT':     return 'Enseignant';
      case 'PUBLIC':         return 'Public';
      default:               return role;
    }
  }
}