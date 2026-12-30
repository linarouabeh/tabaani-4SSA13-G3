import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { VoyageService } from '../../services/voyage.service';
import { CurrentUserService } from '../../services/current-user.service';
import { Voyage, imageFor, placesRestantes, statutParticipationLabel, typeLabel } from '../../models/voyage';

@Component({
  selector: 'app-mes-voyages',
  imports: [RouterLink, DatePipe, DecimalPipe],
  templateUrl: './mes-voyages.html',
  styleUrl: './mes-voyages.css'
})
export class MesVoyages implements OnInit {

  private voyageService = inject(VoyageService);
  user = inject(CurrentUserService);

  onglet = signal<'organises' | 'inscriptions'>('organises');
  voyages = signal<Voyage[]>([]);
  chargement = signal(true);
  erreur = signal<string | null>(null);
  erreurConnexion = signal<string | null>(null);

  organises = computed(() => this.voyages().filter(v => v.organisateurId === this.user.id()));
  inscriptions = computed(() => this.voyages().filter(v =>
    (v.participations ?? []).some(p => p.utilisateurId === this.user.id() && p.statut !== 'ANNULE')));
  liste = computed(() => this.onglet() === 'organises' ? this.organises() : this.inscriptions());

  imageFor = imageFor;
  typeLabel = typeLabel;
  placesRestantes = placesRestantes;
  statutParticipationLabel = statutParticipationLabel;

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement.set(true);
    this.erreur.set(null);
    this.voyageService.getAll().subscribe({
      next: vs => { this.voyages.set(vs); this.chargement.set(false); },
      error: () => { this.erreur.set('Impossible de charger les voyages.'); this.chargement.set(false); }
    });
  }

  connecter(valeur: string): void {
    const id = Number(valeur);
    if (!id || id < 1) {
      this.erreurConnexion.set('Entre un identifiant valide (nombre >= 1).');
      return;
    }
    this.erreurConnexion.set(null);
    this.user.connecter(id);
  }

  deconnecter(): void {
    this.user.deconnecter();
  }

  /** Statut de MA participation a ce voyage. */
  monStatut(v: Voyage): string | null {
    const p = (v.participations ?? []).find(x => x.utilisateurId === this.user.id() && x.statut !== 'ANNULE');
    return p ? p.statut : null;
  }
}