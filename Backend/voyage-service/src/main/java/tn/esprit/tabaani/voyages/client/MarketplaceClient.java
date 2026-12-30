package tn.esprit.tabaani.voyages.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import tn.esprit.tabaani.voyages.client.dto.MaterielDto;

import java.util.List;

/** Appel synchrone vers le microservice Marketplace materiel. */
@FeignClient(name = "marketplace",
             url = "${services.marketplace.url:}",
             fallbackFactory = MarketplaceClientFallbackFactory.class)
public interface MarketplaceClient {

    @GetMapping("/api/materiels")
    List<MaterielDto> getMateriels();
}
