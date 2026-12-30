package tn.esprit.tabaani.voyages.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.tabaani.voyages.entity.*;
import tn.esprit.tabaani.voyages.repository.VoyageRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Insere des voyages de demonstration au demarrage, seulement si la base est vide. */
@Component
public class DataSeeder implements CommandLineRunner {

    private final VoyageRepository voyageRepository;

    public DataSeeder(VoyageRepository voyageRepository) {
        this.voyageRepository = voyageRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (voyageRepository.count() > 0) {
            return;
        }

        Voyage sud = voyage("Roadtrip dans le Sud tunisien", "Douz, Chott el-Jerid et Tozeur en 4 jours entre amis.",
                "Tozeur", LocalDateTime.of(2027, 3, 10, 8, 0), LocalDateTime.of(2027, 3, 13, 20, 0),
                8, "180", "ROADTRIP", "PUBLIE", 1L);
        etape(sud, 1, "Douz - porte du desert", "Douz", LocalDateTime.of(2027, 3, 10, 14, 0), LocalDateTime.of(2027, 3, 11, 9, 0));
        etape(sud, 2, "Chott el-Jerid", "Route Kebili-Tozeur", LocalDateTime.of(2027, 3, 11, 11, 0), LocalDateTime.of(2027, 3, 11, 13, 0));
        etape(sud, 3, "Medina de Tozeur", "Tozeur", LocalDateTime.of(2027, 3, 11, 16, 0), LocalDateTime.of(2027, 3, 13, 10, 0));
        participant(sud, 10L, "CONFIRME");
        participant(sud, 11L, "INSCRIT");

        Voyage carthage = voyage("Visite pedagogique de Carthage", "Sortie archeologique pour le module d'histoire.",
                "Carthage", LocalDateTime.of(2027, 2, 5, 9, 0), LocalDateTime.of(2027, 2, 5, 17, 0),
                30, "15", "SORTIE_PEDAGOGIQUE", "PUBLIE", 2L);
        etape(carthage, 1, "Musee de Carthage", "Colline de Byrsa", LocalDateTime.of(2027, 2, 5, 10, 0), LocalDateTime.of(2027, 2, 5, 12, 0));
        etape(carthage, 2, "Thermes d'Antonin", "Carthage", LocalDateTime.of(2027, 2, 5, 14, 0), LocalDateTime.of(2027, 2, 5, 16, 0));
        ValidationPedagogique validation = new ValidationPedagogique();
        validation.setVoyage(carthage);
        validation.setDecision("VALIDEE");
        validation.setEnseignantId(5L);
        validation.setCommentaire("Sortie validee pour la classe 4SSA13");
        validation.setDateDecision(LocalDateTime.now());
        carthage.setValidationPedagogique(validation);

        Voyage djerba = voyage("Week-end a Djerba", "Plages, Houmt Souk et Guellala.",
                "Djerba", LocalDateTime.of(2027, 4, 17, 7, 0), LocalDateTime.of(2027, 4, 19, 21, 0),
                6, "250", "ROADTRIP", "PUBLIE", 1L);
        etape(djerba, 1, "Houmt Souk", "Djerba", LocalDateTime.of(2027, 4, 17, 13, 0), LocalDateTime.of(2027, 4, 18, 9, 0));
        etape(djerba, 2, "Village de Guellala", "Djerba", LocalDateTime.of(2027, 4, 18, 10, 0), LocalDateTime.of(2027, 4, 18, 13, 0));

        Voyage kairouan = voyage("Kairouan, patrimoine et histoire", "Grande Mosquee et bassins des Aghlabides.",
                "Kairouan", LocalDateTime.of(2027, 3, 3, 8, 30), LocalDateTime.of(2027, 3, 3, 18, 0),
                40, "20", "SORTIE_PEDAGOGIQUE", "BROUILLON", 2L);

        Voyage aindraham = voyage("Randonnee a Ain Draham", "Forets du nord-ouest et cascade.",
                "Ain Draham", LocalDateTime.of(2027, 5, 8, 7, 0), LocalDateTime.of(2027, 5, 9, 20, 0),
                10, "120", "ROADTRIP", "PUBLIE", 3L);
        etape(aindraham, 1, "Foret de Ain Draham", "Ain Draham", LocalDateTime.of(2027, 5, 8, 11, 0), LocalDateTime.of(2027, 5, 8, 17, 0));

        Voyage tabarka = voyage("Tabarka et la cote de corail", "Fort genois et aiguilles de Tabarka.",
                "Tabarka", LocalDateTime.of(2027, 6, 12, 8, 0), LocalDateTime.of(2027, 6, 13, 20, 0),
                4, "150", "ROADTRIP", "PUBLIE", 3L);
        participant(tabarka, 12L, "CONFIRME");
        participant(tabarka, 13L, "CONFIRME");
        participant(tabarka, 14L, "INSCRIT");

        sud.setImageUrl("assets/images/voyages/sud.jpg");
        carthage.setImageUrl("assets/images/voyages/carthage.jpg");
        djerba.setImageUrl("assets/images/voyages/djerba.jpg");
        kairouan.setImageUrl("assets/images/voyages/kairouan.jpg");
        aindraham.setImageUrl("assets/images/voyages/aindraham.jpg");
        tabarka.setImageUrl("assets/images/voyages/tabarka.jpg");

        voyageRepository.saveAll(List.of(sud, carthage, djerba, kairouan, aindraham, tabarka));
    }

    private Voyage voyage(String titre, String description, String destination, LocalDateTime depart,
                          LocalDateTime retour, int places, String prix, String type, String statut, Long organisateurId) {
        Voyage v = new Voyage();
        v.setTitre(titre);
        v.setDescription(description);
        v.setDestination(destination);
        v.setDateDepart(depart);
        v.setDateRetour(retour);
        v.setNombrePlaces(places);
        v.setPrix(new BigDecimal(prix));
        v.setType(type);
        v.setStatut(statut);
        v.setOrganisateurId(organisateurId);
        return v;
    }

    private void etape(Voyage v, int ordre, String nom, String adresse, LocalDateTime arrivee, LocalDateTime depart) {
        Etape e = new Etape();
        e.setVoyage(v);
        e.setOrdre(ordre);
        e.setNom(nom);
        e.setAdresse(adresse);
        e.setDateArrivee(arrivee);
        e.setDateDepart(depart);
        v.getEtapes().add(e);
    }

    private void participant(Voyage v, Long utilisateurId, String statut) {
        Participation p = new Participation();
        p.setVoyage(v);
        p.setUtilisateurId(utilisateurId);
        p.setStatut(statut);
        v.getParticipations().add(p);
    }
}