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

  /** Sous-menu Covoiturage ouvert (clic sur la fleche, surtout utile sur mobile). */
  covoiturageOuvert = signal(false);

  toggleCovoiturage(): void {
    this.covoiturageOuvert.update(v => !v);
  }

  /** Sous-menu Lieux ouvert (clic sur la fleche, surtout utile sur mobile). */
  lieuxOuvert = signal(false);

  toggleLieux(): void {
    this.lieuxOuvert.update(v => !v);
  }

  /** Ferme les sous-menus apres un clic sur un lien. */
  fermer(event: Event): void {
    this.voyagesOuvert.set(false);
    this.covoiturageOuvert.set(false);
    this.lieuxOuvert.set(false);
    (event.currentTarget as HTMLElement).blur();
  }
}