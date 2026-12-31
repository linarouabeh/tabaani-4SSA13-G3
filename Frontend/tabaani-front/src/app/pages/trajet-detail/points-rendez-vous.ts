import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { PointRendezVous } from '../../models/covoiturage';
import { CovoiturageService } from '../../services/covoiturage.service';

@Component({
  selector: 'app-points-rendez-vous',
  templateUrl: './points-rendez-vous.html',
  styleUrl: './points-rendez-vous.css'
})
export class PointsRendezVous {
  private service = inject(CovoiturageService);
  readonly trajetId = input.required<number>();
  readonly position = signal<GeolocationCoordinates | null>(null);
  readonly localisation = signal(false);
  readonly recherche = signal(false);
  readonly erreur = signal('');
  readonly resultats = signal<PointRendezVous[] | null>(null);
  private readonly fin = takeUntilDestroyed<PointRendezVous[]>();

  reinitialiser(): void {
    this.erreur.set('');
    this.resultats.set(null);
  }

  localiser(): void {
    this.reinitialiser();
    this.position.set(null);
    if (!navigator.geolocation) {
      this.erreur.set('Géolocalisation indisponible. Utilisez un navigateur compatible sur HTTPS ou localhost.');
      return;
    }
    this.localisation.set(true);
    navigator.geolocation.getCurrentPosition(
      ({ coords }) => {
        this.position.set(coords);
        this.localisation.set(false);
      },
      erreur => {
        this.localisation.set(false);
        this.erreur.set(erreur.code === 1
          ? 'Localisation refusée. Autorisez ce site à accéder à votre position dans le navigateur, puis réessayez.'
          : 'Impossible de déterminer votre position. Vérifiez la localisation de votre appareil et réessayez.');
      },
      { timeout: 12000, enableHighAccuracy: true }
    );
  }

  chercher(rayon: string): void {
    const position = this.position();
    if (!position || this.recherche()) return;
    this.reinitialiser();
    this.recherche.set(true);
    this.service.pointsRendezVous(this.trajetId(), position.latitude, position.longitude, Number(rayon))
      .pipe(this.fin)
      .subscribe({
        next: points => {
          this.resultats.set(points ?? []);
          this.recherche.set(false);
        },
        error: (e: HttpErrorResponse) => {
          this.recherche.set(false);
          this.erreur.set(e.status === 401 ? 'Session expirée. Reconnectez-vous pour rechercher des lieux.'
            : e.status === 403 ? 'Votre compte ne peut pas consulter les lieux.'
            : e.status === 503 ? 'Le service Lieux est momentanément indisponible.'
            : e.status === 404 ? 'Ce trajet est introuvable.'
            : e.status === 400 ? 'Position ou rayon non valide. Relancez la localisation et vérifiez le rayon.'
            : 'Recherche indisponible. Vérifiez votre connexion ou réessayez dans quelques instants.');
        }
      });
  }
}
