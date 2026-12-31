package tn.esprit.tabaani.covoiturageservice.producer;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.tabaani.covoiturageservice.dto.TrajetEvent;
import tn.esprit.tabaani.covoiturageservice.entities.Trajet;
import tn.esprit.tabaani.covoiturageservice.entities.TrajetOutbox;
import tn.esprit.tabaani.covoiturageservice.repositories.TrajetOutboxRepository;
import tools.jackson.databind.ObjectMapper;

@Service
public class JournalTrajet {

    private final TrajetOutboxRepository repository;
    private final ObjectMapper mapper;

    public JournalTrajet(TrajetOutboxRepository repository, ObjectMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void enregistrer(Trajet trajet, TrajetEvent.Type type) {
        // L'identifiant généré sert de version globale. Le JSON est figé avant le commit.
        TrajetOutbox ligne = repository.save(new TrajetOutbox());
        ligne.setPayload(mapper.writeValueAsString(TrajetEvent.creer(trajet, type, ligne.getId())));
    }
}
