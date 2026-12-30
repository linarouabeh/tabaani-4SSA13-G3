import { AfterViewInit, Component, ElementRef, OnDestroy, effect, inject, input, output, viewChild } from '@angular/core';
import { Subscription } from 'rxjs';
import * as L from 'leaflet';
import { ExternalApisService } from '../../services/external-apis.service';

export interface PointCarte {
  nom: string;
  lat: number;
  lon: number;
  ordre: number;
  date?: string;     // yyyy-MM-dd (pour la meteo)
}

/**
 * Carte OpenStreetMap (Leaflet) avec les etapes numerotees.
 * Le trace suit la vraie route (OSRM) ; en pointilles si OSRM ne repond pas.
 */
@Component({
  selector: 'app-voyage-map',
  template: `<div #carte class="tb-map"></div>`,
  styles: [`.tb-map { height: 420px; border-radius: 20px; overflow: hidden; z-index: 0; }`]
})
export class VoyageMap implements AfterViewInit, OnDestroy {

  points = input<PointCarte[]>([]);
  /** Distance et duree reelles par la route (null si indisponible). */
  routeCalculee = output<{ km: number; minutes: number } | null>();

  private api = inject(ExternalApisService);
  private conteneur = viewChild.required<ElementRef<HTMLDivElement>>('carte');
  private map?: L.Map;
  private calque = L.layerGroup();
  private routeSub?: Subscription;

  constructor() {
    effect(() => {
      const pts = this.points();
      if (this.map) this.dessiner(pts);
    });
  }

  ngAfterViewInit(): void {
    this.map = L.map(this.conteneur().nativeElement, { scrollWheelZoom: false })
      .setView([34.5, 9.5], 6);
    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 18,
      attribution: '&copy; contributeurs OpenStreetMap'
    }).addTo(this.map);
    this.calque.addTo(this.map);
    this.dessiner(this.points());
  }

  ngOnDestroy(): void {
    this.routeSub?.unsubscribe();
    this.map?.remove();
  }

  private dessiner(points: PointCarte[]): void {
    if (!this.map) return;
    this.routeSub?.unsubscribe();
    this.calque.clearLayers();
    if (!points.length) {
      this.routeCalculee.emit(null);
      return;
    }

    const tries = [...points].sort((a, b) => a.ordre - b.ordre);
    const coords = tries.map(p => L.latLng(p.lat, p.lon));

    tries.forEach((p, i) => {
      L.marker(coords[i], {
        icon: L.divIcon({ className: 'tb-marker', html: `<span>${i + 1}</span>`, iconSize: [32, 32], iconAnchor: [16, 16] }),
        zIndexOffset: 1000
      })
        .bindPopup(`<strong>${i + 1}. ${this.echapper(p.nom)}</strong>`)
        .addTo(this.calque);
    });

    this.map.fitBounds(L.latLngBounds(coords), { padding: [40, 40], maxZoom: 12 });
    setTimeout(() => this.map?.invalidateSize(), 0);

    if (coords.length < 2) {
      this.routeCalculee.emit(null);
      return;
    }

    // Trace provisoire en pointilles, remplace par la vraie route quand OSRM repond
    const provisoire = L.polyline(coords, { color: '#787d62', weight: 3, dashArray: '8 8' }).addTo(this.calque);
    this.routeSub = this.api.route(tries.map(p => [p.lat, p.lon] as [number, number])).subscribe(route => {
      if (!route) {
        this.routeCalculee.emit(null);
        return;
      }
      this.calque.removeLayer(provisoire);
      L.polyline(route.coords, { color: '#787d62', weight: 5, opacity: 0.9 }).addTo(this.calque);
      this.routeCalculee.emit({ km: route.km, minutes: route.minutes });
    });
  }

  private echapper(texte: string): string {
    const div = document.createElement('div');
    div.textContent = texte;
    return div.innerHTML;
  }
}
