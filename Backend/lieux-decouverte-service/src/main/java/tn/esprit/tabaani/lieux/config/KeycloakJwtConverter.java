package tn.esprit.tabaani.lieux.config;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Component
public class KeycloakJwtConverter
        implements Converter<Jwt, AbstractAuthenticationToken> {

    private static final String CLIENT_ID =
            "lieux-decouverte-service";

    private final JwtGrantedAuthoritiesConverter
            jwtGrantedAuthoritiesConverter =
            new JwtGrantedAuthoritiesConverter();

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {

        Set<GrantedAuthority> authorities = new HashSet<>();

        Collection<GrantedAuthority> scopeAuthorities =
                jwtGrantedAuthoritiesConverter.convert(jwt);

        if (scopeAuthorities != null) {
            authorities.addAll(scopeAuthorities);
        }

        Map<String, Object> resourceAccess =
                jwt.getClaimAsMap("resource_access");

        if (resourceAccess != null) {

            Object client = resourceAccess.get(CLIENT_ID);

            if (client instanceof Map<?, ?> clientAccess) {

                Object roles = clientAccess.get("roles");

                if (roles instanceof Collection<?> clientRoles) {

                    for (Object role : clientRoles) {

                        if (role instanceof String roleName) {

                            authorities.add(
                                    new SimpleGrantedAuthority(
                                            "ROLE_" +
                                                    roleName.toUpperCase(Locale.ROOT)
                                    )
                            );
                        }
                    }
                }
            }
        }

        String username =
                jwt.getClaimAsString("preferred_username");

        if (username == null || username.isBlank()) {
            username = jwt.getSubject();
        }

        return new JwtAuthenticationToken(
                jwt,
                authorities,
                username
        );
    }
}