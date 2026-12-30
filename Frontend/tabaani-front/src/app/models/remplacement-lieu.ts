/**
 * F4 - Remplacement intelligent d'un lieu fermé.
 * Communication avec Voyages et Covoiturage.
 */

/**
 * Informations d'accès à un lieu alternatif.
 */
export interface AccesLieu {
  lieuId: number;
  villeDestination: string;
  trajetArriveeVersLieuMinutes: number;
  trajetVersEtapeSuivanteMinutes: number;
}

/**
 * Correspond à RemplacementLieuRequest.java.
 */
export interface RemplacementLieuRequest {
  voyageId: number;
  etapePrecedenteId: number;
  etapeConcerneeId: number;
  etapeSuivanteId: number;

  villeDepart: string;

  nombrePersonnes: number;
  dureeVisiteMinutes: number;
  budgetTransport: number;

  accesLieux: AccesLieu[];
}

/**
 * Correspond à AlternativeLieuDto.java.
 */
export interface AlternativeLieuDto {
  // Informations du lieu
  lieuId: number;
  nomLieu: string;
  adresse: string | null;
  categorie: string;

  // Informations du covoiturage
  trajetId: number;
  villeDepart: string;
  villeDestination: string;

  dateDepart: string;
  dateArrivee: string;

  placesDisponibles: number;
  prixParPlace: number;
  coutTotalTransport: number;

  // Organisation de la visite
  debutVisite: string;
  finVisite: string;
  arriveeEtapeSuivante: string;

  // Critères de classement
  margeMinutes: number;
  distanceLieuInitialKm: number;
  nombreTagsCommuns: number;
}

/**
 * Correspond à RemplacementLieuResponse.java.
 */
export interface RemplacementLieuResponse {
  voyageId: number;

  lieuInitialId: number;
  nomLieuInitial: string;

  lieuFerme: boolean;
  remplacementTrouve: boolean;

  debutCreneau: string;
  finCreneau: string;

  minutesDisponibles: number;
  nombreAlternatives: number;

  meilleureAlternative: AlternativeLieuDto | null;

  alternatives: AlternativeLieuDto[];

  message: string;
}
