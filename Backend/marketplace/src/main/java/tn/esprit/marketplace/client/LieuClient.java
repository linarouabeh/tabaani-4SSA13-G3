package tn.esprit.marketplace.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "${clients.places.name:LIEUX-DECOUVERTE-SERVICE}", url = "${clients.places.url:}")
public interface LieuClient {
    @GetMapping("/api/places/{id}")
    PlaceDto getPlace(@PathVariable("id") Long id);
}
