/**
 * F4 - Gestion des fermetures temporaires des lieux.
 */

export interface FermetureLieuRequest {
  dateDebut: string;
  dateFin: string;
  motif: string;
}

/**
 * Réponse du backend après la déclaration
 * ou la consultation d'une fermeture.
 */
export interface FermetureLieuResponse {
  id: number;
  lieuId: number;
  nomLieu: string;
  dateDebut: string;
  dateFin: string;
  motif: string;
}

/**
 * Résultat de la vérification de disponibilité.
 */
export interface DisponibiliteLieuResponse {
  lieuId: number;
  nomLieu: string;
  debut: string;
  fin: string;
  disponible: boolean;
  message: string;
}
