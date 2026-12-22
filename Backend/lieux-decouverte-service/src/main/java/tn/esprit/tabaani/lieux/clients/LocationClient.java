package tn.esprit.tabaani.lieux.clients;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import tn.esprit.tabaani.lieux.dto.DevisLocationDto;
import tn.esprit.tabaani.lieux.dto.LocationDistanteDto;
import tn.esprit.tabaani.lieux.dto.VehiculeDisponibleDto;
import tn.esprit.tabaani.lieux.dto.VehiculeDistantDto;

import java.time.LocalDateTime;
import java.util.List;

@FeignClient(
        name = "VEHICLE-RENTAL-SERVICE",
        fallbackFactory = LocationClientFallbackFactory.class
)
public interface LocationClient {

    @GetMapping("/api/locations/{id}")
    LocationDistanteDto trouverLocation(
            @PathVariable("id") Long id
    );

    @GetMapping("/api/vehicules/{id}")
    VehiculeDistantDto trouverVehicule(
            @PathVariable("id") Long id
    );

    @GetMapping("/api/vehicules")
    List<VehiculeDisponibleDto> rechercherVehiculesDisponibles(

            @RequestParam("city")
            String city,

            @RequestParam("status")
            String status,

            @RequestParam("from")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime from,

            @RequestParam("to")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime to
    );

    @GetMapping("/api/vehicules/{id}/devis")
    DevisLocationDto obtenirDevis(

            @PathVariable("id")
            Long id,

            @RequestParam("from")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime from,

            @RequestParam("to")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime to
    );
}