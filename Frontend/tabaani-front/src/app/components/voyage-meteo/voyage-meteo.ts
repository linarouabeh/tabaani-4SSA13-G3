import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { DatePipe } from '@angular/common';
import { forkJoin, map } from 'rxjs';
import { ExternalApisService, MeteoJour, meteoInfo } from '../../services/external-apis.service';
import { PointCarte } from '../voyage-map/voyage-map';

/** Meteo (Open-Meteo) a chaque etape, le jour ou on y passe. */
@Component({
  selector: 'app-voyage-meteo',
  imports: [DatePipe],
  templateUrl: './voyage-meteo.html',
  styleUrl: './voyage-meteo.css'
})
export class VoyageMeteo {

  points = input<PointCarte[]>([]);

  private api = inject(ExternalApisService);
  lignes = signal<{ point: PointCarte; meteo: MeteoJour | null }[]>([]);
  chargement = signal(false);
  meteoInfo = meteoInfo;

  constructor() {
    effect(() => {
      const pts = this.points();
      untracked(() => this.charger(pts));
    });
  }

  private charger(points: PointCarte[]): void {
    const avecDate = [...points].filter(p => !!p.date).sort((a, b) => a.ordre - b.ordre);
    if (!avecDate.length) {
      this.lignes.set([]);
      return;
    }
    this.chargement.set(true);
    forkJoin(avecDate.map(p => this.api.meteo(p.lat, p.lon, p.date!).pipe(map(m => ({ point: p, meteo: m })))))
      .subscribe(r => {
        this.lignes.set(r);
        this.chargement.set(false);
      });
  }
}
