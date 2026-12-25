package tn.esprit.tabaani.lieux.clients;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import tn.esprit.tabaani.lieux.dto.MaterielDisponibleDto;

import java.time.LocalDate;
import java.util.List;

@FeignClient(name = "marketplace")
public interface MarketplaceClient {

    @GetMapping("/api/gears/availability")
    List<MaterielDisponibleDto> rechercherDisponibles(

            @RequestParam("keyword")
            String motCle,

            @RequestParam("from")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate debut,

            @RequestParam("to")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate fin
    );
}