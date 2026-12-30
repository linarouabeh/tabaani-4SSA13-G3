package tn.esprit.tabaani.voyages.config;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Relais du token Keycloak : quand Voyages appelle un autre microservice (Feign),
 * il transmet le header "Authorization: Bearer ..." recu de la Gateway.
 */
@Configuration
public class FeignTokenRelayConfig {

    @Bean
    public RequestInterceptor relaisJetonKeycloak() {
        return template -> {
            if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
                String auth = attrs.getRequest().getHeader(HttpHeaders.AUTHORIZATION);
                if (auth != null && !auth.isBlank()) {
                    template.header(HttpHeaders.AUTHORIZATION, auth);
                }
            }
        };
    }
}