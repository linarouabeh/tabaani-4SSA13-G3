package tn.esprit.tabaani.voyages.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.tabaani.voyages.entity.Etape;
import tn.esprit.tabaani.voyages.entity.Voyage;
import tn.esprit.tabaani.voyages.exception.ResourceNotFoundException;
import tn.esprit.tabaani.voyages.producer.EtapeProducer;
import tn.esprit.tabaani.voyages.repository.EtapeRepository;

import java.util.List;

@Service
@Transactional
public class EtapeService {

    private final EtapeRepository etapeRepository;
    private final VoyageService voyageService;
    private final EtapeProducer etapeProducer;

    public EtapeService(EtapeRepository etapeRepository, VoyageService voyageService,
                        EtapeProducer etapeProducer) {
        this.etapeRepository = etapeRepository;
        this.voyageService = voyageService;
        this.etapeProducer = etapeProducer;
    }

    @Transactional(readOnly = true)
    public List<Etape> findByVoyage(Long voyageId) {
        voyageService.findById(voyageId);   // 404 si le voyage n'existe pas
        return etapeRepository.findByVoyageIdOrderByOrdreAsc(voyageId);
    }

    @Transactional(readOnly = true)
    public Etape findById(Long voyageId, Long etapeId) {
        return etapeRepository.findById(etapeId)
                .filter(e -> e.getVoyage().getId().equals(voyageId))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Etape " + etapeId + " introuvable pour le voyage " + voyageId));
    }

    public Etape create(Long voyageId, Etape etape) {
        Voyage voyage = voyageService.findById(voyageId);
        etape.setId(null);
        etape.setVoyage(voyage);
        if (etape.getOrdre() == null) {
            etape.setOrdre(voyage.getEtapes().size() + 1);   // a la fin de l'itineraire
        }
        verifier(etape);
        voyage.getEtapes().add(etape);
        Etape saved = etapeRepository.save(etape);
        etapeProducer.envoyerNotification("Nouvelle etape : " + saved.getNom()
                + " (lieuId=" + saved.getLieuId() + ")");
        return saved;
    }

    public Etape update(Long voyageId, Long etapeId, Etape data) {
        Etape etape = findById(voyageId, etapeId);
        etape.setNom(data.getNom());
        etape.setDescription(data.getDescription());
        etape.setAdresse(data.getAdresse());
        if (data.getOrdre() != null) {
            etape.setOrdre(data.getOrdre());
        }
        etape.setDateArrivee(data.getDateArrivee());
        etape.setDateDepart(data.getDateDepart());
        verifier(etape);
        return etapeRepository.save(etape);
    }

    public void delete(Long voyageId, Long etapeId) {
        Etape etape = findById(voyageId, etapeId);
        etape.getVoyage().getEtapes().remove(etape);
        etapeRepository.delete(etape);
    }

    private void verifier(Etape etape) {
        if (etape.getDateArrivee() != null && etape.getDateDepart() != null
                && etape.getDateDepart().isBefore(etape.getDateArrivee())) {
            throw new IllegalArgumentException("Le depart de l'etape doit etre apres l'arrivee");
        }
    }
}