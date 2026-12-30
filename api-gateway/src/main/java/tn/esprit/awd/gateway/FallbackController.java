package tn.esprit.awd.gateway;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Réponse de secours renvoyée quand le CircuitBreaker d'une route est ouvert ou que le MS est arrêté. */
@RestController
public class FallbackController {

    @RequestMapping("/fallback/{ms}")
    public ResponseEntity<Map<String, String>> fallback(@PathVariable String ms) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of(
                        "service", ms,
                        "status", "UNAVAILABLE",
                        "message", "Service temporairement indisponible, veuillez réessayer plus tard"));
    }
}
