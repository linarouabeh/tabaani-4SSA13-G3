/**
 * Modeles TypeScript de POST /api/lieux/{lieuId}/optimisation-transport.
 * Les champs reproduisent exactement les DTO du Backend Lieux & Decouverte.
 */

export type PreferenceTransport = 'ECONOMIQUE' | 'PLUS_RAPIDE' | 'GROUPE_ENSEMBLE' | 'MOINS_DE_VEHICULES';

export interface OptimisationTransportRequest {
  villeDepart: string;
  villeDestination: string;
  nombrePersonnes: number;
  departMin: string;
  arriveeMax: string;
  retourLocation: string;
  dureeTrajetVoitureMinutes: number;
  budget: number;
  nombreConducteursDisponibles: number;
  preference: PreferenceTransport;
  autoriserSeparationGroupe: boolean;
}

export interface OptionTransport {
  offreId: number;
  typeTransport: 'COVOITURAGE' | 'LOCATION';
  description: string;
  capacite: number;
  personnesAffectees: number;
  cout: number;
  caution: number;
  heureDepart: string;
  heureArrivee: string;
}

export interface SolutionTransport {
  typeSolution: 'COVOITURAGE' | 'LOCATION' | 'MIXTE';
  options: OptionTransport[];
  nombreVehicules: number;
  nombrePersonnes: number;
  coutTotal: number;
  coutParPersonne: number;
  cautionTotale: number;
  heureArrivee: string;
  justification: string;
}

export interface OptimisationTransportResponse {
  lieuId: number;
  nomLieu: string;
  villeDepart: string;
  villeDestination: string;
  nombrePersonnes: number;
  preference: PreferenceTransport;
  solutionTrouvee: boolean;
  solutionRecommandee: SolutionTransport | null;
  alternatives: SolutionTransport[];
  economieRealisee: number;
  referenceComparaison: string;
  resultatPartiel: boolean;
  avertissements: string[];
  message: string;
}

export function typeSolutionLabel(type: SolutionTransport['typeSolution']): string {
  switch (type) {
    case 'COVOITURAGE': return 'Covoiturage';
    case 'LOCATION': return 'Location de voiture';
    case 'MIXTE': return 'Covoiturage et location';
  }
}
