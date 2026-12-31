package tn.esprit.tabaani.covoiturageservice.clients;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import tn.esprit.tabaani.covoiturageservice.dto.LieuDto;

import java.util.List;

/**
 * Client OpenFeign vers le microservice Lieux & Decouverte d'Ibtissem.
 *
 * Communication synchrone F1 : la recommandation des points de rendez-vous
 * recupere dynamiquement les lieux. Le nom du service et le chemin de
 * l'endpoint sont configurables dans application.properties :
 *   - tabaani.lieux.service-name (nom Eureka, defaut lieux-decouverte-service)
 *   - tabaani.lieux.endpoint-lieux (defaut GET /api/lieux)
 * Aucune URL localhost n'est codee en dur : la resolution passe par Eureka
 * et Spring Cloud LoadBalancer.
 */
@FeignClient(name = "${tabaani.lieux.service-name:lieux-decouverte-service}",
        configuration = LieuFeignConfig.class)
public interface LieuClient {

    @GetMapping("${tabaani.lieux.endpoint-lieux:/api/lieux}")
    List<LieuDto> lister();
}
