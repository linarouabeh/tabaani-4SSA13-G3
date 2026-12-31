package tn.esprit.tabaani.covoiturageservice.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tn.esprit.tabaani.covoiturageservice.dto.TrajetDisponibleDto;
import tn.esprit.tabaani.covoiturageservice.entities.StatutTrajet;
import tn.esprit.tabaani.covoiturageservice.services.PointRendezVousService;
import tn.esprit.tabaani.covoiturageservice.services.TrajetService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class TrajetDisponibleHttpTests {
    @Test
    void contratConsommeParLieux() throws Exception {
        var trajets = mock(TrajetService.class);
        var mvc = MockMvcBuilders.standaloneSetup(
                new TrajetController(trajets, mock(PointRendezVousService.class))).build();
        var debut = LocalDateTime.parse("2030-05-01T08:00:00");
        var fin = debut.plusHours(2);
        when(trajets.rechercherDisponibles("Tunis", "Sousse", debut, fin))
                .thenReturn(List.of(new TrajetDisponibleDto(42L, "Tunis", "Sousse",
                        debut, fin, 2, BigDecimal.TEN, StatutTrajet.PROGRAMME)));

        mvc.perform(get("/api/trajets/disponibles")
                        .param("depart", "Tunis").param("destination", "Sousse")
                        .param("departMin", "2030-05-01T08:00:00")
                        .param("arriveeMax", "2030-05-01T10:00:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(42))
                .andExpect(jsonPath("$[0].depart").value("Tunis"))
                .andExpect(jsonPath("$[0].destination").value("Sousse"))
                .andExpect(jsonPath("$[0].dateDepart").value("2030-05-01T08:00:00"))
                .andExpect(jsonPath("$[0].dateArriveeEstimee").value("2030-05-01T10:00:00"))
                .andExpect(jsonPath("$[0].placesDisponibles").value(2))
                .andExpect(jsonPath("$[0].prixParPlace").value(10))
                .andExpect(jsonPath("$[0].statut").value("PROGRAMME"));
    }
}
