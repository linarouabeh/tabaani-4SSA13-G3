export interface Etape {
  id: number;
  nom: string;
  description?: string;
  adresse?: string;
  ordre: number;
  dateArrivee?: string;
  dateDepart?: string;
}

export interface Participation {
  id: number;
  utilisateurId: number;
  dateInscription: string;
  statut: string;           // INSCRIT, CONFIRME, ANNULE
}

export interface Voyage {
  id: number;
  titre: string;
  description?: string;
  destination: string;
  dateDepart: string;
  dateRetour: string;
  nombrePlaces: number;
  prix: number;
  type: string;             // ROADTRIP, SORTIE_PEDAGOGIQUE
  statut: string;           // BROUILLON, PUBLIE, ANNULE
  organisateurId: number;
  dateCreation?: string;
  etapes?: Etape[];
  participations?: Participation[];
}

/** Image du template choisie selon l'id (le backend ne stocke pas encore d'images). */
export function imageFor(v: Voyage): string {
  return `assets/images/product-item${(v.id % 8) + 1}.jpg`;
}

export function typeLabel(type: string): string {
  return type === 'SORTIE_PEDAGOGIQUE' ? 'Sortie pedagogique' : 'Roadtrip';
}

export function placesRestantes(v: Voyage): number {
  const occupees = (v.participations ?? []).filter(p => p.statut !== 'ANNULE').length;
  return v.nombrePlaces - occupees;
}
