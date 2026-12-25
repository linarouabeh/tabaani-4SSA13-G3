// ==========================================
// F2 - Recommandation de matériel
// ==========================================

export interface MaterielDisponibleDto {
  id: number;
  name: string;
  pricePerDay: number;
  depositAmount: number | null;
}

// Demande envoyée au backend

export interface RecommandationMaterielRequest {
  motCle: string;
  quantite: number;
  debut: string;
  fin: string;
  budget: number;
}

// Réponse retournée par le backend

export interface RecommandationMaterielResponse {
  lieuId: number;
  nombreJours: number;
  quantiteDemandee: number;
  quantiteProposee: number;
  quantiteManquante: number;
  coutLocation: number;
  cautionTotale: number;
  articles: MaterielDisponibleDto[];
}
