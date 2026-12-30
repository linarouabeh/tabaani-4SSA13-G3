package com.exemple.reclamation.client;

import java.util.Map;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(
        name = "${services.utilisateurs.name}",
        path = "${services.utilisateurs.path}")
public interface UtilisateurClient {

    @GetMapping("/{id}")
    Map<String, Object> findById(@PathVariable("id") Long id);
}
