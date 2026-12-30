package tn.esprit.awd.vehiclerental.client;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/** Propage le jeton de l'utilisateur dans les appels OpenFeign. */
@Component
public class FeignTokenRelay implements RequestInterceptor {
    @Override
    public void apply(RequestTemplate request) {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken auth) {
            request.header("Authorization", "Bearer " + auth.getToken().getTokenValue());
        }
    }
}
