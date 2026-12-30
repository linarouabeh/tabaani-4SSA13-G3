package tn.esprit.tabaani.location.config;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.Objects;

/** Contrôle de propriété basé sur l'identité Keycloak (claim "sub"). */
@Component
public class AccessGuard {

    public String currentSubject() {
        return SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken auth
                ? auth.getToken().getSubject() : null;
    }

    /** null = aucune restriction (ADMIN, AGENT en lecture, ou hors requête HTTP). */
    public String ownerRestriction(boolean read) {
        if (!(SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken auth)) return null;
        boolean unrestricted = auth.getAuthorities().stream().map(a -> a.getAuthority())
                .anyMatch(r -> r.equals("ROLE_ADMIN") || (read && (r.equals("ROLE_AGENT") || r.equals("ROLE_SERVICE"))));
        return unrestricted ? null : auth.getToken().getSubject();
    }

    public void check(String ownerSubject, boolean read) {
        String own = ownerRestriction(read);
        if (own != null && !Objects.equals(own, ownerSubject)) throw new AccessDeniedException("Access denied");
    }
}
