package tn.esprit.marketplace.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

// Service partagé (autre technologie). S'il n'est pas dans Eureka : clients.users.url=http://localhost:3000
@FeignClient(name = "${clients.users.name:USERS-SERVICE}", url = "${clients.users.url:}")
public interface UserClient {
    @GetMapping("/api/users/{id}")
    UserDto getUser(@PathVariable("id") Long id);
}
