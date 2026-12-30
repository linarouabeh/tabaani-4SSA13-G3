import { Component, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { VoyageService } from '../../services/voyage.service';
import { CurrentUserService } from '../../services/current-user.service';
import { SurpriseResponse } from '../../models/voyage';

@Component({
  selector: 'app-voyage-surprise',
  imports: [RouterLink, DecimalPipe],
  templateUrl: './voyage-surprise.html',
  styleUrl: './voyage-surprise.css'
})
export class VoyageSurprise {

  private voyageService = inject(VoyageService);
  private user = inject(CurrentUserService);

  regions = ['Sud', 'Tunis', 'Sahel', 'Centre', 'Nord', 'Nord-Ouest'];

  region = signal('Sud');
  nombreJours = signal(3);
  budgetMax = signal(150);
  nombrePlaces = signal(10);
  dateDepart = signal('');

  enCours = signal(false);
  erreur = signal<string | null>(null);
  resultat = signal<SurpriseResponse | null>(null);

  num(event: Event): number {
    return Number((event.target as HTMLInputElement).value);
  }

  texte(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  generer(): void {
    this.enCours.set(true);
    this.erreur.set(null);
    this.resultat.set(null);
    this.voyageService.genererSurprise({
      region: this.region(),
      nombreJours: this.nombreJours(),
      budgetMax: this.budgetMax(),
      nombrePlaces: this.nombrePlaces(),
            organisateurId: this.user.id() ?? undefined,
      dateDepart: this.dateDepart() || undefined
    }).subscribe({
      next: r => { this.resultat.set(r); this.enCours.set(false); },
      error: err => {
        this.erreur.set(err.error?.message ?? 'Impossible de generer le voyage.');
        this.enCours.set(false);
      }
    });
  }

  heures(minutes: number): string {
    const h = Math.floor(minutes / 60);
    const m = minutes % 60;
    return `${h} h ${m.toString().padStart(2, '0')}`;
  }
}