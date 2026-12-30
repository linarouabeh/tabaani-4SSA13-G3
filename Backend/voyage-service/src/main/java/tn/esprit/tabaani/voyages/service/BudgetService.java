package tn.esprit.tabaani.voyages.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.tabaani.voyages.client.dto.LieuDto;
import tn.esprit.tabaani.voyages.dto.fonctionnalites.BudgetResponse;
import tn.esprit.tabaani.voyages.dto.fonctionnalites.KitResponse;
import tn.esprit.tabaani.voyages.entity.Voyage;
import tn.esprit.tabaani.voyages.exception.ResourceNotFoundException;
import tn.esprit.tabaani.voyages.repository.VoyageRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * F3 - Simulateur de budget et prix juste (Location voitures + Marketplace + Lieux).
 * Cout fixe   = vehicules (partages entre tous les participants)
 * Cout variable par personne = entrees des lieux + materiel
 */
@Service
@Transactional
public class BudgetService {

    /** Marge appliquee au prix juste (10 %). */
    private static final BigDecimal MARGE = new BigDecimal("1.10");

    private final VoyageRepository voyageRepository;
    private final KitService kitService;

    public BudgetService(VoyageRepository voyageRepository, KitService kitService) {
        this.voyageRepository = voyageRepository;
        this.kitService = kitService;
    }

    public BudgetResponse simuler(Long voyageId, Integer participantsDemandes) {
        Voyage voyage = voyageRepository.findById(voyageId)
                .orElseThrow(() -> new ResourceNotFoundException("Voyage introuvable : " + voyageId));
        int n = kitService.nombreParticipants(voyage, participantsDemandes);
        Calcul c = calculer(voyage, n);

        BigDecimal prix = voyage.getPrix();
        BigDecimal coutTotal = c.coutFixe().add(c.variableParPersonne().multiply(BigDecimal.valueOf(n)));
        BigDecimal benefice = prix.multiply(BigDecimal.valueOf(n)).subtract(coutTotal);

        // Seuil de rentabilite : nb minimum de participants pour que prix x n couvre les couts
        Integer seuil = null;
        BigDecimal margeUnitaire = prix.subtract(c.variableParPersonne());
        if (margeUnitaire.signum() > 0) {
            seuil = c.coutFixe().divide(margeUnitaire, 0, RoundingMode.CEILING).intValue();
            seuil = Math.max(seuil, 1);
        }

        String verdict;
        String explication;
        if (seuil == null) {
            verdict = "PRIX_TROP_BAS";
            explication = "Le prix (" + prix + " TND) ne couvre meme pas le cout par personne ("
                    + c.variableParPersonne() + " TND).";
        } else if (seuil > voyage.getNombrePlaces()) {
            verdict = "PRIX_TROP_BAS";
            explication = "Il faudrait " + seuil + " participants pour etre rentable, mais le voyage n'a que "
                    + voyage.getNombrePlaces() + " places. Prix conseille : " + c.prixJuste() + " TND.";
        } else if (n < seuil) {
            verdict = "PAS_ASSEZ_DE_PARTICIPANTS";
            explication = "Rentable a partir de " + seuil + " participants (actuellement " + n + ").";
        } else {
            verdict = "RENTABLE";
            explication = "Rentable des " + seuil + " participants. Benefice estime : " + benefice.setScale(2, RoundingMode.HALF_UP) + " TND.";
        }

        return new BudgetResponse(voyage.getId(), n, voyage.getNombrePlaces(),
                c.coutFixe(), c.kit().totalMateriel(), c.coutEntrees(), coutTotal.setScale(2, RoundingMode.HALF_UP),
                c.variableParPersonne(), prix, c.prixJuste(), seuil, benefice.setScale(2, RoundingMode.HALF_UP),
                verdict, explication, c.kit().donneesDemo());
    }

    /** F6 - Prix juste par personne pour n participants (utilise par "plus on est nombreux, moins on paie"). */
    public BigDecimal prixJusteParPersonne(Voyage voyage, int n) {
        return calculer(voyage, Math.max(n, 1)).prixJuste();
    }

    private Calcul calculer(Voyage voyage, int n) {
        KitResponse kit = kitService.construireKit(voyage, n);
        List<LieuDto> lieux = kitService.lieuxDuVoyage(voyage);

        BigDecimal entreesParPersonne = lieux.stream()
                .map(LieuDto::prixOuDefaut)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal nb = BigDecimal.valueOf(n);

        BigDecimal coutFixe = kit.totalVehicules();
        BigDecimal materielParPersonne = kit.totalMateriel().divide(nb, 2, RoundingMode.HALF_UP);
        BigDecimal variableParPersonne = entreesParPersonne.add(materielParPersonne);

        BigDecimal prixJuste = coutFixe.divide(nb, 2, RoundingMode.HALF_UP)
                .add(variableParPersonne)
                .multiply(MARGE)
                .setScale(0, RoundingMode.CEILING);

        return new Calcul(kit, coutFixe, entreesParPersonne.multiply(nb), variableParPersonne, prixJuste);
    }

    private record Calcul(KitResponse kit, BigDecimal coutFixe, BigDecimal coutEntrees,
                          BigDecimal variableParPersonne, BigDecimal prixJuste) {}
}
