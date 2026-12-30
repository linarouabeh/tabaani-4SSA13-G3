package tn.esprit.awd.vehiclerental.security;

import feign.FeignException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import tn.esprit.awd.vehiclerental.client.UserClient;
import tn.esprit.awd.vehiclerental.exception.ServiceUnavailableException;

import java.util.Objects;

/** Contrôle de propriété : un CLIENT n'accède qu'à ses propres réservations. */
@Component
public class AccessGuard {
    private final ObjectProvider<UserClient> users;

    public AccessGuard(ObjectProvider<UserClient> users) { this.users = users; }

    /** null = aucune restriction (ADMIN, AGENT, compte de service en lecture, sécurité désactivée). */
    public Long ownerRestriction(boolean read) {
        if (!(SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken auth)) return null;
        boolean unrestricted = auth.getAuthorities().stream().map(a -> a.getAuthority())
                .anyMatch(r -> r.equals("ROLE_ADMIN") || r.equals("ROLE_AGENT") || (read && r.equals("ROLE_SERVICE")));
        if (unrestricted) return null;
        UserClient client = users.getIfAvailable();
        if (client == null) throw new AccessDeniedException("Identity cannot be verified");
        try {
            return client.me().id();
        } catch (FeignException.NotFound | FeignException.Forbidden e) {
            throw new AccessDeniedException("No user profile for this account");
        } catch (RuntimeException e) {
            throw new ServiceUnavailableException("USER-SERVICE is unavailable");
        }
    }

    public void check(Long customerId, boolean read) {
        Long own = ownerRestriction(read);
        if (own != null && !Objects.equals(own, customerId)) throw new AccessDeniedException("Not your reservation");
    }
}
