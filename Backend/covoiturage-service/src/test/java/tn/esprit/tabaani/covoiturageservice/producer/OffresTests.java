package tn.esprit.tabaani.covoiturageservice.producer;

import org.junit.jupiter.api.*;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.tabaani.covoiturageservice.dto.TrajetEvent;
import tn.esprit.tabaani.covoiturageservice.entities.*;
import tn.esprit.tabaani.covoiturageservice.repositories.*;
import tn.esprit.tabaani.covoiturageservice.services.*;
import tools.jackson.databind.ObjectMapper;

import tn.esprit.tabaani.covoiturageservice.clients.PaiementClient;
import tn.esprit.tabaani.covoiturageservice.dto.PaiementDto;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static tn.esprit.tabaani.covoiturageservice.dto.TrajetEvent.Type.*;
import static tn.esprit.tabaani.covoiturageservice.entities.StatutReservation.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:offres;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class OffresTests {
    @Autowired TrajetService trajets;
    @Autowired ReservationTrajetService reservations;
    @Autowired ConducteurRepository conducteurs;
    @Autowired ReservationTrajetRepository lignes;
    @Autowired TrajetRepository voyages;
    @Autowired TrajetOutboxRepository outbox;
    @Autowired TransactionTemplate transaction;
    @Autowired ObjectMapper mapper;
    @MockitoBean TrajetProducer historique;

    @MockitoBean PaiementClient paiements;
    private Trajet trajet;

    @BeforeEach
    void initialiser() {
        Conducteur conducteur = new Conducteur();
        conducteur.setUtilisateurId(501L);
        conducteur.setNumeroPermis("A1");
        var depart = LocalDateTime.now().plusDays(1).withNano(0);
        trajet = new Trajet(conducteurs.save(conducteur), "Tunis", "Tabarka", depart,
                depart.plusHours(3), 1, BigDecimal.TEN, null);
    }

    @AfterEach
    void nettoyer() {
        lignes.deleteAll();
        voyages.deleteAll();
        conducteurs.deleteAll();
        outbox.deleteAll();
    }

    private TrajetEvent dernier() {
        var liste = outbox.findTop50ByOrderByIdAsc();
        return mapper.readValue(liste.get(liste.size()-1).getPayload(), TrajetEvent.class);
    }

    private ReservationTrajet confirmer(long passager) {
        return payer(reservations.ajouter(new ReservationTrajet(trajet, passager, CONFIRMEE, null)));
    }

    private ReservationTrajet payer(ReservationTrajet r) {
        Long id = r.getId();
        doReturn(new PaiementDto(id, trajet.getId(), id, r.getPassagerId(),
                new BigDecimal("10.000"), "TND", "COMPLETED")).when(paiements).obtenir(id);
        return reservations.confirmerPaiement(id, id);
    }

    @ParameterizedTest
    @ValueSource(strings = {"PENDING", "FAILED", "REFUNDED", "montant", "devise", "reservation",
            "passager", "trajet", "id", "sansReservation", "sansDevise", "annule", "complet",
            "depart", "indisponible", "absent", "vide", "historique"})
    void refusSansEffet(String cas) {
        trajets.ajouter(trajet);
        var r = new ReservationTrajet(trajet, 1L, EN_ATTENTE, LocalDateTime.now());
        if (cas.equals("historique")) lignes.save(r);
        else reservations.ajouter(r);
        Long id = r.getId();
        Long reference = cas.equals("reservation") ? Long.valueOf(-1) : id;
        var p = new PaiementDto(cas.equals("id") ? 6L : 5L,
                cas.equals("trajet") ? -1L : trajet.getId(),
                cas.equals("sansReservation") ? null : reference,
                cas.equals("passager") ? 2L : 1L,
                cas.equals("montant") ? BigDecimal.ONE : BigDecimal.TEN,
                cas.equals("sansDevise") ? null : cas.equals("devise") ? "EUR" : "TND",
                java.util.Set.of("PENDING", "FAILED", "REFUNDED").contains(cas) ? cas : "COMPLETED");
        int code = 409;
        switch (cas) {
            case "absent" -> {
                when(paiements.obtenir(5L)).thenThrow(mock(feign.FeignException.NotFound.class));
                code = 404;
            }
            case "indisponible" -> {
                when(paiements.obtenir(5L)).thenThrow(mock(feign.RetryableException.class));
                code = 503;
            }
            case "vide" -> code = 502;
            default -> when(paiements.obtenir(5L)).thenReturn(p);
        }
        if (cas.equals("annule")) trajet.setStatut(StatutTrajet.ANNULE);
        if (cas.equals("complet")) {
            trajet.setStatut(StatutTrajet.COMPLET);
            trajet.setPlacesDisponibles(0);
        }
        if (cas.equals("depart")) trajet.setDateDepart(LocalDateTime.now().minusMinutes(1));
        voyages.save(trajet);
        var erreur = assertThrows(ResponseStatusException.class, () -> reservations.confirmerPaiement(id, 5L));
        assertEquals(code, erreur.getStatusCode().value());
        assertEquals(EN_ATTENTE, reservations.trouverParId(id).getStatut());
        assertNull(reservations.trouverParId(id).getPaiementId());
        assertEquals(trajet.getPlacesDisponibles(), trajets.trouverParId(trajet.getId()).getPlacesDisponibles());
        assertEquals(1, outbox.count());
    }

    @Autowired org.springframework.web.context.WebApplicationContext contexte;

    @Test
    void confirmationHttpEtRejeu() throws Exception {
        var mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup(contexte).build();
        trajets.ajouter(trajet);
        var r = reservations.ajouter(new ReservationTrajet(trajet, 1L, EN_ATTENTE, null));
        when(paiements.obtenir(5L)).thenAnswer(call -> {
            assertFalse(org.springframework.transaction.support.TransactionSynchronizationManager
                    .isActualTransactionActive());
            return new PaiementDto(5L, trajet.getId(), r.getId(), 1L, BigDecimal.TEN, "TND", "COMPLETED");
        });
        for (int i = 0; i < 2; i++) {
            var requete = org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                    .post("/api/reservations/{id}/confirmer-paiement", r.getId())
                    .contentType("application/json").content("{\"paiementId\":5}");
            var reponse = mvc.perform(requete).andReturn().getResponse();
            assertEquals(200, reponse.getStatus());
            var json = mapper.readTree(reponse.getContentAsString());
            assertEquals("CONFIRMEE", json.get("statut").asString());
            assertEquals(5L, json.get("paiementId").asLong());
        }
        assertEquals(2, outbox.count());
        verify(paiements).obtenir(5L);
    }

    @Test
    void confirmationGratuiteEtReferencesInvalides() {
        trajet.setPrixParPlace(BigDecimal.ZERO);
        trajets.ajouter(trajet);
        var r = reservations.ajouter(new ReservationTrajet(trajet, 1L, EN_ATTENTE, null));
        assertEquals(404, assertThrows(ResponseStatusException.class,
                () -> reservations.confirmerPaiement(-1L, 5L)).getStatusCode().value());
        assertEquals(400, assertThrows(ResponseStatusException.class,
                () -> reservations.confirmerPaiement(r.getId(), null)).getStatusCode().value());
        r.setStatut(CONFIRMEE);
        reservations.modifier(r.getId(), r);
        assertEquals(0, dernier().placesDisponibles());
        verifyNoInteractions(paiements);
    }

    @Test
    void tarifFigeCrudEtRejeu() {
        trajet.setPlacesDisponibles(2);
        trajets.ajouter(trajet);
        var r = reservations.ajouter(new ReservationTrajet(trajet, 1L, CONFIRMEE, null));
        assertEquals(EN_ATTENTE, r.getStatut());
        assertEquals(0, BigDecimal.TEN.compareTo(r.getMontantAttendu()));
        r.setStatut(CONFIRMEE);
        assertThrows(ResponseStatusException.class, () -> reservations.modifier(r.getId(), r));
        trajet.setPrixParPlace(BigDecimal.ONE);
        voyages.save(trajet);
        assertEquals(CONFIRMEE, payer(r).getStatut());
        assertEquals(r.getId(), reservations.confirmerPaiement(r.getId(), r.getId()).getPaiementId());
        verify(paiements, times(1)).obtenir(r.getId());
        assertEquals(2, outbox.count());
        assertEquals(1, dernier().placesDisponibles());
        reservations.supprimer(r.getId());
        var autre = reservations.ajouter(new ReservationTrajet(trajet, 2L, EN_ATTENTE, null));
        doReturn(new PaiementDto(r.getId(), trajet.getId(), autre.getId(), 2L, BigDecimal.ONE,
                "TND", "COMPLETED")).when(paiements).obtenir(r.getId());
        assertThrows(ResponseStatusException.class, () -> reservations.confirmerPaiement(autre.getId(), r.getId()));
        assertEquals(3, outbox.count());
        assertEquals(2, dernier().placesDisponibles());
    }

    @Test
    void creationEtJson() {
        trajets.ajouter(trajet);
        var event = dernier();
        assertEquals(TRAJET_CREE, event.eventType());
        assertEquals(trajet.getId(), event.trajetId());
        assertTrue(event.offreDisponible());
        assertNull(event.motifIndisponibilite());
        assertEquals(1, event.versionContrat());
        assertNotNull(event.eventId());
        assertNotNull(event.dateEvenement());
        var json = mapper.readTree(outbox.findAll().get(0).getPayload());
        assertEquals(15, json.size());
        assertEquals("Tabarka", json.get("destination").asString());
        assertTrue(json.get("dateDepart").isString());
        assertTrue(json.get("prixParPlace").isNumber());
    }

    @Test
    void creationInvalide() {
        trajet.setPlacesDisponibles(0);
        assertThrows(ResponseStatusException.class, () -> trajets.ajouter(trajet));
        assertEquals(0, outbox.count());
        verifyNoInteractions(historique);
    }

    @Test
    void rollbackSupprimeAussiEvenement() {
        transaction.executeWithoutResult(status -> {
            trajets.ajouter(trajet);
            assertEquals(1, outbox.count());
            status.setRollbackOnly();
        });
        assertEquals(0, voyages.count());
        assertEquals(0, outbox.count());
        verifyNoInteractions(historique);
    }

    @Test
    void confirmationEtAnnulationIdempotente() {
        trajets.ajouter(trajet);
        var creation = dernier();
        var r = reservations.ajouter(new ReservationTrajet(trajet, 1L, EN_ATTENTE, null));
        assertEquals(1, outbox.count());
        assertThrows(ResponseStatusException.class, () -> confirmer(1));
        payer(r);
        var complet = dernier();
        assertEquals(DISPONIBILITE_MODIFIEE, complet.eventType());
        assertEquals(0, complet.placesDisponibles());
        assertEquals("COMPLET", complet.motifIndisponibilite());
        assertFalse(complet.offreDisponible());
        assertTrue(complet.version() > creation.version());
        assertThrows(ResponseStatusException.class, () -> confirmer(2));
        r.setStatut(ANNULEE);
        reservations.modifier(r.getId(), r);
        reservations.modifier(r.getId(), r);
        assertEquals(3, outbox.count());
        assertEquals(1, trajets.trouverParId(trajet.getId()).getPlacesDisponibles());
        assertTrue(dernier().offreDisponible());
        assertEquals(DISPONIBILITE_MODIFIEE, dernier().eventType());
    }

    @Test
    void suppressionReservationConfirmee() {
        trajet.setPlacesDisponibles(2);
        trajets.ajouter(trajet);
        var r = confirmer(7);
        assertEquals(1, dernier().placesDisponibles());
        assertTrue(dernier().offreDisponible());
        reservations.supprimer(r.getId());
        assertEquals(2, dernier().placesDisponibles());
    }

    @Test
    void modificationAnnulationSuppression() {
        trajet.setDateArriveeEstimee(null);
        Long id = trajets.ajouter(trajet).getId();
        assertEquals("ARRIVEE_INCONNUE", dernier().motifIndisponibilite());
        trajets.modifier(id, trajet);
        assertEquals(1, outbox.count());
        trajet.setDateArriveeEstimee(trajet.getDateDepart().plusHours(2));
        trajets.modifier(id, trajet);
        assertEquals(TRAJET_MODIFIE, dernier().eventType());
        trajet.setStatut(StatutTrajet.ANNULE);
        trajets.modifier(id, trajet);
        assertEquals(TRAJET_ANNULE, dernier().eventType());
        assertFalse(dernier().offreDisponible());
        trajets.supprimer(id);
        assertEquals(TRAJET_SUPPRIME, dernier().eventType());
        assertFalse(dernier().offreDisponible());
    }

    @Test
    void uneSeuleConfirmationConcurrente() throws Exception {
        trajets.ajouter(trajet);
        var pool = Executors.newFixedThreadPool(2);
        var barriere = new CyclicBarrier(2);
        var premier = reservations.ajouter(new ReservationTrajet(trajet, 1L, EN_ATTENTE, null));
        var second = reservations.ajouter(new ReservationTrajet(trajet, 2L, EN_ATTENTE, null));
        var demandes = new ConcurrentLinkedQueue<>(java.util.List.of(premier, second));
        when(paiements.obtenir(anyLong())).thenAnswer(call -> {
            Long id = call.getArgument(0);
            return new PaiementDto(id, trajet.getId(), id, id.equals(premier.getId()) ? 1L : 2L,
                    BigDecimal.TEN, "TND", "COMPLETED");
        });
        Callable<Integer> tentative = () -> {
            barriere.await(5, TimeUnit.SECONDS);
            try {
                Long id = demandes.remove().getId();
                reservations.confirmerPaiement(id, id);
                return 1;
            } catch (ResponseStatusException ex) {
                assertEquals(409, ex.getStatusCode().value());
                return 0;
            }
        };
        try {
            var a = pool.submit(tentative);
            var b = pool.submit(tentative);
            assertEquals(1, a.get(10, TimeUnit.SECONDS) + b.get(10, TimeUnit.SECONDS));
            assertEquals(1, lignes.findAll().stream().filter(r -> r.getStatut() == CONFIRMEE).count());
            assertEquals(1, lignes.findAll().stream().filter(r -> r.getStatut() == EN_ATTENTE).count());
            assertEquals(2, outbox.count());
            assertEquals(0, dernier().placesDisponibles());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void deuxAnnulationsSimultaneesNeRestituentQuUnePlace() throws Exception {
        trajets.ajouter(trajet);
        Long id = confirmer(1).getId();
        var pool = Executors.newFixedThreadPool(2);
        var barriere = new CyclicBarrier(2);
        Callable<Void> annuler = () -> {
            barriere.await(5, TimeUnit.SECONDS);
            var demande = new ReservationTrajet();
            demande.setStatut(ANNULEE);
            reservations.modifier(id, demande);
            return null;
        };
        try {
            var a = pool.submit(annuler);
            var b = pool.submit(annuler);
            a.get(10, TimeUnit.SECONDS);
            b.get(10, TimeUnit.SECONDS);
            assertEquals(1, trajets.trouverParId(trajet.getId()).getPlacesDisponibles());
            assertEquals(3, outbox.count());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void repriseDuMemeJsonApresRefus() {
        trajets.ajouter(trajet);
        var json = outbox.findAll().get(0).getPayload();
        var rabbit = mock(RabbitTemplate.class);
        var relais = new RelaisTrajet(outbox, rabbit);
        for (boolean ack : new boolean[]{false, true}) {
            doAnswer(call -> {
                Message message = call.getArgument(2);
                assertEquals("application/json", message.getMessageProperties().getContentType());
                assertArrayEquals(json.getBytes(java.nio.charset.StandardCharsets.UTF_8), message.getBody());
                CorrelationData correlation = call.getArgument(3);
                correlation.getFuture().complete(new CorrelationData.Confirm(ack, null));
                return null;
            }).when(rabbit).send(eq(""), eq("trajet.evenements.v1"), any(Message.class), any(CorrelationData.class));
            relais.publier();
            assertEquals(ack ? 0 : 1, outbox.count());
        }
    }
}
