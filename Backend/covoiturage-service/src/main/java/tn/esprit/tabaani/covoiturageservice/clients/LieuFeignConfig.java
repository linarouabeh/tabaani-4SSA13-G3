package tn.esprit.tabaani.covoiturageservice.clients;

import feign.Request;
import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.concurrent.TimeUnit;

// Pas de @Configuration : ces beans restent dans le contexte enfant de LieuClient.
public class LieuFeignConfig {
    @Bean
    Request.Options optionsLieux() {
        return new Request.Options(3, TimeUnit.SECONDS, 8, TimeUnit.SECONDS, false);
    }

    @Bean
    RequestInterceptor autorisationLieux() {
        return template -> {
            if (!"GET".equals(template.method()) || !"/api/lieux".equals(template.path())
                    || !"lieux-decouverte-service".equals(template.feignTarget().name())
                    || !(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs)) {
                return;
            }
            String valeur = attrs.getRequest().getHeader(HttpHeaders.AUTHORIZATION);
            if (valeur != null && valeur.matches("(?i)Bearer [A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+")) {
                template.header(HttpHeaders.AUTHORIZATION, valeur);
            }
        };
    }
}
