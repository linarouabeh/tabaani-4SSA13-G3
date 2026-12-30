package tn.esprit.tabaani.voyages.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.tabaani.voyages.client.dto.LieuDto;

import java.util.List;

/**
 * Appel synchrone vers le microservice Lieux.
 * url vide  -> on passe par Eureka (nom "lieux", load balancing).
 * url remplie (LIEUX_URL) -> appel direct, utile pour tester.
 */
@FeignClient(name = "lieux-decouverte-service",
             url = "${services.lieux.url:}",
             fallbackFactory = LieuxClientFallbackFactory.class)
public interface LieuxClient {

    @GetMapping("/api/lieux")
    List<LieuDto> getAll();

    @GetMapping("/api/lieux/{id}")
    LieuDto getById(@PathVariable("id") Long id);
}