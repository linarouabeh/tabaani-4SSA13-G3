import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../auth/auth.service';
import { Vehicule } from '../../models/location';
import { LocationService } from '../../services/location.service';

@Component({
  selector: 'app-vehicule-list',
  imports: [RouterLink],
  templateUrl: './vehicule-list.html',
})
export class VehiculeList implements OnInit {
  private service = inject(LocationService);
  readonly authService = inject(AuthService);

  vehicules = signal<Vehicule[]>([]);
  message = signal('');

  ngOnInit(): void {
    this.chercher('');
  }

  chercher(ville: string): void {
    this.service.vehicules(ville.trim()).subscribe({
      next: (v) => this.vehicules.set(v),
      error: () => this.message.set('Service Location indisponible.'),
    });
  }

  reserver(v: Vehicule, debut: string, fin: string): void {
    if (!debut || !fin) {
      this.message.set('Choisissez les dates de début et de fin.');
      return;
    }

    this.service.reserver(v.id, debut, fin).subscribe({
      next: (r) => this.message.set(`Réservation n°${r.id} enregistrée (${r.totalAmount} TND).`),
      error: (e) => this.message.set(e?.error?.detail ?? 'Réservation refusée.'),
    });
  }

  ajouter(make: string, model: string, plaque: string, ville: string, places: string, prix: string, caution: string): void {
    this.service
      .ajouter({
        make,
        model,
        registrationNumber: plaque,
        city: ville,
        seatingCapacity: Number(places),
        pricePerDay: Number(prix),
        depositAmount: Number(caution),
      })
      .subscribe({
        next: () => {
          this.message.set('Véhicule ajouté.');
          this.chercher('');
        },
        error: (e) => this.message.set(e?.error?.detail ?? 'Ajout refusé.'),
      });
  }
}
