export interface Etape {
  id: number;
  nom: string;
  description?: string;
  adresse?: string;
  ordre: number;
  lieuId?: number;
  dateArrivee?: string;
  dateDepart?: string;
}

export interface Participation {
  id: number;
  utilisateurId: number;
  dateInscription: string;
  // INSCRIT, CONFIRME, ANNULE, EN_ATTENTE, EXPIRE, REMBOURSEMENT_EN_ATTENTE, REMBOURSE
  statut: string;
  dateLimitePaiement?: string;
  montantPaye?: number;
  rembourse?: boolean;
}

export interface Voyage {
  id: number;
  titre: string;
  description?: string;
  imageUrl?: string;
  destination: string;
  dateDepart: string;
  dateRetour: string;
  nombrePlaces: number;
  prix: number;
  type: string;             // ROADTRIP, SORTIE_PEDAGOGIQUE
  statut: string;           // BROUILLON, PUBLIE, ANNULE, ANNULATION_EN_COURS, CLOTURE
  organisateurId: number;
  dateCreation?: string;
  etapes?: Etape[];
  participations?: Participation[];
}

export interface LieuDisponible {
  id: number;
  nom: string;
  adresse?: string;
  region?: string;
  latitude?: number;
  longitude?: number;
  categorie?: { id?: number; nom: string };
  prixEntree?: number;
  demo?: boolean;
}

// ===== Fonctionnalites avancees =====

export interface EtapePlanifiee {
  etapeId: number;
  nom: string;
  lieuId: number;
  ordre: number;
  arrivee: string;
  depart: string;
  distanceDepuisPrecedenteKm: number;
  depasseDateRetour: boolean;
}

export interface ItineraireResponse {
  voyageId: number;
  distanceAvantKm: number;
  distanceApresKm: number;
  gainKm: number;
  applique: boolean;
  donneesDemo: boolean;
  etapes: EtapePlanifiee[];
  avertissements: string[];
}

export interface SurpriseRequest {
  region: string;
  nombreJours: number;
  budgetMax: number;
  organisateurId?: number;
  dateDepart?: string;      // yyyy-MM-dd
  nombrePlaces?: number;
}

export interface SurpriseResponse {
  voyageId: number;
  titre: string;
  region: string;
  nombreJours: number;
  budgetMax: number;
  prixParPersonne: number;
  donneesDemo: boolean;
  jours: { jour: number; lieux: string[]; minutesVisiteEtTrajet: number }[];
}

export interface BudgetResponse {
  voyageId: number;
  participants: number;
  nombrePlaces: number;
  coutVehicules: number;
  coutMateriel: number;
  coutEntrees: number;
  coutTotal: number;
  coutVariableParPersonne: number;
  prixActuel: number;
  prixJusteParPersonne: number;
  seuilRentabilite: number | null;
  beneficeEstime: number;
  verdict: 'RENTABLE' | 'PRIX_TROP_BAS' | 'PAS_ASSEZ_DE_PARTICIPANTS';
  explication: string;
  donneesDemo: boolean;
}

export interface KitResponse {
  voyageId: number;
  participants: number;
  jours: number;
  terrains: string[];
  materiel: { nom: string; quantite: number; prixUnitaire: number; total: number }[];
  totalMateriel: number;
  vehicule: { modele: string; type: string; places: number; nombre: number;
              prixParJour: number; total: number; disponible: boolean } | null;
  totalVehicules: number;
  donneesDemo: boolean;
  avertissements: string[];
}

export interface SagaStatut {
  voyageId: number;
  statutVoyage: string;
  totalARembourser: number;
  rembourses: number;
  participationsEnAttenteDeRemboursement: number[];
}

// ===== Fonctions utilitaires =====

export function imageFor(v: Voyage): string {
  return v.imageUrl || 'assets/images/voyages/default.jpg';
}

export function typeLabel(type: string): string {
  return type === 'SORTIE_PEDAGOGIQUE' ? 'Sortie pedagogique' : 'Roadtrip';
}

/** Places restantes : seuls INSCRIT et CONFIRME occupent une place (pas la liste d'attente). */
export function placesRestantes(v: Voyage): number {
  const occupees = (v.participations ?? [])
    .filter(p => p.statut === 'INSCRIT' || p.statut === 'CONFIRME').length;
  return Math.max(v.nombrePlaces - occupees, 0);
}

export function statutParticipationLabel(statut: string): string {
  const labels: Record<string, string> = {
    INSCRIT: 'Inscrit (paiement en attente)',
    CONFIRME: 'Confirme',
    ANNULE: 'Annule',
    EN_ATTENTE: "Liste d'attente",
    EXPIRE: 'Paiement expire',
    REMBOURSEMENT_EN_ATTENTE: 'Remboursement en cours',
    REMBOURSE: 'Rembourse'
  };
  return labels[statut] ?? statut;
}