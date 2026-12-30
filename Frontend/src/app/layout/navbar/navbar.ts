import { Component, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { AuthService } from '../../auth/auth.service';

@Component({
  selector: 'app-navbar',
  imports: [RouterLink, RouterLinkActive],
  templateUrl: './navbar.html'
})
export class Navbar {
  readonly auth = inject(AuthService);

  /** Sous-menu Voyages ouvert (clic sur la fleche, surtout utile sur mobile). */
  voyagesOuvert = signal(false);

  toggleVoyages(): void {
    this.voyagesOuvert.update(v => !v);
  }

  /** Sous-menu Covoiturage ouvert (clic sur la fleche, surtout utile sur mobile). */
  covoiturageOuvert = signal(false);

  toggleCovoiturage(): void {
    this.covoiturageOuvert.update(v => !v);
  }

  /** Ferme les sous-menus apres un clic sur un lien. */
  fermer(event: Event): void {
    this.voyagesOuvert.set(false);
    this.covoiturageOuvert.set(false);
    (event.currentTarget as HTMLElement).blur();
  }
}