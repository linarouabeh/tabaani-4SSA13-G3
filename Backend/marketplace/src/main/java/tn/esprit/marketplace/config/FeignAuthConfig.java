package tn.esprit.marketplace.config;

import feign.RequestInterceptor;
import org.springframework.context.annotation.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

// Transmet le token de l'utilisateur aux autres microservices
@Configuration
public class FeignAuthConfig {
    @Bean
    RequestInterceptor bearerInterceptor() {
        return template -> {
            if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken jwt) {
                template.header("Authorization", "Bearer " + jwt.getToken().getTokenValue());
            }
        };
    }
}
