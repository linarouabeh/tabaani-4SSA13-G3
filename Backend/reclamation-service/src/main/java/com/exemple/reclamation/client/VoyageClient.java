package com.exemple.reclamation.client;

import java.util.Map;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(
        name = "${services.voyages.name}",
        path = "${services.voyages.path}")
public interface VoyageClient {

    @GetMapping("/{id}")
    Map<String, Object> findById(@PathVariable("id") Long id);
}
