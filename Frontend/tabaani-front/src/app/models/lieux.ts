export interface LieuTag {
  id: number;
  nom: string;
}

export interface LieuCategorie {
  id: number;
  nom: string;
  description: string;
}

export interface Lieu {
  id: number;
  nom: string;
  adresse: string;
  description: string;
  latitude: number;
  longitude: number;
  categorie: LieuCategorie;
  tags: LieuTag[];
}

export interface LieuResponse {
  value: Lieu[];
  Count: number;
}

const IMAGES_LIEU = [
  'roadtrips.jpg',
  'sorties.jpg',
  'sortie_peda.jpg',
  'tout_voyage.jpg',
  'main1.jpg',
  'main2.jpg'
];

export function imageForLieu(lieu: Lieu): string {
  return `/assets/images/${IMAGES_LIEU[lieu.id % IMAGES_LIEU.length]}`;
}