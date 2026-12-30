package tn.esprit.tabaani.voyages.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import tn.esprit.tabaani.voyages.client.dto.VehiculeDto;

import java.math.BigDecimal;
import java.util.List;

/** Si Location voitures ne repond pas : vehicules de demonstration. */
@Slf4j
@Component
public class LocationVoituresClientFallbackFactory implements FallbackFactory<LocationVoituresClient> {

    @Override
    public LocationVoituresClient create(Throwable cause) {
        log.warn("Location voitures indisponible ({}) -> donnees de demonstration", cause.getMessage());
        return () -> List.of(
                vehicule(1L, "Renault Clio",         "CITADINE", 4,   90, true),
                vehicule(2L, "Dacia Duster",         "4X4",      4,  160, true),
                vehicule(3L, "Toyota Land Cruiser",  "4X4",      7,  280, true),
                vehicule(4L, "Hyundai H1",           "MINIBUS",  8,  220, true),
                vehicule(5L, "Mercedes Sprinter",    "MINIBUS", 16,  380, true),
                vehicule(6L, "Autocar Iveco",        "BUS",     50,  900, true)
        );
    }

    private static VehiculeDto vehicule(Long id, String modele, String type, int places, int prix, boolean dispo) {
        VehiculeDto v = new VehiculeDto();
        v.setId(id);
        v.setModele(modele);
        v.setType(type);
        v.setNombrePlaces(places);
        v.setPrixParJour(BigDecimal.valueOf(prix));
        v.setDisponible(dispo);
        v.setDemo(true);
        return v;
    }
}
