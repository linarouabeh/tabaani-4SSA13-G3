import { AuthService } from '../../auth/auth.service';
import { Component, Input, OnChanges, OnDestroy, inject, signal } from '@angular/core';

import { CommonModule } from '@angular/common';

import {
  AbstractControl,
  FormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';

import { HttpErrorResponse } from '@angular/common/http';
import { Subscription, finalize } from 'rxjs';

import { LieuService } from '../../services/lieu.service';

import { FermetureLieuResponse, DisponibiliteLieuResponse } from '../../models/fermeture-lieu';

@Component({
  selector: 'app-fermeture-lieu',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './fermeture-lieu.html',
  styleUrl: './fermeture-lieu.css',
})
export class FermetureLieu implements OnChanges, OnDestroy {
  @Input({ required: true }) lieuId!: number;

  private readonly lieuService = inject(LieuService);
  readonly authService = inject(AuthService);
  private readonly fb = inject(FormBuilder);

  private abonnements = new Subscription();
  private chargementListe?: Subscription;

  // ==========================================
  // Signals Angular
  // ==========================================

  fermetures = signal<FermetureLieuResponse[]>([]);

  disponibilite = signal<DisponibiliteLieuResponse | null>(null);

  chargement = signal(false);
  ajoutEnCours = signal(false);
  verificationEnCours = signal(false);
  suppressionEnCours = signal<number | null>(null);

  erreurListe = signal<string | null>(null);
  erreurVerification = signal<string | null>(null);

  message = signal<{
    ok: boolean;
    texte: string;
  } | null>(null);

  // ==========================================
  // Formulaire de déclaration
  // ==========================================

  formulaireFermeture = this.fb.nonNullable.group(
    {
      dateDebut: ['', Validators.required],
      dateFin: ['', Validators.required],

      motif: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(500)]],
    },
    {
      validators: this.validerDates,
    },
  );

  // ==========================================
  // Formulaire de disponibilité
  // ==========================================

  formulaireDisponibilite = this.fb.nonNullable.group(
    {
      dateDebut: ['', Validators.required],
      dateFin: ['', Validators.required],
    },
    {
      validators: this.validerDates,
    },
  );

  // ==========================================
  // Initialisation
  // ==========================================

  ngOnChanges(): void {
    this.abonnements.unsubscribe();
    this.abonnements = new Subscription();

    this.fermetures.set([]);
    this.disponibilite.set(null);
    this.message.set(null);
    this.erreurListe.set(null);
    this.erreurVerification.set(null);

    this.formulaireFermeture.reset();
    this.formulaireDisponibilite.reset();

    if (Number.isInteger(this.lieuId) && this.lieuId > 0) {
      this.chargerFermetures();
    }
  }

  ngOnDestroy(): void {
    this.abonnements.unsubscribe();
  }

  // ==========================================
  // Validation des dates
  // ==========================================

  private validerDates(formulaire: AbstractControl): ValidationErrors | null {
    const debut = formulaire.get('dateDebut')?.value;
    const fin = formulaire.get('dateFin')?.value;

    if (!debut || !fin) {
      return null;
    }

    return fin <= debut ? { datesInvalides: true } : null;
  }

  // ==========================================
  // Charger les fermetures
  // ==========================================

  chargerFermetures(): void {
    this.chargementListe?.unsubscribe();

    this.chargement.set(true);
    this.erreurListe.set(null);

    this.chargementListe = this.lieuService
      .listerFermetures(this.lieuId)
      .pipe(finalize(() => this.chargement.set(false)))
      .subscribe({
        next: (resultat) => {
          this.fermetures.set(resultat);
        },

        error: (err: HttpErrorResponse) => {
          this.erreurListe.set(this.messageErreur(err));
        },
      });

    this.abonnements.add(this.chargementListe);
  }

  // ==========================================
  // Déclarer une fermeture
  // ==========================================

  ajouterFermeture(): void {
    if (this.ajoutEnCours() || this.suppressionEnCours() !== null || this.verificationEnCours()) {
      return;
    }

    this.message.set(null);

    if (this.formulaireFermeture.invalid) {
      this.formulaireFermeture.markAllAsTouched();
      return;
    }

    const valeurs = this.formulaireFermeture.getRawValue();

    this.ajoutEnCours.set(true);

    const abonnement = this.lieuService
      .ajouterFermeture(this.lieuId, {
        dateDebut: valeurs.dateDebut,
        dateFin: valeurs.dateFin,
        motif: valeurs.motif.trim(),
      })
      .pipe(finalize(() => this.ajoutEnCours.set(false)))
      .subscribe({
        next: () => {
          this.message.set({
            ok: true,
            texte: 'La fermeture a été enregistrée avec succès.',
          });

          this.formulaireFermeture.reset();

          this.disponibilite.set(null);
          this.erreurVerification.set(null);

          this.chargerFermetures();
        },

        error: (err: HttpErrorResponse) => {
          this.message.set({
            ok: false,
            texte: this.messageErreur(err),
          });
        },
      });

    this.abonnements.add(abonnement);
  }

  // ==========================================
  // Vérifier la disponibilité
  // ==========================================

  verifierDisponibilite(): void {
    if (this.verificationEnCours() || this.ajoutEnCours() || this.suppressionEnCours() !== null) {
      return;
    }

    this.disponibilite.set(null);
    this.erreurVerification.set(null);

    if (this.formulaireDisponibilite.invalid) {
      this.formulaireDisponibilite.markAllAsTouched();
      return;
    }

    const valeurs = this.formulaireDisponibilite.getRawValue();

    this.verificationEnCours.set(true);

    const abonnement = this.lieuService
      .verifierDisponibilite(this.lieuId, valeurs.dateDebut, valeurs.dateFin)
      .pipe(finalize(() => this.verificationEnCours.set(false)))
      .subscribe({
        next: (resultat) => {
          this.disponibilite.set(resultat);
        },

        error: (err: HttpErrorResponse) => {
          this.erreurVerification.set(this.messageErreur(err));
        },
      });

    this.abonnements.add(abonnement);
  }

  // ==========================================
  // Supprimer une fermeture
  // ==========================================

  supprimerFermeture(fermeture: FermetureLieuResponse): void {
    if (!this.authService.isAdmin()) {
      this.message.set({ ok: false, texte: 'Acces refuse : cette action est reservee aux administrateurs.' });
      return;
    }

    if (this.suppressionEnCours() !== null || this.ajoutEnCours() || this.verificationEnCours()) {
      return;
    }

    const confirmation = window.confirm('Voulez-vous vraiment supprimer cette fermeture ?');

    if (!confirmation) {
      return;
    }

    this.suppressionEnCours.set(fermeture.id);
    this.message.set(null);

    const abonnement = this.lieuService
      .supprimerFermeture(this.lieuId, fermeture.id)
      .pipe(finalize(() => this.suppressionEnCours.set(null)))
      .subscribe({
        next: () => {
          this.message.set({
            ok: true,
            texte: 'La fermeture a été supprimée avec succès.',
          });

          this.disponibilite.set(null);
          this.erreurVerification.set(null);

          this.chargerFermetures();
        },

        error: (err: HttpErrorResponse) => {
          this.message.set({
            ok: false,
            texte: this.messageErreur(err),
          });
        },
      });

    this.abonnements.add(abonnement);
  }

  // ==========================================
  // Réinitialisation
  // ==========================================

  reinitialiserFermeture(): void {
    this.formulaireFermeture.reset();
    this.message.set(null);
  }

  reinitialiserDisponibilite(): void {
    this.formulaireDisponibilite.reset();
    this.disponibilite.set(null);
    this.erreurVerification.set(null);
  }

  // ==========================================
  // Gestion des erreurs HTTP
  // ==========================================

  private messageErreur(err: HttpErrorResponse): string {
    switch (err.status) {
      case 400:
        return 'Les informations saisies sont invalides. Vérifiez les dates et le motif.';

      case 404:
        return 'Le lieu ou la fermeture est introuvable.';

      case 409:
        return 'Une fermeture existe déjà pendant cette période.';

      case 503:
        return 'Le service Lieux est temporairement indisponible.';

      case 0:
        return 'Impossible de joindre le serveur.';

      default:
        return 'Une erreur est survenue. Veuillez réessayer.';
    }
  }
}
