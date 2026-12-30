package tn.esprit.awd.vehiclerental.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Client Feign vers le MS Utilisateurs : "USER-SERVICE" est résolu dynamiquement via Eureka. */
@FeignClient(name = "USER-SERVICE")
public interface UserClient {

    @GetMapping("/api/utilisateurs/{id}")
    UserDto getUser(@PathVariable("id") Long id);

    @GetMapping("/api/utilisateurs/me")
    UserDto me();

    record UserDto(Long id, String fullName, String email, String phone, String city, String role, boolean active) {}
}
