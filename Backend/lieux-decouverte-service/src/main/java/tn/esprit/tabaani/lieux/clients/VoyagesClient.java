package tn.esprit.tabaani.lieux.clients;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.tabaani.lieux.dto.EtapeDistanteDto;

import java.util.List;

@FeignClient(name = "voyages")
public interface VoyagesClient {

    @GetMapping("/api/trips/{voyageId}/etapes")
    List<EtapeDistanteDto> listerEtapes(@PathVariable("voyageId") Long voyageId);
}