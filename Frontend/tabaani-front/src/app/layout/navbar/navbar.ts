import { Component, signal, inject, computed } from '@angular/core';

import { RouterLink, RouterLinkActive } from '@angular/router';

import { AuthService } from '../../auth/auth.service';

@Component({
  selector: 'app-navbar',
  imports: [RouterLink, RouterLinkActive],
  templateUrl: './navbar.html',
})
export class Navbar {
  readonly authService = inject(AuthService);

  readonly roleLabel = computed(() => {
    if (this.authService.isAdmin()) {
      return 'ADMIN';
    }

    if (this.authService.isUser()) {
      return 'USER';
    }

    return '';
  });

  readonly authError = signal('');

  /** Sous-menu Voyages. */
  voyagesOuvert = signal(false);

  toggleVoyages(): void {
    this.voyagesOuvert.update((v) => !v);
  }

  /** Sous-menu Covoiturage. */
  covoiturageOuvert = signal(false);

  toggleCovoiturage(): void {
    this.covoiturageOuvert.update((v) => !v);
  }

  /** Sous-menu Lieux. */
  lieuxOuvert = signal(false);

  toggleLieux(): void {
    this.lieuxOuvert.update((v) => !v);
  }

  /** Ferme les sous-menus après un clic. */
  fermer(event: Event): void {
    this.voyagesOuvert.set(false);
    this.covoiturageOuvert.set(false);
    this.lieuxOuvert.set(false);

    (event.currentTarget as HTMLElement).blur();
  }

  /** Connexion via Keycloak. */
  async login(): Promise<void> {
    this.authError.set('');

    try {
      await this.authService.login();
    } catch {
      this.authError.set('Connexion impossible. Réessayez.');
    }
  }

  /** Déconnexion via Keycloak. */
  async logout(): Promise<void> {
    this.authError.set('');

    try {
      await this.authService.logout();
    } catch {
      this.authError.set('Déconnexion impossible. Réessayez.');
    }
  }
}
