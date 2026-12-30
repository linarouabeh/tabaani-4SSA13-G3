export interface Reclamation {
  id: number;
  titre: string;
  description: string;
  dateCreation: string | null;
  categorieId: number | null;
  statutId: number | null;
  utilisateurId: number | null;
  referenceType: string | null;
  referenceId: number | null;
}

export type ReclamationDraft = Pick<
  Reclamation,
  'titre' | 'description' | 'referenceType' | 'referenceId' | 'utilisateurId'
>;
