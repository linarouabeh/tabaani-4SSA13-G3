/**
 * Profil passager local : associe le nom et le prenom affiches dans les
 * formulaires a l'identifiant utilisateur REEL du microservice Utilisateurs.
 *
 * Regle importante : aucun identifiant n'est invente a partir du nom. C'est
 * l'etudiant qui fournit une seule fois son identifiant ; le Backend garde
 * tous les controles metier sur cet identifiant (doubles reservations,
 * conducteur reserve son propre trajet, places deduites/restituees).
 */
export interface PassagerProfil {
  utilisateurId: number;
  nom: string;
  prenom: string;
}
