package tn.esprit.tabaani.covoiturageservice.clients;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.tabaani.covoiturageservice.dto.PaiementDto;

@FeignClient(name = "ms6-paiements")
public interface PaiementClient {
    @GetMapping("/api/payments/{id}")
    PaiementDto obtenir(@PathVariable("id") Long id);
}
