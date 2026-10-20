import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { LucideArrowLeft, LucideBookX } from '@lucide/angular';

/**
 * P3.5 — Page 404 dédiée.
 *
 * Remplace l'ancien `{ path: '**', redirectTo: 'books' }` qui masquait les
 * URL erronées. Composant purement présentationnel, accessible :
 *  - un seul <h1> porté par <main aria-labelledby> ;
 *  - lien de retour avec libellé explicite ;
 *  - cible tactile ≥ 44px et focus visible (design system).
 */
@Component({
  selector: 'app-not-found',
  standalone: true,
  imports: [RouterLink, LucideArrowLeft, LucideBookX],
  templateUrl: './not-found.component.html',
  styleUrl: './not-found.component.scss'
})
export class NotFoundComponent {}
