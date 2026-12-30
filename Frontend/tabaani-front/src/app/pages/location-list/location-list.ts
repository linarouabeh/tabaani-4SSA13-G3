import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { AuthService } from '../../auth/auth.service';
import { Reservation } from '../../models/location';
import { LocationService } from '../../services/location.service';

@Component({
  selector: 'app-location-list',
  imports: [RouterLink, DatePipe],
  templateUrl: './location-list.html',
})
export class LocationList implements OnInit {
  readonly service = inject(LocationService);
  readonly authService = inject(AuthService);

  reservations = signal<Reservation[]>([]);
  message = signal('');

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.service.reservations().subscribe({
      next: (r) => this.reservations.set(r),
      error: () => this.message.set('Impossible de charger les locations.'),
    });
  }

  voirCaution(id: number): void {
    this.service.resume(id).subscribe({
      next: (r) => this.message.set(`Caution n°${id} : ${r.caution?.status ?? 'aucun paiement'}`),
      error: () => this.message.set('Orchestrateur indisponible.'),
    });
  }

  executer(action: Observable<unknown>): void {
    action.subscribe({
      next: () => {
        this.message.set('');
        this.charger();
      },
      error: (e) => this.message.set(e?.error?.detail ?? 'Action refusée.'),
    });
  }
}
