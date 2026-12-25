/**
 * F1 - Compatibilité d'un lieu avec un itinéraire.
 * Communication synchrone entre Lieux et Voyages.
 */

/**
 * Correspond au record Demande du backend.
 */
export interface CompatibiliteItineraireRequest {
  voyageId: number;
  etapePrecedenteId: number;
  etapeSuivanteId: number;
  dureeVisiteMinutes: number;
  trajetVersLieuMinutes: number;
  trajetVersEtapeSuivanteMinutes: number;
}

/**
 * Correspond au record Resultat du backend.
 */
export interface CompatibiliteItineraireResponse {
  lieuId: number;
  voyageId: number;
  compatible: boolean;
  minutesDisponibles: number;
  minutesNecessaires: number;
  minutesManquantes: number;
  debutVisitePropose: string | null;
  finVisitePropose: string | null;
}
