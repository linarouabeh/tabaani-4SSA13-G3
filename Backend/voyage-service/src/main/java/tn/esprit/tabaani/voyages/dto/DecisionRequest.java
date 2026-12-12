package tn.esprit.tabaani.voyages.dto;

/** Corps de la requete pour valider / refuser une sortie pedagogique. */
public record DecisionRequest(Long enseignantId, String commentaire) {
}
