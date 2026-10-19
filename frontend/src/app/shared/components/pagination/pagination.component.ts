import { Component, computed, input, output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { LucideChevronLeft, LucideChevronRight } from '@lucide/angular';
import { TAILLE_PAGE_DEFAUT, TAILLES_PAGE } from '../../../core/models/page.model';

/**
 * P2.3 — Composant de pagination réutilisable.
 *
 * ── Contrat ────────────────────────────────────────────────────────────
 * Le composant est *présentationnel* : il ne connaît aucun service HTTP.
 * Le parent lui donne l'état de pagination et réagit aux sorties
 * `pageChange` (page 0-based, comme Spring Data) et `sizeChange`.
 *
 * ── Pourquoi 0-based en interne ? ──────────────────────────────────────
 * Le backend expose `Page.getNumber()` (0-based). On garde donc le même
 * index en entrée/sortie pour éviter toute conversion, et on n'affiche
 * "+ 1" qu'à l'écran (`page` 0 → "Page 1").
 *
 * ── Accessibilité ──────────────────────────────────────────────────────
 * <nav aria-label="Pagination">, boutons avec `aria-label` explicites,
 * page courante marquée `aria-current="page"`, boutons désactivés quand
 * il n'y a plus de page (plutôt que cachés, pour garder la mise en page).
 */
@Component({
  selector: 'app-pagination',
  standalone: true,
  imports: [
    CommonModule,
    LucideChevronLeft,
    LucideChevronRight
  ],
  templateUrl: './pagination.component.html',
  styleUrl: './pagination.component.scss'
})
export class PaginationComponent {

  // ── Entrées ───────────────────────────────────────────
  /** Page courante, 0-based (identique à `PageResponse.number`). */
  page = input.required<number>();
  /** Nombre total de pages (0 si aucun résultat). */
  totalPages = input.required<number>();
  /** Nombre total d'éléments, toutes pages confondues. */
  totalElements = input(0);
  /** Taille de page courante. */
  size = input(TAILLE_PAGE_DEFAUT);
  /** Tailles proposées dans le sélecteur. */
  taillesDisponibles = input<number[]>(TAILLES_PAGE);
  /** Affiche le sélecteur de taille de page. */
  afficherSelecteurTaille = input(true);

  // ── Sorties ───────────────────────────────────────────
  /** Nouvelle page demandée (0-based). */
  pageChange = output<number>();
  /** Nouvelle taille de page demandée. */
  sizeChange = output<number>();

  // ── Valeurs dérivées ──────────────────────────────────
  /** Page affichée (1-based). */
  pageAffichee = computed(() => this.page() + 1);
  /** Nombre de pages affichable (au moins 1 pour éviter "Page 1 / 0"). */
  pagesMax = computed(() => Math.max(this.totalPages(), 1));

  dernierePage = computed(() => Math.max(this.totalPages() - 1, 0));
  estPremiere = computed(() => this.page() <= 0);
  estDerniere = computed(() => this.page() >= this.dernierePage());
  aucunResultat = computed(() => this.totalElements() <= 0);

  /**
   * Fenêtre de numéros de page affichés (max 5), centrée sur la page
   * courante et bornée aux extrémités.
   */
  numerosPage = computed<number[]>(() => {
    const total = this.totalPages();
    if (total <= 1) return total === 1 ? [0] : [];

    const max = 5;
    const derniere = total - 1;
    let debut = Math.max(0, this.page() - Math.floor(max / 2));
    const fin = Math.min(derniere, debut + max - 1);
    debut = Math.max(0, fin - max + 1);

    const numeros: number[] = [];
    for (let i = debut; i <= fin; i++) numeros.push(i);
    return numeros;
  });

  /** Texte "1 – 10 sur 128". */
  libelleIntervalle = computed(() => {
    if (this.aucunResultat()) return 'Aucun résultat';
    const debut = this.page() * this.size() + 1;
    const fin = Math.min(debut + this.size() - 1, this.totalElements());
    return `${debut} – ${fin} sur ${this.totalElements()}`;
  });

  // ── Actions ───────────────────────────────────────────

  allerA(page: number): void {
    const cible = Math.min(Math.max(page, 0), this.dernierePage());
    if (cible === this.page()) return;
    this.pageChange.emit(cible);
  }

  precedente(): void { this.allerA(this.page() - 1); }
  suivante(): void { this.allerA(this.page() + 1); }

  changerTaille(event: Event): void {
    const valeur = Number((event.target as HTMLSelectElement).value);
    if (Number.isFinite(valeur) && valeur > 0 && valeur !== this.size()) {
      this.sizeChange.emit(valeur);
    }
  }
}
