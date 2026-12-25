import { Component, Input, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';

import { LieuService } from '../../services/lieu.service';

import {
  CompatibiliteItineraireRequest,
  CompatibiliteItineraireResponse,
} from '../../models/compatibilite-itineraire';

@Component({
  selector: 'app-compatibilite-itineraire',
  standalone: true,
  imports: [FormsModule, DatePipe],
  templateUrl: './compatibilite-itineraire.html',
  styleUrl: './compatibilite-itineraire.css',
})
export class CompatibiliteItineraire {
  @Input({ required: true }) lieuId!: number;

  private readonly lieuService = inject(LieuService);

  voyageId: number | null = null;
  etapePrecedenteId: number | null = null;
  etapeSuivanteId: number | null = null;

  dureeVisiteMinutes: number | null = null;
  trajetVersLieuMinutes: number | null = null;
  trajetVersEtapeSuivanteMinutes: number | null = null;

  chargement = signal(false);

  erreur = signal<string | null>(null);

  resultat = signal<CompatibiliteItineraireResponse | null>(null);

  verifierCompatibilite(): void {
    if (this.chargement()) {
      return;
    }

    this.erreur.set(null);
    this.resultat.set(null);

    if (
      this.voyageId === null ||
      this.etapePrecedenteId === null ||
      this.etapeSuivanteId === null ||
      this.dureeVisiteMinutes === null ||
      this.trajetVersLieuMinutes === null ||
      this.trajetVersEtapeSuivanteMinutes === null
    ) {
      this.erreur.set('Veuillez remplir tous les champs.');
      return;
    }

    const valeurs = [
      this.voyageId,
      this.etapePrecedenteId,
      this.etapeSuivanteId,
      this.dureeVisiteMinutes,
      this.trajetVersLieuMinutes,
      this.trajetVersEtapeSuivanteMinutes,
    ];

    if (!valeurs.every(Number.isSafeInteger)) {
      this.erreur.set('Veuillez saisir des nombres entiers valides.');
      return;
    }

    if (this.voyageId <= 0 || this.etapePrecedenteId <= 0 || this.etapeSuivanteId <= 0) {
      this.erreur.set('Les identifiants doivent être positifs.');
      return;
    }

    if (this.etapePrecedenteId === this.etapeSuivanteId) {
      this.erreur.set('Les deux étapes doivent être différentes.');
      return;
    }

    if (this.dureeVisiteMinutes <= 0) {
      this.erreur.set('La durée de visite doit être positive.');
      return;
    }

    if (this.trajetVersLieuMinutes < 0 || this.trajetVersEtapeSuivanteMinutes < 0) {
      this.erreur.set('Les durées des trajets ne peuvent pas être négatives.');
      return;
    }

    const demande: CompatibiliteItineraireRequest = {
      voyageId: this.voyageId,
      etapePrecedenteId: this.etapePrecedenteId,
      etapeSuivanteId: this.etapeSuivanteId,
      dureeVisiteMinutes: this.dureeVisiteMinutes,
      trajetVersLieuMinutes: this.trajetVersLieuMinutes,
      trajetVersEtapeSuivanteMinutes: this.trajetVersEtapeSuivanteMinutes,
    };

    this.chargement.set(true);

    this.lieuService.verifierCompatibiliteItineraire(this.lieuId, demande).subscribe({
      next: (response) => {
        this.resultat.set(response);
        this.chargement.set(false);
      },

      error: (err: HttpErrorResponse) => {
        this.chargement.set(false);

        switch (err.status) {
          case 400:
            this.erreur.set(
              'Vérifiez les données et sélectionnez deux étapes consécutives du même voyage, dans le bon ordre.',
            );
            break;

          case 404:
            this.erreur.set('Le voyage ou le lieu demandé est introuvable.');
            break;

          case 409:
            this.erreur.set('Les horaires des étapes sont incomplets ou incohérents.');
            break;

          case 502:
            this.erreur.set('Impossible de récupérer les étapes du voyage.');
            break;

          case 503:
            this.erreur.set(
              'La vérification est temporairement indisponible. Le service Voyages ou Lieux est peut-être inaccessible.',
            );
            break;

          case 0:
            this.erreur.set('Impossible de joindre le serveur. Vérifiez votre connexion.');
            break;

          default:
            this.erreur.set('Une erreur est survenue pendant la vérification. Veuillez réessayer.');
        }
      },
    });
  }

  reinitialiser(): void {
    this.voyageId = null;
    this.etapePrecedenteId = null;
    this.etapeSuivanteId = null;

    this.dureeVisiteMinutes = null;
    this.trajetVersLieuMinutes = null;
    this.trajetVersEtapeSuivanteMinutes = null;

    this.resultat.set(null);
    this.erreur.set(null);
  }
}
