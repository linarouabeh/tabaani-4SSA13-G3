import { Injectable, signal } from '@angular/core';
import { PassagerProfil } from '../models/passager';

/**
 * Profils nominatifs predefinis pour les tests locaux : chacun est associe a
 * un identifiant de test existant du Backend. Les identifiants ne sont jamais
 * affiches dans l'interface ; seuls les noms apparaissent. Aucun identifiant
 * n'est deduit d'un nom : la resolution echoue proprement si le nom saisi ne
 * correspond a aucun profil connu.
 */
const PROFILS_TEST: PassagerProfil[] = [
  { utilisateurId: 42, prenom: 'Yasmine', nom: 'Ben Salah' },
  { utilisateurId: 43, prenom: 'Ahmed', nom: 'Trabelsi' },
  { utilisateurId: 44, prenom: 'Nour', nom: 'Gharbi' },
  { utilisateurId: 45, prenom: 'Mariem', nom: 'Sassi' }
];

const CLE_STOCKAGE = 'tabaani_profils_passagers';

@Injectable({ providedIn: 'root' })
export class PassagerProfilService {

  private profils = signal<PassagerProfil[]>(this.composer());

  liste(): PassagerProfil[] {
    return this.profils();
  }

  /** Profil correspondant a un identifiant utilisateur (conducteur, passager). */
  parId(utilisateurId?: number | null): PassagerProfil | null {
    if (utilisateurId === null || utilisateurId === undefined) { return null; }
    return this.profils().find(p => p.utilisateurId === utilisateurId) ?? null;
  }

  /** Nom complet connu pour un identifiant, sinon null (libelle neutre a afficher). */
  nomComplet(utilisateurId?: number | null): string | null {
    const profil = this.parId(utilisateurId);
    return profil ? profil.prenom + ' ' + profil.nom : null;
  }

  /**
   * Resout un profil par nom + prenom (comparaison insensible a la casse).
   * Retourne null si aucun profil ne correspond : aucune reservation n'est
   * envoyee au Backend dans ce cas.
   */
  trouver(nom: string, prenom: string): PassagerProfil | null {
    const n = (nom ?? '').trim().toLowerCase();
    const p = (prenom ?? '').trim().toLowerCase();
    if (!n || !p) { return null; }
    return this.profils().find(
      x => x.nom.toLowerCase() === n && x.prenom.toLowerCase() === p
    ) ?? null;
  }

  /** Noms de test affichables dans les messages d'aide (jamais les identifiants). */
  nomsTest(): string {
    return PROFILS_TEST.map(p => p.prenom + ' ' + p.nom).join(', ');
  }

  /** Profils predefinis, completes par d'eventuels profils deja stockes localement. */
  private composer(): PassagerProfil[] {
    const stockes = this.relire();
    const idsStockes = new Set(stockes.map(p => p.utilisateurId));
    return [...PROFILS_TEST.filter(p => !idsStockes.has(p.utilisateurId)), ...stockes];
  }

  private relire(): PassagerProfil[] {
    try {
      const brut = localStorage.getItem(CLE_STOCKAGE);
      return brut ? (JSON.parse(brut) as PassagerProfil[]) : [];
    } catch {
      return [];
    }
  }
}
