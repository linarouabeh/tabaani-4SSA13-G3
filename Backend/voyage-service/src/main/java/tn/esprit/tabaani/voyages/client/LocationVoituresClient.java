package tn.esprit.tabaani.voyages.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import tn.esprit.tabaani.voyages.client.dto.VehiculeDto;

import java.util.List;

/** Appel synchrone vers le microservice Location voitures. */
@FeignClient(name = "VEHICLE-RENTAL-SERVICE",
             url = "${services.location.url:}",
             fallbackFactory = LocationVoituresClientFallbackFactory.class)
public interface LocationVoituresClient {

    @GetMapping("/api/vehicules")
    List<VehiculeDto> getVehicules();
}
