/**
 * Modeles TypeScript du microservice Covoiturage (port 8082).
 * Les champs reproduisent exactement le JSON produit par le Backend :
 * les entites sont serialisees directement (pas de DTO) et exposent
 * les identifiants de relation (conducteurId, trajetId) en lecture seule.
 */

export type StatutTrajet = 'PROGRAMME' | 'COMPLET' | 'ANNULE' | 'TERMINE';

export type StatutReservation = 'EN_ATTENTE' | 'CONFIRMEE' | 'ANNULEE';

export interface Conducteur {
  id: number;
  utilisateurId: number;
  numeroPermis: string;
  verifie: boolean;
}

export interface Trajet {
  id: number;
  conducteurId?: number;
  conducteur?: Conducteur;
  depart: string;
  destination: string;
  dateDepart: string;
  dateArriveeEstimee: string | null;
  placesDisponibles: number;
  prixParPlace: number;
  statut: StatutTrajet;
}

export interface PointRendezVous {
  lieuId: number;
  nom: string;
  adresse: string | null;
  latitude: number;
  longitude: number;
  categorie: string | null;
  distanceMetres: number;
  recommande: boolean;
}

export interface ReservationTrajet {
  id: number;
  trajetId?: number;
  trajet?: Trajet;
  passagerId: number;
  statut: StatutReservation;
  dateReservation: string;
}

export interface EvaluationTrajet {
  id: number;
  trajetId?: number;
  trajet?: Trajet;
  auteurId: number;
  note: number;
  commentaire?: string;
  dateEvaluation: string;
}

/** Corps de POST /api/trajets : la relation conducteur est envoyee via {"conducteur":{"id":...}}. */
export interface TrajetCreate {
  conducteurId: number;
  depart: string;
  destination: string;
  dateDepart: string;
  placesDisponibles: number;
  dateArriveeEstimee: string;
  prixParPlace: number;
  statut?: StatutTrajet;
}

/** Corps de POST /api/reservations : la relation trajet est envoyee via {"trajet":{"id":...}}. */
export interface ReservationCreate {
  trajetId: number;
  passagerId: number;
  statut?: StatutReservation;
}

/** Corps de POST /api/evaluations. */
export interface EvaluationCreate {
  trajetId: number;
  auteurId: number;
  note: number;
  commentaire?: string;
}

/** Images "voyage" du template Tabaani (jamais les meubles Furnics). */
const IMAGES_VOYAGE = [
  'roadtrips.jpg',
  'sorties.jpg',
  'sortie_peda.jpg',
  'tout_voyage.jpg',
  'main1.jpg',
  'main2.jpg',
  'banner-image1.jpg',
  'banner-image2.jpg'
];

/** Image de carte associee a un trajet (le Backend ne stocke pas d'images). */
export function imageForTrajet(t: Trajet): string {
  return `assets/images/${IMAGES_VOYAGE[t.id % IMAGES_VOYAGE.length]}`;
}

export function statutTrajetLabel(statut: StatutTrajet): string {
  switch (statut) {
    case 'PROGRAMME': return 'Programme';
    case 'COMPLET': return 'Complet';
    case 'ANNULE': return 'Annule';
    case 'TERMINE': return 'Termine';
  }
}

export function libellePlaces(nombre: number): string {
  return `${nombre} ${nombre === 1 ? 'place disponible' : 'places disponibles'}`;
}

export function libellePrix(prix: number): string {
  return prix === 0 ? 'Gratuit' : `${prix.toLocaleString('fr-FR', { maximumFractionDigits: 2 })} TND`;
}

export function statutReservationLabel(statut: StatutReservation): string {
  switch (statut) {
    case 'EN_ATTENTE': return 'En attente';
    case 'CONFIRMEE': return 'Confirmee';
    case 'ANNULEE': return 'Annulee';
  }
}

/** Mappe une erreur HTTP du Backend en message francais comprehensible. */
export function messageErreurHttp(err: any, defaut: string): string {
  const statut = err?.status;
  if (statut === 0) {
    return 'Service momentanement indisponible. Reessaie dans un instant.';
  }
  if (statut === 400) {
    return 'Donnees invalides : verifie les champs du formulaire.';
  }
  if (statut === 404) {
    return 'Ressource introuvable (identifiant inexistant).';
  }
  if (statut === 409) {
    return defaut;
  }
  return 'Erreur inattendue lors de l\'appel au Backend.';
}
