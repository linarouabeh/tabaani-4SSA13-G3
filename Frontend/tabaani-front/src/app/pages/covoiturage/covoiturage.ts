import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { CovoiturageService } from '../../services/covoiturage.service';
import { Trajet, imageForTrajet, statutTrajetLabel, libellePlaces, libellePrix } from '../../models/covoiturage';

@Component({
  selector: 'app-covoiturage',
  imports: [RouterLink, DatePipe],
  templateUrl: './covoiturage.html',
  styleUrl: './covoiturage.css'
})
export class Covoiturage implements OnInit {

  private covoiturageService = inject(CovoiturageService);
  private router = inject(Router);

  trajets = signal<Trajet[]>([]);
  chargement = signal(true);
  erreur = signal<string | null>(null);

  imageForTrajet = imageForTrajet;
  statutTrajetLabel = statutTrajetLabel;
  libellePlaces = libellePlaces;
  libellePrix = libellePrix;

  ngOnInit(): void {
    this.covoiturageService.listerTrajets().subscribe({
      next: data => {
        // Prochains trajets : on n'affiche que les trajets encore actifs
        // (ni termines, ni annules).
        const actifs = data.filter(t => t.statut === 'PROGRAMME' || t.statut === 'COMPLET');
        this.trajets.set(actifs.slice(0, 4));
        this.chargement.set(false);
      },
      error: err => {
        this.chargement.set(false);
        this.erreur.set(err?.status === 0
          ? 'Service momentanement indisponible. Reessaie dans un instant.'
          : 'Impossible de charger les trajets pour le moment.');
      }
    });
  }

  /** Recherche : navigue vers la liste avec les criteres saisis en queryParams. */
  rechercher(depart: string, destination: string, date: string): void {
    const queryParams: Record<string, string> = {};
    if (depart.trim()) { queryParams['depart'] = depart.trim(); }
    if (destination.trim()) { queryParams['destination'] = destination.trim(); }
    if (date) { queryParams['date'] = date; }
    this.router.navigate(['/covoiturage/trajets'], { queryParams });
  }
}
