import { Component, signal } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';

@Component({
  selector: 'app-navbar',
  imports: [RouterLink, RouterLinkActive],
  templateUrl: './navbar.html'
})
export class Navbar {

  /** Sous-menu Voyages ouvert (clic sur la fleche, surtout utile sur mobile). */
  voyagesOuvert = signal(false);

  toggleVoyages(): void {
    this.voyagesOuvert.update(v => !v);
  }

  /** Ferme le sous-menu apres un clic sur un lien. */
  fermer(event: Event): void {
    this.voyagesOuvert.set(false);
    (event.currentTarget as HTMLElement).blur();
  }
}