package tn.esprit.marketplace.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "${clients.trips.name:TRIPS-SERVICE}", url = "${clients.trips.url:}")
public interface TripClient {
    @GetMapping("/api/trips/{id}")
    TripDto getTrip(@PathVariable("id") Long id);
}
