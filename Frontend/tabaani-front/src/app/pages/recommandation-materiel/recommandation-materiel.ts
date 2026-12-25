import { Component, Input, inject, signal } from '@angular/core';

import { FormsModule } from '@angular/forms';
import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';

import { LieuService } from '../../services/lieu.service';

import {
  RecommandationMaterielRequest,
  RecommandationMaterielResponse,
} from '../../models/recommandation-materiel';

@Component({
  selector: 'app-recommandation-materiel',
  standalone: true,
  imports: [FormsModule, DecimalPipe],
  templateUrl: './recommandation-materiel.html',
  styleUrl: './recommandation-materiel.css',
})
export class RecommandationMateriel {
  @Input({ required: true }) lieuId!: number;

  private readonly lieuService = inject(LieuService);

  // ==========================================
  // Champs du formulaire
  // ==========================================

  motCle = '';

  quantite: number | null = null;

  debut = '';

  fin = '';

  budget: number | null = null;

  // ==========================================
  // Signals Angular
  // ==========================================

  chargement = signal(false);

  erreur = signal<string | null>(null);

  resultat = signal<RecommandationMaterielResponse | null>(null);

  budgetRecherche = signal(0);

  // ==========================================
  // Recherche de matériel
  // ==========================================

  rechercherMateriel(): void {
    if (this.chargement()) {
      return;
    }

    this.erreur.set(null);
    this.resultat.set(null);

    // Validation du mot-clé

    if (!this.motCle.trim()) {
      this.erreur.set('Veuillez saisir le matériel recherché.');

      return;
    }

    // Validation de la quantité

    if (
      this.quantite === null ||
      !Number.isSafeInteger(this.quantite) ||
      this.quantite <= 0 ||
      this.quantite > 2147483647
    ) {
      this.erreur.set('La quantité doit être un entier positif valide.');

      return;
    }

    // Validation des dates

    if (!this.debut || !this.fin) {
      this.erreur.set('Veuillez sélectionner les dates de location.');

      return;
    }

    if (this.fin < this.debut) {
      this.erreur.set('La date de fin doit être supérieure ou égale à la date de début.');

      return;
    }

    // Validation du budget

    if (this.budget === null || !Number.isFinite(this.budget) || this.budget < 0) {
      this.erreur.set('Le budget doit être positif ou nul.');

      return;
    }

    // Construction de la demande

    const demande: RecommandationMaterielRequest = {
      motCle: this.motCle.trim(),

      quantite: this.quantite,

      debut: this.debut,

      fin: this.fin,

      budget: this.budget,
    };

    this.budgetRecherche.set(demande.budget);

    this.chargement.set(true);

    // Communication avec le backend

    this.lieuService.recommanderMateriel(this.lieuId, demande).subscribe({
      next: (response) => {
        this.resultat.set(response);

        this.chargement.set(false);
      },

      error: (err: HttpErrorResponse) => {
        this.chargement.set(false);

        switch (err.status) {
          case 400:
            this.erreur.set('Veuillez vérifier les données et les dates de location.');

            break;

          case 404:
            this.erreur.set('Le lieu demandé est introuvable.');

            break;

          case 502:
            this.erreur.set('Impossible de récupérer les offres de Marketplace.');

            break;

          case 503:
            this.erreur.set(
              'La recherche de matériel est temporairement indisponible. Veuillez réessayer plus tard.',
            );

            break;

          case 504:
            this.erreur.set('Le service a mis trop de temps à répondre.');

            break;

          case 0:
            this.erreur.set('Impossible de joindre le serveur.');

            break;

          default:
            this.erreur.set('Une erreur est survenue pendant la recherche du matériel.');
        }
      },
    });
  }

  // ==========================================
  // Calcul du budget restant hors caution
  // ==========================================

  budgetRestant(): number {
    const r = this.resultat();

    if (!r) {
      return 0;
    }

    return this.budgetRecherche() - r.coutLocation;
  }

  // ==========================================
  // Réinitialisation du formulaire
  // ==========================================

  reinitialiser(): void {
    this.motCle = '';

    this.quantite = null;

    this.debut = '';

    this.fin = '';

    this.budget = null;

    this.budgetRecherche.set(0);

    this.erreur.set(null);

    this.resultat.set(null);
  }
}
