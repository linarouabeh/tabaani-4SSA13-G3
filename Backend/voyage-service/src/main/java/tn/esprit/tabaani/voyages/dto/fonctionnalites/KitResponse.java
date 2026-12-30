package tn.esprit.tabaani.voyages.dto.fonctionnalites;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

/** F4 - Kit de voyage cle en main. */
public record KitResponse(
        Long voyageId,
        int participants,
        long jours,
        Set<String> terrains,
        List<LigneMateriel> materiel,
        BigDecimal totalMateriel,
        VehiculeChoisi vehicule,
        BigDecimal totalVehicules,
        boolean donneesDemo,
        List<String> avertissements
) {
    public record LigneMateriel(String nom, int quantite, BigDecimal prixUnitaire, BigDecimal total) {}

    public record VehiculeChoisi(String modele, String type, int places, int nombre,
                                 BigDecimal prixParJour, BigDecimal total, boolean disponible) {}
}
