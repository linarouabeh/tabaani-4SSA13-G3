import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { Notification } from '../../models/location';
import { LocationService } from '../../services/location.service';

@Component({
  selector: 'app-notification-list',
  imports: [DatePipe],
  templateUrl: './notification-list.html',
})
export class NotificationList implements OnInit {
  private service = inject(LocationService);

  notifications = signal<Notification[]>([]);
  erreur = signal('');

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.service.notifications().subscribe({
      next: (page) => this.notifications.set(page.items),
      error: () => this.erreur.set('Service de notifications indisponible.'),
    });
  }

  lire(id: number): void {
    this.service.marquerLue(id).subscribe({
      next: () => this.charger(),
      error: () => this.erreur.set('Action refusée.'),
    });
  }
}
