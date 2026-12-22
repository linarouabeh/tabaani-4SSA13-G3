import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { LieuService } from '../../services/lieu.service';
import { Lieu } from '../../models/lieu';
import {
  OptimisationTransportRequest,
  OptimisationTransportResponse,
  PreferenceTransport,
  typeSolutionLabel
} from '../../models/transport';
import { messageErreurHttp } from '../../models/covoiturage';

/** Valeurs brutes du formulaire. */
interface Saisie {
  villeDepart: string;
  villeDestination: string;
  personnes: string;
  conducteurs: string;
  departMin: string;
  arriveeMax: string;
  retourLocation: string;
  duree: string;
  budget: string;
  preference: string;
  separation: boolean;
}

@Component({
  selector: 'app-transport-optimisation',
  imports: [RouterLink, DatePipe, DecimalPipe],
  templateUrl: './transport-optimisation.html',
  styleUrl: './transport-optimisation.css'
})
export class TransportOptimisation implements OnInit {

  private lieuService = inject(LieuService);
  private route = inject(ActivatedRoute);

  lieu = signal<Lieu | null>(null);
  erreur = signal<string | null>(null);
  envoi = signal(false);
  message = signal<string | null>(null);
  resultat = signal<OptimisationTransportResponse | null>(null);

  /** Solution recommandee en premier, puis les alternatives du Backend. */
  solutions = computed(() => {
    const r = this.resultat();
    return r?.solutionRecommandee ? [r.solutionRecommandee, ...r.alternatives] : [];
  });

  typeSolutionLabel = typeSolutionLabel;

  ngOnInit(): void {
    this.lieuService.lieuParId(Number(this.route.snapshot.paramMap.get('id'))).subscribe({
      next: l => this.lieu.set(l),
      error: err => this.erreur.set(err?.status === 404
        ? 'Ce lieu n\'existe pas.'
        : 'Impossible de charger le lieu.')
    });
  }

  optimiser(l: Lieu, s: Saisie): void {
    this.resultat.set(null);
    const probleme = this.verifier(s);
    this.message.set(probleme);
    if (probleme) { return; }

    const demande: OptimisationTransportRequest = {
      villeDepart: s.villeDepart.trim(),
      villeDestination: s.villeDestination.trim(),
      nombrePersonnes: Number(s.personnes),
      departMin: s.departMin,
      arriveeMax: s.arriveeMax,
      retourLocation: s.retourLocation,
      dureeTrajetVoitureMinutes: Number(s.duree),
      budget: Number(s.budget),
      nombreConducteursDisponibles: Number(s.conducteurs),
      preference: s.preference as PreferenceTransport,
      autoriserSeparationGroupe: s.separation
    };

    this.envoi.set(true);
    this.lieuService.optimiserTransport(l.id, demande).subscribe({
      next: r => { this.envoi.set(false); this.resultat.set(r); },
      error: err => {
        this.envoi.set(false);
        this.message.set(err?.status >= 500
          ? 'La comparaison n\'a pas abouti : le service Covoiturage ou Location est peut-etre indisponible. Reessaie dans un instant.'
          : messageErreurHttp(err, 'Recherche refusee.'));
      }
    });
  }

  /** Validations cote client (le Backend revalide tout) : renvoie le premier probleme, sinon null. */
  private verifier(s: Saisie): string | null {
    const personnes = Number(s.personnes);
    const conducteurs = Number(s.conducteurs);
    const duree = Number(s.duree);

    if (!s.villeDepart.trim() || !s.villeDestination.trim()) {
      return 'Villes de depart et de destination obligatoires.';
    }
    if (!Number.isInteger(personnes) || personnes < 1) {
      return 'Nombre de personnes invalide (au moins 1).';
    }
    if (!s.conducteurs || !Number.isInteger(conducteurs) || conducteurs < 0 || conducteurs > personnes) {
      return 'Nombre de conducteurs invalide (entre 0 et le nombre de personnes).';
    }
    if (!s.departMin || !s.arriveeMax || !s.retourLocation) {
      return 'Les trois dates sont obligatoires.';
    }
    if (new Date(s.departMin) <= new Date()) {
      return 'Le depart doit etre dans le futur.';
    }
    if (s.arriveeMax <= s.departMin) {
      return 'L\'arrivee doit etre apres le depart.';
    }
    if (s.retourLocation <= s.arriveeMax) {
      return 'Le retour de la voiture doit etre apres l\'arrivee.';
    }
    if (!Number.isInteger(duree) || duree < 1) {
      return 'Duree du trajet invalide (au moins 1 minute).';
    }
    if (!s.budget || isNaN(Number(s.budget)) || Number(s.budget) < 0) {
      return 'Budget invalide (positif ou nul).';
    }
    return null;
  }
}
