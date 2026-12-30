import { Component, Input, OnChanges, OnDestroy, inject, signal } from '@angular/core';

import { CommonModule } from '@angular/common';

import { FormBuilder, FormArray, ReactiveFormsModule, Validators } from '@angular/forms';

import { HttpErrorResponse } from '@angular/common/http';

import { Subscription, finalize } from 'rxjs';

import { LieuService } from '../../services/lieu.service';

import { Lieu } from '../../models/lieu';

import { RemplacementLieuRequest, RemplacementLieuResponse } from '../../models/remplacement-lieu';

@Component({
  selector: 'app-remplacement-lieu',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './remplacement-lieu.html',
  styleUrl: './remplacement-lieu.css',
})
export class RemplacementLieu implements OnChanges, OnDestroy {
  @Input({ required: true }) lieu!: Lieu;

  // ==========================================
  // Injection des dépendances
  // ==========================================

  private readonly lieuService = inject(LieuService);

  private readonly fb = inject(FormBuilder);

  private abonnements = new Subscription();

  // ==========================================
  // Signals Angular
  // ==========================================

  lieuxAlternatifs = signal<Lieu[]>([]);

  resultat = signal<RemplacementLieuResponse | null>(null);

  erreur = signal<string | null>(null);

  erreurChargement = signal<string | null>(null);

  chargement = signal(false);

  rechercheEnCours = signal(false);

  // ==========================================
  // Formulaire principal
  // ==========================================

  formulaire = this.fb.nonNullable.group({
    voyageId: [0, [Validators.required, Validators.min(1), Validators.pattern(/^\d+$/)]],

    etapePrecedenteId: [0, [Validators.required, Validators.min(1), Validators.pattern(/^\d+$/)]],

    etapeConcerneeId: [0, [Validators.required, Validators.min(1), Validators.pattern(/^\d+$/)]],

    etapeSuivanteId: [0, [Validators.required, Validators.min(1), Validators.pattern(/^\d+$/)]],

    villeDepart: ['', [Validators.required, Validators.pattern(/\S/)]],

    nombrePersonnes: [1, [Validators.required, Validators.min(1), Validators.pattern(/^\d+$/)]],

    dureeVisiteMinutes: [90, [Validators.required, Validators.min(1), Validators.pattern(/^\d+$/)]],

    budgetTransport: [150, [Validators.required, Validators.min(0)]],

    accesLieux: this.fb.array([this.creerAcces()]),
  });

  // ==========================================
  // Initialisation
  // ==========================================

  ngOnChanges(): void {
    this.abonnements.unsubscribe();
    this.abonnements = new Subscription();

    this.resultat.set(null);
    this.erreur.set(null);
    this.erreurChargement.set(null);
    this.lieuxAlternatifs.set([]);

    this.reinitialiser();

    if (this.lieu?.id) {
      this.chargerLieuxAlternatifs();
    }

    this.abonnements.add(
      this.formulaire.valueChanges.subscribe(() => {
        this.resultat.set(null);
        this.erreur.set(null);
      }),
    );
  }

  ngOnDestroy(): void {
    this.abonnements.unsubscribe();
  }

  // ==========================================
  // FormArray des alternatives
  // ==========================================

  get accesLieux() {
    return this.formulaire.controls.accesLieux;
  }

  private creerAcces() {
    return this.fb.nonNullable.group({
      lieuId: [0, [Validators.required, Validators.min(1)]],

      villeDestination: ['', [Validators.required, Validators.pattern(/\S/)]],

      trajetArriveeVersLieuMinutes: [
        15,
        [Validators.required, Validators.min(0), Validators.pattern(/^\d+$/)],
      ],

      trajetVersEtapeSuivanteMinutes: [
        30,
        [Validators.required, Validators.min(0), Validators.pattern(/^\d+$/)],
      ],
    });
  }

  // ==========================================
  // Charger les lieux de la même catégorie
  // ==========================================

  chargerLieuxAlternatifs(): void {
    this.chargement.set(true);
    this.erreurChargement.set(null);

    const abonnement = this.lieuService
      .listerLieux()
      .pipe(finalize(() => this.chargement.set(false)))
      .subscribe({
        next: (lieux) => {
          const alternatives = lieux.filter(
            (l) => l.id !== this.lieu.id && l.categorie.id === this.lieu.categorie.id,
          );

          this.lieuxAlternatifs.set(alternatives);
        },

        error: () => {
          this.erreurChargement.set('Impossible de charger les lieux alternatifs.');
        },
      });

    this.abonnements.add(abonnement);
  }

