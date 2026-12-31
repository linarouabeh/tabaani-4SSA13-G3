package tn.esprit.marketplace.controller;

import feign.FeignException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.marketplace.client.LieuClient;
import tn.esprit.marketplace.client.TripClient;
import tn.esprit.marketplace.client.UserClient;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Outil de test pour la réunion : vérifie en une requête que Marketplace voit Eureka,
 * RabbitMQ et les autres services.   GET /api/diagnostic/partners
 */
@RestController
@RequestMapping("/api/diagnostic")
public class DiagnosticController {
    private final UserClient userClient;
    private final TripClient tripClient;
    private final LieuClient lieuClient;
    private final DiscoveryClient discovery;
    private final RabbitTemplate rabbit;

    @Value("${clients.users.name:USERS-SERVICE}") private String usersName;
    @Value("${clients.trips.name:TRIPS-SERVICE}") private String tripsName;
    @Value("${clients.places.name:LIEUX-DECOUVERTE-SERVICE}") private String placesName;
    @Value("${clients.payments.name:PAYMENT-SERVICE}") private String paymentsName;

    public DiagnosticController(UserClient userClient, TripClient tripClient, LieuClient lieuClient,
                                DiscoveryClient discovery, RabbitTemplate rabbit) {
        this.userClient = userClient;
        this.tripClient = tripClient;
        this.lieuClient = lieuClient;
        this.discovery = discovery;
        this.rabbit = rabbit;
    }

    // Quelle instance a repondu ? (demonstration de l'equilibrage de charge)
    @GetMapping("/instance")
    public Map<String, String> instance() throws java.net.UnknownHostException {
        return Map.of("instance", java.net.InetAddress.getLocalHost().getHostName());
    }

    @GetMapping("/partners")
    public Map<String, Object> partners(@RequestParam(defaultValue = "1") Long userId,
                                        @RequestParam(defaultValue = "1") Long tripId,
                                        @RequestParam(defaultValue = "1") Long placeId) {
        Map<String, Object> res = new LinkedHashMap<>();

        // 1. Ce que Eureka connaît (les noms exacts à utiliser dans application-lan.properties)
        res.put("eurekaServices", discovery.getServices());
        Map<String, Object> instances = new LinkedHashMap<>();
        for (String name : List.of(usersName, tripsName, placesName, paymentsName)) {
            instances.put(name, discovery.getInstances(name).stream()
                    .map(i -> i.getUri().toString()).toList());
        }
        res.put("adressesDansEureka", instances);

        // 2. Appels réels (une requête GET vers chaque service)
        res.put("utilisateurs", check(() -> userClient.getUser(userId)));
        res.put("voyages", check(() -> tripClient.getTrip(tripId)));
        res.put("lieux", check(() -> lieuClient.getPlace(placeId)));
        res.put("paiements", "non testé ici : POST uniquement (testé par POST /api/reservations)");

        // 3. RabbitMQ
        res.put("rabbitmq", check(() -> rabbit.execute(channel -> channel.isOpen())));
        return res;
    }

    private Map<String, Object> check(Supplier<Object> call) {
        Map<String, Object> out = new LinkedHashMap<>();
        long start = System.currentTimeMillis();
        try {
            out.put("etat", "OK");
            out.put("reponse", call.get());
        } catch (FeignException e) {
            if (e.status() == 404) {
                out.put("etat", "JOIGNABLE (404 : cet identifiant n'existe pas chez eux)");
            } else if (e.status() > 0) {
                out.put("etat", "ERREUR HTTP " + e.status());
            } else {
                out.put("etat", "INJOIGNABLE");
            }
            out.put("detail", shorten(e.getMessage()));
        } catch (Exception e) {
            out.put("etat", "INJOIGNABLE");
            out.put("detail", e.getClass().getSimpleName() + " : " + shorten(e.getMessage()));
        }
        out.put("ms", System.currentTimeMillis() - start);
        return out;
    }

    private String shorten(String s) {
        if (s == null) return "";
        return s.length() > 220 ? s.substring(0, 220) + "..." : s;
    }
}
