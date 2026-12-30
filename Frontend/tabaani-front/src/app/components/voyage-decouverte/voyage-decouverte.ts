import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { forkJoin, map } from 'rxjs';
import { ExternalApisService, InfoLieu } from '../../services/external-apis.service';
import { PointCarte } from '../voyage-map/voyage-map';

/** Description des lieux de l'itineraire (Wikipedia). */
@Component({
  selector: 'app-voyage-decouverte',
  templateUrl: './voyage-decouverte.html',
  styleUrl: './voyage-decouverte.css'
})
export class VoyageDecouverte {

  points = input<PointCarte[]>([]);

  private api = inject(ExternalApisService);
  lieux = signal<{ nom: string; info: InfoLieu | null }[]>([]);
  chargement = signal(false);

  constructor() {
    effect(() => {
      const pts = this.points();
      untracked(() => this.charger(pts));
    });
  }

  private charger(points: PointCarte[]): void {
    const noms = [...new Set([...points].sort((a, b) => a.ordre - b.ordre).map(p => p.nom))];
    if (!noms.length) {
      this.lieux.set([]);
      return;
    }
    this.chargement.set(true);
    forkJoin(noms.map(nom => this.api.wikipedia(nom).pipe(map(info => ({ nom, info })))))
      .subscribe(r => {
        this.lieux.set(r);
        this.chargement.set(false);
      });
  }
}
