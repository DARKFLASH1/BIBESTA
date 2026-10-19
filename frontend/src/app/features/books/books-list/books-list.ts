import { Component, inject, signal, computed, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import {
  LucideSearch,
  LucideBookOpen,
  LucidePlus,
  LucideX,
  LucideSlidersHorizontal
} from '@lucide/angular';
import { LivreService } from './service/livre.service';
import { AuthService } from '../../../core/services/auth.service';
import { Livre } from '../../../core/models/entities.model';
import { TAILLE_PAGE_DEFAUT } from '../../../core/models/page.model';
import { LivreCardComponent } from '../../../shared/components/livre-card/livre-card';
import { PaginationComponent } from '../../../shared/components/pagination/pagination.component';
import { ConfirmationDialogComponent } from '../../../shared/confirmation-dialog/confirmation-dialog.component';
@Component({
  selector: 'app-books-list',
  standalone: true,
  imports: [
    ConfirmationDialogComponent,
    LivreCardComponent,
    PaginationComponent,
    CommonModule,
    FormsModule,
    LucideSearch,
    LucideBookOpen,
    LucidePlus,
    LucideX,
    LucideSlidersHorizontal
  ],
  templateUrl: './books-list.html',
  styleUrl: './books-list.scss'
})
export class BooksListPage implements OnInit {

  private livreService = inject(LivreService);
  private authService  = inject(AuthService);

  // ── État de la page ───────────────────────────────
  livres         = signal<Livre[]>([]);    // livres de la page courante
  loading        = signal(true);           // afficher le skeleton ?
  erreur         = signal('');             // message d'erreur réseau
  afficherFiltres = signal(false);         // panneau filtres visible ?

  // ── Pagination (P2.3) ─────────────────────────────
  page          = signal(0);               // page courante, 0-based
  taillePage    = signal(TAILLE_PAGE_DEFAUT);
  totalElements = signal(0);
  totalPages    = signal(0);
  /** true = la liste affichée provient d'une recherche filtrée. */
  rechercheActive = signal(false);

  // ── Formulaire de recherche ───────────────────────
  recherche = {
    titre: '',
    auteur: '',
    isbn: '',
    genre: '',
    langue: '',
    categorie: ''
  };

  // ── Modal ajout/modification ──────────────────────
  erreurModal = signal('');
  modalOuvert  = signal(false);
  modeEdition  = signal(false);           // false = ajout, true = modif
  livreEnCours = signal<Livre>({          // livre dans le formulaire modal
    titre: '', auteur: '', edition: '',
    categorie: '', genre: '', anneePublication: undefined,
    langue: '', isbn: '', nombrePages: undefined
  });
  sauvegarde   = signal(false);           // bouton désactivé pendant l'enregistrement

  // ── Dialog de confirmation suppression ───────────
  livreASupprimer = signal<Livre | null>(null); // null = dialog fermé

  // ── Rôle ─────────────────────────────────────────
  estBibliothecaire = this.authService.isBibliothecaire();

  // ── Statistiques rapides ──────────────────────────
  // P2.3 : le compteur affiche le total renvoyé par le serveur
  // (et non plus seulement le nombre d'éléments chargés en mémoire).
  totalLivres = computed(() => this.totalElements());

  // ────────────────────────────────────────────────
  ngOnInit(): void {
    this.chargerPage(0);
  }

  // Charge une page : soit le catalogue complet, soit la recherche filtrée
  chargerPage(page: number): void {
    this.loading.set(true);
    this.erreur.set('');

    const requete = this.rechercheActive()
      ? this.livreService.rechercher(this.recherche, page, this.taillePage())
      : this.livreService.getTousLesLivres(page, this.taillePage());

    requete.subscribe({
      next: (reponse) => {
        this.livres.set(reponse.content);
        this.page.set(reponse.number);
        this.totalElements.set(reponse.totalElements);
        this.totalPages.set(reponse.totalPages);
        this.loading.set(false);
      },
      error: () => {
        this.erreur.set('Impossible de contacter le serveur. Vérifiez que Spring Boot est démarré.');
        this.loading.set(false);
      }
    });
  }

  // Charge la première page du catalogue complet
  chargerTousLesLivres(): void {
    this.rechercheActive.set(false);
    this.chargerPage(0);
  }

  // Lance la recherche avec les filtres saisis
  lancerRecherche(): void {
    // Si tous les champs sont vides → recharge tout
    const vide = Object.values(this.recherche).every(v => !v);
    if (vide) { this.chargerTousLesLivres(); return; }

    this.rechercheActive.set(true);
    this.chargerPage(0);
  }

  // Réinitialise les filtres
  reinitialiser(): void {
    this.recherche = { titre: '', auteur: '', isbn: '', genre: '', langue: '', categorie: '' };
    this.chargerTousLesLivres();
  }

  // ── Pagination ────────────────────────────────────
  onPageChange(page: number): void {
    this.chargerPage(page);
  }

  onSizeChange(taille: number): void {
    this.taillePage.set(taille);
    this.chargerPage(0);
  }

  // ── Modal ─────────────────────────────────────────
  ouvrirModalAjout(): void {
    this.erreurModal.set(''); 
    this.modeEdition.set(false);
    this.livreEnCours.set({
      titre: '', auteur: '', edition: '',
      categorie: '', genre: '', anneePublication: undefined,
      langue: '', isbn: '', nombrePages: undefined
    });
    this.modalOuvert.set(true);
  }

  ouvrirModalModif(livre: Livre): void {
    this.erreurModal.set(''); 
    this.modeEdition.set(true);
    // Copie le livre pour ne pas modifier la liste directement
    this.livreEnCours.set({ ...livre });
    this.modalOuvert.set(true);
  }

  fermerModal(): void {
    this.modalOuvert.set(false);
  }

  sauvegarder(): void {
  const livre = this.livreEnCours();
  if (!livre.titre || !livre.auteur) {
    this.erreurModal.set('Le titre et l\'auteur sont obligatoires.');
    return;
  }

  this.sauvegarde.set(true);
  this.erreurModal.set('');

  if (this.modeEdition() && livre.id) {
    this.livreService.modifier(livre.id, livre).subscribe({
      next: (updated) => {
        this.livres.update(list => list.map(l => l.id === updated.id ? updated : l));
        this.sauvegarde.set(false);
        this.fermerModal();
      },
      error: (err) => {
        this.sauvegarde.set(false);
        this.erreurModal.set(err.error?.message || 'Erreur lors de la modification.');
      }
    });
  } else {
    this.livreService.creer(livre).subscribe({
      next: () => {
        // Un nouveau livre peut se placer n'importe où selon le tri (titre) :
        // on recharge la page courante pour rester cohérent avec le serveur.
        this.sauvegarde.set(false);
        this.fermerModal();
        this.chargerPage(this.page());
      },
      error: (err) => {
        this.sauvegarde.set(false);
        // err.error.message = ce que Spring Boot renvoie maintenant grâce au fix ci-dessus
        this.erreurModal.set(err.error?.message || 'Erreur lors de la création du livre.');
      }
    });
  }
}

  // Ouvre le dialog de confirmation
  supprimer(livre: Livre): void {
    if (!livre.id) return;
    this.livreASupprimer.set(livre);
  }

  // Callback du dialog : true = confirmé, false = annulé
  onConfirmationSupprimer(confirme: boolean): void {
    const livre = this.livreASupprimer();
    this.livreASupprimer.set(null); // ferme le dialog dans tous les cas

    if (!confirme || !livre?.id) return;

    this.livreService.supprimer(livre.id).subscribe({
      next: () => {
        this.totalElements.update(n => Math.max(0, n - 1));
        // Si on vide la dernière page, on recule d'une page
        if (this.livres().length === 1 && this.page() > 0) {
          this.chargerPage(this.page() - 1);
        } else {
          this.livres.update(list => list.filter(l => l.id !== livre.id));
        }
      },
      error: (err) => {
        this.erreurModal.set(err.error?.message || 'Erreur lors de la suppression du livre.');
      }
    });
  }
}
