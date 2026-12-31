package tn.esprit.tabaani.covoiturageservice.services.impl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.tabaani.covoiturageservice.entities.Conducteur;
import tn.esprit.tabaani.covoiturageservice.entities.Trajet;
import tn.esprit.tabaani.covoiturageservice.producer.TrajetProducer;
import tn.esprit.tabaani.covoiturageservice.repositories.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TrajetServiceImplTests {

    @Mock TrajetRepository trajets;
    @Mock ConducteurRepository conducteurs;
    @Mock ReservationTrajetRepository reservations;
    @Mock EvaluationTrajetRepository evaluations;
    @Mock TrajetProducer producer;
    @Mock tn.esprit.tabaani.covoiturageservice.producer.JournalTrajet journal;
    @InjectMocks TrajetServiceImpl service;

    private final TransactionTemplate transaction = new TransactionTemplate(
            new DataSourceTransactionManager(new DriverManagerDataSource("jdbc:h2:mem:trajets")));

    private Trajet trajetValide() {
        Conducteur conducteur = new Conducteur();
        conducteur.setId(1L);
        when(conducteurs.findById(1L)).thenReturn(Optional.of(conducteur));
        return new Trajet(conducteur, "Tunis", "Tabarka", LocalDateTime.now().plusDays(1),
                null, 3, BigDecimal.TEN, null);
    }

    @Test
    void publieApresSauvegardeSansTransactionEnglobante() {
        Trajet trajet = trajetValide();
        when(trajets.save(trajet)).thenReturn(trajet);

        assertSame(trajet, service.ajouter(trajet));

        var ordre = inOrder(trajets, producer);
        ordre.verify(trajets).save(trajet);
        ordre.verify(producer).publier("Tunis", "Tabarka");
        verifyNoMoreInteractions(producer);
    }

    @Test
    void attendLeCommit() {
        Trajet trajet = trajetValide();
        when(trajets.save(trajet)).thenReturn(trajet);

        transaction.executeWithoutResult(status -> {
            service.ajouter(trajet);
            verifyNoInteractions(producer);
        });

        verify(producer).publier("Tunis", "Tabarka");
    }

    @Test
    void aucunePublicationApresRollback() {
        Trajet trajet = trajetValide();
        when(trajets.save(trajet)).thenReturn(trajet);

        transaction.executeWithoutResult(status -> {
            service.ajouter(trajet);
            status.setRollbackOnly();
        });

        verifyNoInteractions(producer);
    }

    @Test
    void aucunePublicationSiSauvegardeEnErreur() {
        Trajet trajet = trajetValide();
        when(trajets.save(trajet)).thenThrow(new IllegalStateException());

        assertThrows(IllegalStateException.class, () -> service.ajouter(trajet));
        verifyNoInteractions(producer);
    }

    @Test
    void aucunePublicationSansConducteur() {
        assertThrows(ResponseStatusException.class, () -> service.ajouter(new Trajet()));
        verifyNoInteractions(trajets, producer);
    }
}
