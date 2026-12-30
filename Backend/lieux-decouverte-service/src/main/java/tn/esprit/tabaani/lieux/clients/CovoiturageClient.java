package tn.esprit.tabaani.lieux.clients;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import tn.esprit.tabaani.lieux.dto.TrajetDisponibleDto;

import java.time.LocalDateTime;
import java.util.List;

@FeignClient(
        name = "covoiturage-service",
        fallbackFactory = CovoiturageClientFallbackFactory.class
)
public interface CovoiturageClient {

    @GetMapping("/api/trajets/disponibles")
    List<TrajetDisponibleDto> rechercherTrajetsDisponibles(

            @RequestParam("depart")
            String depart,

            @RequestParam("destination")
            String destination,

            @RequestParam("departMin")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime departMin,

            @RequestParam("arriveeMax")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime arriveeMax
    );
}