  // ==========================================
  // Ajouter une alternative
  // ==========================================

  ajouterAcces(): void {
    if (this.accesLieux.length >= this.lieuxAlternatifs().length) {
      return;
    }

    this.accesLieux.push(this.creerAcces());
  }

  // ==========================================
  // Retirer une alternative
  // ==========================================

  retirerAcces(index: number): void {
    if (this.accesLieux.length > 1) {
      this.accesLieux.removeAt(index);
    }
  }

  // ==========================================
  // Éviter les lieux en double
  // ==========================================

  dejaSelectionne(lieuId: number, index: number): boolean {
    return this.accesLieux.controls.some(
      (controle, i) => i !== index && controle.controls.lieuId.value === lieuId,
    );
  }

  // ==========================================
  // Recherche intelligente
  // ==========================================

  rechercher(): void {
    if (this.rechercheEnCours()) {
      return;
    }

    this.erreur.set(null);
    this.resultat.set(null);

    if (this.formulaire.invalid) {
      this.formulaire.markAllAsTouched();

      this.erreur.set('Veuillez remplir correctement tous les champs.');

      return;
    }

    const valeurs = this.formulaire.getRawValue();

    // Vérification des trois étapes

    const etapes = new Set([
      valeurs.etapePrecedenteId,
      valeurs.etapeConcerneeId,
      valeurs.etapeSuivanteId,
    ]);

    if (etapes.size !== 3) {
      this.erreur.set('Les trois étapes doivent être différentes.');

      return;
    }

    // Vérification des alternatives

    const ids = valeurs.accesLieux.map((acces) => acces.lieuId);

    if (new Set(ids).size !== ids.length) {
      this.erreur.set('Un même lieu ne peut pas être sélectionné deux fois.');

      return;
    }

    const demande: RemplacementLieuRequest = {
      voyageId: valeurs.voyageId,

      etapePrecedenteId: valeurs.etapePrecedenteId,

      etapeConcerneeId: valeurs.etapeConcerneeId,

      etapeSuivanteId: valeurs.etapeSuivanteId,

      villeDepart: valeurs.villeDepart.trim(),

      nombrePersonnes: valeurs.nombrePersonnes,

      dureeVisiteMinutes: valeurs.dureeVisiteMinutes,

      budgetTransport: valeurs.budgetTransport,

      accesLieux: valeurs.accesLieux.map((acces) => ({
        lieuId: acces.lieuId,

        villeDestination: acces.villeDestination.trim(),

        trajetArriveeVersLieuMinutes: acces.trajetArriveeVersLieuMinutes,

        trajetVersEtapeSuivanteMinutes: acces.trajetVersEtapeSuivanteMinutes,
      })),
    };

    this.rechercheEnCours.set(true);

    const abonnement = this.lieuService
      .rechercherRemplacement(this.lieu.id, demande)
      .pipe(finalize(() => this.rechercheEnCours.set(false)))
      .subscribe({
        next: (reponse) => {
          this.resultat.set(reponse);
        },

        error: (err: HttpErrorResponse) => {
          this.erreur.set(this.messageErreur(err));
        },
      });

    this.abonnements.add(abonnement);
  }

  // ==========================================
  // Réinitialisation
  // ==========================================

  reinitialiser(): void {
    this.formulaire.reset();

    this.accesLieux.clear();

    this.accesLieux.push(this.creerAcces());

    this.resultat.set(null);
    this.erreur.set(null);
  }

  // ==========================================
  // Gestion des erreurs HTTP
  // ==========================================

  private messageErreur(err: HttpErrorResponse): string {
    switch (err.status) {
      case 400:
        return 'Vérifiez les informations saisies et les trois étapes consécutives du voyage.';

      case 404:
        return 'Le voyage ou le lieu demandé est introuvable.';

      case 409:
        return 'Les horaires du voyage ou les coordonnées du lieu sont incohérents.';

      case 502:
        return 'Une erreur est survenue pendant la communication avec les services partenaires.';

      case 503:
        return 'La recherche de remplacement est temporairement indisponible. Le service Voyages ou Covoiturage est peut-être inaccessible.';

      case 0:
        return 'Impossible de joindre le serveur.';

      default:
        return 'La recherche a échoué. Veuillez réessayer.';
    }
  }
}
