import { Injectable, computed, signal } from '@angular/core';

const CLE = 'tabaani.utilisateurId';

/**
 * Utilisateur connecte (temporaire, en attendant Keycloak).
 * null = personne n'est connecte.
 */
@Injectable({ providedIn: 'root' })
export class CurrentUserService {

  readonly id = signal<number | null>(this.lire());
  readonly estConnecte = computed(() => this.id() !== null);

  connecter(id: number): void {
    if (!id || id < 1) return;
    this.id.set(id);
    try { localStorage.setItem(CLE, String(id)); } catch { /* stockage indisponible */ }
  }

  deconnecter(): void {
    this.id.set(null);
    try { localStorage.removeItem(CLE); } catch { /* stockage indisponible */ }
  }

  private lire(): number | null {
    try {
      const v = Number(localStorage.getItem(CLE));
      return v > 0 ? v : null;
    } catch {
      return null;
    }
  }
}