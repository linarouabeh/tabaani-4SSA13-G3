/**
 * Modeles TypeScript du microservice Lieux & Decouverte (port 8080).
 * Les champs reproduisent exactement le JSON produit par le Backend :
 * les entites sont serialisees directement (pas de DTO).
 */

export interface Categorie {
  id: number;
  nom: string;
  description?: string | null;
}

export interface Tag {
  id: number;
  nom: string;
}

export interface Lieu {
  id: number;
  nom: string;
  description?: string | null;
  adresse?: string | null;
  latitude: number;
  longitude: number;
  categorie: Categorie;
  tags: Tag[];
}

/** Corps de POST /api/categories. */
export interface CategorieCreate {
  nom: string;
  description?: string;
}

/** Donnees de POST et PUT /api/lieux : les relations sont envoyees par identifiant. */
export interface LieuPayload {
  nom: string;
  description?: string;
  adresse?: string;
  latitude: number;
  longitude: number;
  categorieId: number;
  tagIds: number[];
}

/** Images "voyage" du template Tabaani (jamais les meubles Furnics). */
const IMAGES_LIEU = [
  'roadtrips.jpg',
  'sorties.jpg',
  'sortie_peda.jpg',
  'tout_voyage.jpg',
  'main1.jpg',
  'main2.jpg',
  'banner-image1.jpg',
  'banner-image2.jpg'
];

/** Image d'illustration associee a un lieu quand aucune photo n'est disponible. */
export function imageForLieu(l: Lieu): string {
  return `assets/images/${IMAGES_LIEU[l.id % IMAGES_LIEU.length]}`;
}

/* ---------- Photos : /api/lieux/{lieuId}/photos ---------- */

export interface Photo {
  id: number;
  url: string;
  legende?: string | null;
}

/** Corps de POST et PUT des photos. */
export interface PhotoPayload {
  url: string;
  legende?: string;
}

/* ---------- Avis : /api/lieux/{lieuId}/avis ---------- */

export interface Avis {
  id: number;
  note: number;
  commentaire: string;
  auteurId: string;
  dateCreation: string;
}

/** Corps de PUT : l'auteur et la date ne sont pas modifiables. */
export interface AvisModification {
  note: number;
  commentaire: string;
}

/** Corps de POST : la date est fixee par le Backend. */
export interface AvisCreate extends AvisModification {
  auteurId: string;
}
