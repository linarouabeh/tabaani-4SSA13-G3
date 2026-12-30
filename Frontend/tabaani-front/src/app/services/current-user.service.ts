import { Injectable, computed, inject } from '@angular/core';
import { AuthService } from '../auth/auth.service';

/**
 * Utilisateur connecte, fourni par Keycloak (via AuthService).
 * Les voyages stockent un identifiant numerique (organisateurId, utilisateurId) :
 * on associe donc chaque compte Keycloak a un nombre stable.
 * (A terme : c'est le microservice Utilisateurs qui fera cette correspondance.)
 */
@Injectable({ providedIn: 'root' })
export class CurrentUserService {

  private auth = inject(AuthService);

  /** Comptes de demonstration du realm "tabaani". */
  private static readonly COMPTES_CONNUS: Record<string, number> = {
    'demo-admin': 1,
    'demo-user': 2
  };

  readonly estConnecte = computed(() => this.auth.isAuthenticated());
  readonly nom = computed(() => this.auth.username());
  readonly estAdmin = computed(() => this.auth.isAdmin());

  readonly id = computed<number | null>(() =>
    this.estConnecte() ? CurrentUserService.identifiant(this.auth.username()) : null);

  /** Redirige vers la page de connexion Keycloak, puis revient sur la page actuelle. */
  connecter(): void {
    this.auth.login(window.location.href);
  }

  deconnecter(): void {
    this.auth.logout();
  }

  /** Identifiant numerique stable a partir du nom d'utilisateur Keycloak. */
  private static identifiant(username: string): number {
    const connu = CurrentUserService.COMPTES_CONNUS[username];
    if (connu) return connu;
    let h = 0;
    for (const c of username) {
      h = (h * 31 + c.charCodeAt(0)) | 0;
    }
    return 1000 + (Math.abs(h) % 1_000_000);
  }
}